package dev.momo.fieldkit.client.acoustics;

import com.mojang.blaze3d.audio.SoundBuffer;
import dev.momo.fieldkit.acoustics.AcousticProfile;
import java.nio.ByteBuffer;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import javax.sound.sampled.AudioFormat;
import org.lwjgl.openal.AL10;

/**
 * OpenAL-thread LRU cache of 6-band EQ-filtered static OpenAL buffers.
 * Each sound is filtered once per acoustic profile and reused with ~0 runtime CPU overhead,
 * while preserving full 3D OpenAL Soft HRTF spatialization.
 */
public final class EqBufferCache {
    private static final int MAX_CACHED_BUFFERS = 320;

    public interface RawPcmHolder {
        @Nullable byte[] fieldkit$rawPcm();
        @Nullable AudioFormat fieldkit$rawFormat();
    }

    private record CacheKey(String profileId, int identityHash) {}

    private static final Map<CacheKey, Integer> CACHE = new LinkedHashMap<>(128, 0.75f, true);
    private static final Map<String, BiquadEqFilter> FILTER_CACHE = new LinkedHashMap<>();

    private EqBufferCache() {}

    /**
     * Returns a cached OpenAL buffer ID filtered by the profile's 6-band EQ, or -1 if unavailable.
     * MUST be called on the OpenAL audio executor thread.
     */
    public static synchronized int getOrCreate(AcousticProfile profile, SoundBuffer soundBuffer) {
        if (profile == null || !profile.hasEq() || !(soundBuffer instanceof RawPcmHolder holder)) return -1;
        byte[] raw = holder.fieldkit$rawPcm();
        AudioFormat fmt = holder.fieldkit$rawFormat();
        if (raw == null || fmt == null || fmt.getSampleSizeInBits() != 16) return -1;

        int idHash = System.identityHashCode(soundBuffer);
        CacheKey key = new CacheKey(profile.id(), idHash);
        Integer existing = CACHE.get(key);
        if (existing != null && AL10.alIsBuffer(existing)) {
            return existing;
        }

        String filterKey = profile.id() + "@" + Math.round(fmt.getSampleRate());
        BiquadEqFilter filter = FILTER_CACHE.computeIfAbsent(
            filterKey, k -> BiquadEqFilter.compile(profile.eqBands(), fmt.getSampleRate())
        );

        ByteBuffer filteredPcm = filter.processStatic(raw, fmt);
        int alFormat = resolveOpenAlFormat(fmt);
        if (alFormat == -1) return -1;
        AL10.alGetError(); // Clear any prior error state
        int[] bufIds = new int[1];
        AL10.alGenBuffers(bufIds);
        if (AL10.alGetError() != AL10.AL_NO_ERROR || bufIds[0] <= 0) return -1;

        AL10.alBufferData(bufIds[0], alFormat, filteredPcm, (int) fmt.getSampleRate());
        if (AL10.alGetError() != AL10.AL_NO_ERROR) {
            AL10.alDeleteBuffers(bufIds);
            return -1;
        }

        CACHE.put(key, bufIds[0]);
        evictIfNeeded();
        return bufIds[0];
    }

    public static synchronized void invalidateBuffer(SoundBuffer soundBuffer) {
        int idHash = System.identityHashCode(soundBuffer);
        Iterator<Map.Entry<CacheKey, Integer>> it = CACHE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<CacheKey, Integer> entry = it.next();
            if (entry.getKey().identityHash() == idHash) {
                deleteSafe(entry.getValue());
                it.remove();
            }
        }
    }

    public static synchronized void clearAll() {
        for (int alBuf : CACHE.values()) {
            deleteSafe(alBuf);
        }
        CACHE.clear();
        FILTER_CACHE.clear();
    }

    private static void evictIfNeeded() {
        Iterator<Map.Entry<CacheKey, Integer>> it = CACHE.entrySet().iterator();
        while (CACHE.size() > MAX_CACHED_BUFFERS && it.hasNext()) {
            Map.Entry<CacheKey, Integer> eldest = it.next();
            int alBuf = eldest.getValue();
            // Do not delete a buffer if OpenAL still has it attached; simply leave or ignore error safely.
            deleteSafe(alBuf);
            it.remove();
        }
    }

    private static int resolveOpenAlFormat(AudioFormat fmt) {
        int ch = fmt.getChannels();
        int bits = fmt.getSampleSizeInBits();
        if (ch == 1) return bits == 16 ? AL10.AL_FORMAT_MONO16 : (bits == 8 ? AL10.AL_FORMAT_MONO8 : -1);
        if (ch == 2) return bits == 16 ? AL10.AL_FORMAT_STEREO16 : (bits == 8 ? AL10.AL_FORMAT_STEREO8 : -1);
        return -1;
    }

    private static void deleteSafe(int alBuf) {
        if (alBuf > 0 && AL10.alIsBuffer(alBuf)) {
            AL10.alDeleteBuffers(alBuf);
            AL10.alGetError(); // Clear AL_INVALID_OPERATION if currently playing on an active source
        }
    }
}

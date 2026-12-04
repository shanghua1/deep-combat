package dev.momo.fieldkit.client;

import dev.momo.fieldkit.armor.ArmorRefit;
import dev.momo.fieldkit.armor.HeadsetItem;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/** Pure audio-only active tactical headset acoustics (per-headset pickup range, gain & noise suppression). */
public final class HeadsetAcoustics {
    private HeadsetAcoustics() {}

    public static HeadsetItem equipped(Player player) {
        if (player == null || player.isSpectator()) return null;
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (head.getItem() instanceof HeadsetItem direct) return direct;
        ItemStack mounted = ArmorRefit.part(head, ArmorRefit.Slot.HEADSET);
        return mounted.getItem() instanceof HeadsetItem attached ? attached : null;
    }

    public static void onPlaySound(PlaySoundEvent event) {
        Minecraft mc = Minecraft.getInstance();
        HeadsetItem headset = equipped(mc.player);
        if (headset == null) return;
        SoundInstance sound = event.getSound();
        if (sound == null || sound.isRelative()) return;
        SoundSource src = sound.getSource();
        if (src == SoundSource.MASTER || src == SoundSource.MUSIC || src == SoundSource.RECORDS || src == SoundSource.VOICE) return;
        if (src == SoundSource.WEATHER || src == SoundSource.AMBIENT) {
            event.setSound(wrap(sound, headset.ambientScale()));
            return;
        }
        double dx = sound.getX() - mc.player.getX();
        double dy = sound.getY() - mc.player.getY();
        double dz = sound.getZ() - mc.player.getZ();
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < 1.15 || dist > headset.pickupRange()) return;

        String path = sound.getLocation().getPath().toLowerCase(Locale.ROOT);
        if (isLoud(path)) {
            event.setSound(wrap(sound, headset.blastScale()));
        } else if (isTactical(path) || src == SoundSource.HOSTILE || src == SoundSource.PLAYERS) {
            event.setSound(wrap(sound, headset.pickupGain()));
        }
    }

    private static boolean isLoud(String path) {
        return path.contains("shoot") || path.contains("explode") || path.contains("explosion")
            || path.contains("tnt") || path.contains("thunder") || path.contains("firework")
            || path.contains("blast") || path.contains("cannon") || path.contains("sonic_boom")
            || path.contains("gun");
    }

    private static boolean isTactical(String path) {
        return path.contains("step") || path.contains("reload") || path.contains("bolt")
            || path.contains("draw") || path.contains("chest") || path.contains("door")
            || path.contains("gate") || path.contains("trapdoor") || path.contains("lever")
            || path.contains("button") || path.contains("eat") || path.contains("drink")
            || path.contains("swim") || path.contains("splash") || path.contains("hurt")
            || path.contains("bow") || path.contains("crossbow") || path.contains("anvil")
            || path.contains("equip") || path.contains("zip") || path.contains("click")
            || path.contains("creeper") || path.contains("fuse") || path.contains("primed");
    }

    private static SoundInstance wrap(SoundInstance sound, float scale) {
        return sound instanceof TickableSoundInstance tickable
            ? new ScaledTickableSound(tickable, scale)
            : new ScaledSound(sound, scale);
    }

    private static class ScaledSound implements SoundInstance {
        protected final SoundInstance delegate;
        protected final float scale;

        ScaledSound(SoundInstance delegate, float scale) {
            this.delegate = delegate;
            this.scale = scale;
        }

        @Override public ResourceLocation getLocation() { return delegate.getLocation(); }
        @Override public WeighedSoundEvents resolve(SoundManager manager) { return delegate.resolve(manager); }
        @Override public Sound getSound() { return delegate.getSound(); }
        @Override public SoundSource getSource() { return delegate.getSource(); }
        @Override public boolean isLooping() { return delegate.isLooping(); }
        @Override public boolean isRelative() { return delegate.isRelative(); }
        @Override public int getDelay() { return delegate.getDelay(); }
        @Override public float getVolume() { return Mth.clamp(delegate.getVolume() * scale, 0.04f, 2.4f); }
        @Override public float getPitch() { return delegate.getPitch(); }
        @Override public double getX() { return delegate.getX(); }
        @Override public double getY() { return delegate.getY(); }
        @Override public double getZ() { return delegate.getZ(); }
        @Override public Attenuation getAttenuation() { return delegate.getAttenuation(); }
        @Override public boolean canStartSilent() { return delegate.canStartSilent(); }
        @Override public boolean canPlaySound() { return delegate.canPlaySound(); }
        @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary library, Sound sound, boolean looping) {
            return delegate.getStream(library, sound, looping);
        }
    }

    private static final class ScaledTickableSound extends ScaledSound implements TickableSoundInstance {
        private final TickableSoundInstance tickable;

        ScaledTickableSound(TickableSoundInstance delegate, float scale) {
            super(delegate, scale);
            this.tickable = delegate;
        }

        @Override public boolean isStopped() { return tickable.isStopped(); }
        @Override public void tick() { tickable.tick(); }
    }
}

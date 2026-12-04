package dev.momo.fieldkit.client;

import dev.momo.fieldkit.armor.ArmorRefit;
import dev.momo.fieldkit.armor.HeadsetItem;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

public final class HeadsetAcoustics {
    private static final int LOUD_COLOR = 0xff6852;
    private static final int TACTICAL_COLOR = 0x7ae6ff;
    private static final long BLIP_LIFE_MS = 950L;
    private static final int MAX_BLIPS = 20;
    private static final ArrayDeque<Blip> BLIPS = new ArrayDeque<>(MAX_BLIPS);

    private HeadsetAcoustics() {}

    public static boolean active(Player player) {
        if (player == null || player.isSpectator()) return false;
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        return head.getItem() instanceof HeadsetItem
            || ArmorRefit.part(head, ArmorRefit.Slot.HEADSET).getItem() instanceof HeadsetItem;
    }

    public static void onPlaySound(PlaySoundEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!active(mc.player)) return;
        SoundInstance sound = event.getSound();
        if (sound == null || sound.isRelative()) return;
        SoundSource src = sound.getSource();
        if (src == SoundSource.MASTER || src == SoundSource.MUSIC || src == SoundSource.RECORDS || src == SoundSource.VOICE) return;
        if (src == SoundSource.WEATHER || src == SoundSource.AMBIENT) {
            event.setSound(wrap(sound, 0.28f));
            return;
        }
        double dx = sound.getX() - mc.player.getX();
        double dy = sound.getY() - mc.player.getY();
        double dz = sound.getZ() - mc.player.getZ();
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < 1.15 || dist > 36.0) return;

        String path = sound.getLocation().getPath().toLowerCase(Locale.ROOT);
        if (isLoud(path)) {
            event.setSound(wrap(sound, 0.55f));
            float strength = Mth.clamp(1.1f - (float) dist / 38.0f, 0.30f, 1.0f);
            pushBlip(sound.getX(), sound.getY(), sound.getZ(), LOUD_COLOR, strength);
        } else if (isTactical(path) || src == SoundSource.HOSTILE || src == SoundSource.PLAYERS) {
            event.setSound(wrap(sound, 1.85f));
            float strength = Mth.clamp(1.1f - (float) dist / 34.0f, 0.28f, 1.0f);
            pushBlip(sound.getX(), sound.getY(), sound.getZ(), TACTICAL_COLOR, strength);
        }
    }

    public static void renderRadar(RenderGuiLayerEvent.Post event) {
        if (!event.getName().equals(VanillaGuiLayers.CROSSHAIR)) return;
        Minecraft mc = Minecraft.getInstance();
        if (!active(mc.player) || mc.options.hideGui || mc.screen != null) return;

        long now = Util.getMillis();
        float[] sectorAlpha = new float[8];
        boolean[] sectorLoud = new boolean[8];

        double yaw = Math.toRadians(mc.player.getYRot());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        double px = mc.player.getX(), pz = mc.player.getZ();

        synchronized (BLIPS) {
            while (!BLIPS.isEmpty() && now - BLIPS.peekFirst().timeMs >= BLIP_LIFE_MS) BLIPS.pollFirst();
            for (Blip blip : BLIPS) {
                double dx = blip.x - px, dz = blip.z - pz;
                if (dx * dx + dz * dz < 1.0e-4) continue;
                double fwd = dx * fx + dz * fz;
                double right = dx * rx + dz * rz;
                double angle = Math.atan2(right, fwd);
                int sector = ((int) Math.floor((angle + Math.PI / 8.0) / (Math.PI / 4.0))) & 7;
                float fade = 1.0f - (float) (now - blip.timeMs) / BLIP_LIFE_MS;
                float alpha = Mth.clamp(blip.strength * fade, 0.0f, 1.0f);
                if (alpha > sectorAlpha[sector]) sectorAlpha[sector] = alpha;
                if (blip.color == LOUD_COLOR) sectorLoud[sector] = true;
            }
        }

        GuiGraphics g = event.getGuiGraphics();
        int cx = g.guiWidth() / 2;
        int cy = g.guiHeight() / 2;
        for (int s = 0; s < 8; s++) {
            double a = s * (Math.PI / 4.0);
            int tx = cx + (int) Math.round(Math.sin(a) * 22.0);
            int ty = cy - (int) Math.round(Math.cos(a) * 22.0);
            g.fill(tx - 1, ty - 1, tx + 1, ty + 1, 0x28dce8ee);

            if (sectorAlpha[s] <= 0.02f) continue;
            int rgb = sectorLoud[s] ? LOUD_COLOR : TACTICAL_COLOR;
            int argb = (Mth.clamp((int) (sectorAlpha[s] * 220.0f), 0, 220) << 24) | rgb;
            for (int step = -3; step <= 3; step++) {
                double arc = Math.toRadians(s * 45.0 + step * 5.0);
                int ax = cx + (int) Math.round(Math.sin(arc) * 22.0);
                int ay = cy - (int) Math.round(Math.cos(arc) * 22.0);
                g.fill(ax - 1, ay - 1, ax + 1, ay + 1, argb);
            }
        }
    }

    private static void pushBlip(double x, double y, double z, int color, float strength) {
        long now = Util.getMillis();
        synchronized (BLIPS) {
            while (BLIPS.size() >= MAX_BLIPS) BLIPS.pollFirst();
            BLIPS.addLast(new Blip(x, y, z, color, strength, now));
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

    private record Blip(double x, double y, double z, int color, float strength, long timeMs) {}

    private static class ScaledSound implements SoundInstance {
        protected final SoundInstance delegate;
        private final float scale;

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
        ScaledTickableSound(TickableSoundInstance delegate, float scale) { super(delegate, scale); }
        @Override public boolean isStopped() { return ((TickableSoundInstance) delegate).isStopped(); }
        @Override public void tick() { ((TickableSoundInstance) delegate).tick(); }
    }
}

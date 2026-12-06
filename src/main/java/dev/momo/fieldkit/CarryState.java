package dev.momo.fieldkit;

import java.math.BigDecimal;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/** Lightweight public state for the owning HUD and third-person equipment rendering. */
public record CarryState(int grams, int yellowAt, int redAt, int limit, net.minecraft.resources.ResourceLocation rigId, net.minecraft.resources.ResourceLocation packId, int speedPercent) {
    public enum Tier { GREEN, YELLOW, RED }
    private static final net.minecraft.resources.ResourceLocation AIR=net.minecraft.resources.ResourceLocation.withDefaultNamespace("air");
    public boolean rig(){return !rigId.equals(AIR);}
    public boolean pack(){return !packId.equals(AIR);}
    public static final CarryState EMPTY = new CarryState(0, 40_000, 70_000, 90_000, AIR, AIR, 0);
    public static final StreamCodec<RegistryFriendlyByteBuf, CarryState> CODEC = StreamCodec.of(
        (buf, value) -> {
            buf.writeVarInt(value.grams); buf.writeVarInt(value.yellowAt); buf.writeVarInt(value.redAt); buf.writeVarInt(value.limit);
            buf.writeResourceLocation(value.rigId); buf.writeResourceLocation(value.packId); buf.writeVarInt(value.speedPercent);
        }, buf -> new CarryState(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readResourceLocation(), buf.readResourceLocation(), buf.readVarInt()));
    public boolean full() { return grams >= limit; }
    public Tier tier() { return grams > redAt ? Tier.RED : grams > yellowAt ? Tier.YELLOW : Tier.GREEN; }
    public static String kg(int grams) { return BigDecimal.valueOf(grams, 3).stripTrailingZeros().toPlainString(); }
    public static String percent(int value) { return (value < 0 ? "−" : value > 0 ? "+" : "") + Math.abs(value) + "%"; }
    public static Tier movementTier(Player player) {
        if (player.isSpectator() || player.getAbilities().flying) return Tier.GREEN;
        return player.getData(FieldKit.CARRY).tier();
    }
}

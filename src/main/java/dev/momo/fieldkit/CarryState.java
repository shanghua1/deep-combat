package dev.momo.fieldkit;

import java.math.BigDecimal;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/** Lightweight public state for the owning HUD and third-person equipment rendering. */
public record CarryState(int grams, int yellowAt, int redAt, boolean rig, boolean pack, int speedPercent) {
    public enum Tier { GREEN, YELLOW, RED }
    public static final CarryState EMPTY = new CarryState(0, 20_000, 35_000, false, false, 0);
    public static final StreamCodec<RegistryFriendlyByteBuf, CarryState> CODEC = StreamCodec.of(
        (buf, value) -> {
            buf.writeVarInt(value.grams); buf.writeVarInt(value.yellowAt); buf.writeVarInt(value.redAt);
            buf.writeBoolean(value.rig); buf.writeBoolean(value.pack); buf.writeVarInt(value.speedPercent);
        }, buf -> new CarryState(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt()));
    public Tier tier() { return grams > redAt ? Tier.RED : grams > yellowAt ? Tier.YELLOW : Tier.GREEN; }
    public static String kg(int grams) { return BigDecimal.valueOf(grams, 3).stripTrailingZeros().toPlainString(); }
    public static String percent(int value) { return (value < 0 ? "−" : value > 0 ? "+" : "") + Math.abs(value) + "%"; }
    public static Tier movementTier(Player player) {
        if (player.isSpectator() || player.getAbilities().flying) return Tier.GREEN;
        return player.getData(FieldKit.CARRY).tier();
    }
}

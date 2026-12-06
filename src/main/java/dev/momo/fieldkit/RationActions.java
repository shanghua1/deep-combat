package dev.momo.fieldkit;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Server-authoritative first-person eating timeline for 3D animated field rations. */
public final class RationActions {
    public static final int OPEN = 1, EAT = 2, DISCARD = 3;
    private static final int OPEN_TICKS = 32;    // 1.60s open_can
    private static final int EAT_TICKS = 37;     // 1.85s eat_bite
    private static final int DISCARD_TICKS = 19; // 0.95s discard_empty

    public record Start() implements CustomPacketPayload {
        public static final Start INSTANCE = new Start();
        public static final Type<Start> TYPE = new Type<>(FieldKit.id("ration_start"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Start> CODEC = StreamCodec.unit(INSTANCE);
        @Override public Type<Start> type() { return TYPE; }
    }

    private static final Map<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();

    private static final class Session {
        final ItemStack stack;
        final int handSlot;
        int phase;
        int ticks;
        boolean consumed;

        Session(ServerPlayer p, ItemStack stack) {
            this.stack = stack;
            this.handSlot = p.getInventory().selected;
        }
    }

    public static CompoundTag tag(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    private static void setPhase(Session s, int phase, int ticks) {
        s.phase = phase;
        s.ticks = ticks;
        CustomData.update(DataComponents.CUSTOM_DATA, s.stack, t -> t.putInt("ration_phase", phase));
    }

    public static void start(ServerPlayer p) {
        ItemStack stack = p.getMainHandItem();
        if (!(stack.getItem() instanceof RationItem) || !p.isAlive() || p.isSpectator()
            || SESSIONS.containsKey(p) || p.containerMenu != p.inventoryMenu) {
            return;
        }
        if (!p.isCreative() && !p.getFoodData().needsFood()) {
            p.displayClientMessage(Component.translatable("ration.fieldkit.full"), true);
            return;
        }
        Session s = new Session(p, stack);
        SESSIONS.put(p, s);
        setPhase(s, OPEN, OPEN_TICKS);
    }

    public static void tick(ServerPlayer p) {
        Session s = SESSIONS.get(p);
        if (s == null) return;
        if (!p.isAlive() || p.isSpectator() || p.containerMenu != p.inventoryMenu
            || p.getInventory().selected != s.handSlot || p.getMainHandItem() != s.stack) {
            end(p);
            return;
        }
        // Subtle tactile sound cues synced to animation keyframes
        if (s.phase == OPEN && s.ticks == 18) {
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.55F, 1.85F);
        } else if (s.phase == EAT && (s.ticks == 22 || s.ticks == 12)) {
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(),
                SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.70F, 0.92F + p.getRandom().nextFloat() * 0.18F);
        }

        if (--s.ticks > 0) return;

        if (s.phase == OPEN) {
            setPhase(s, EAT, EAT_TICKS);
        } else if (s.phase == EAT) {
            if (s.stack.getItem() instanceof RationItem ration && !s.consumed) {
                s.consumed = true;
                p.getFoodData().eat(ration.nutrition(), ration.saturation());
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.35F, 0.95F + p.getRandom().nextFloat() * 0.1F);
            }
            setPhase(s, DISCARD, DISCARD_TICKS);
        } else {
            end(p);
        }
    }

    public static void logout(ServerPlayer p) {
        end(p);
    }

    private static void end(ServerPlayer p) {
        Session s = SESSIONS.remove(p);
        if (s == null) return;
        if (s.consumed && !p.isCreative()) {
            s.stack.shrink(1);
        }
        if (!s.stack.isEmpty()) {
            CustomData.update(DataComponents.CUSTOM_DATA, s.stack, t -> t.remove("ration_phase"));
        }
    }

    public static void clearStale(ServerPlayer p, ItemStack stack) {
        if (!stack.has(DataComponents.CUSTOM_DATA)) return;
        Session s = SESSIONS.get(p);
        if ((s == null || s.stack != stack) && tag(stack).contains("ration_phase")) {
            if (tag(stack).getInt("ration_phase") == DISCARD && !p.isCreative()) {
                stack.shrink(1);
            }
            if (!stack.isEmpty()) {
                CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.remove("ration_phase"));
            }
        }
    }

    private RationActions() {}
}

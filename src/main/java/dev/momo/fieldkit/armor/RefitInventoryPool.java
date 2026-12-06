package dev.momo.fieldkit.armor;

import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.network.message.ServerMessageRefreshRefitScreen;
import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearStorage;
import dev.momo.fieldkit.menu.GearContents;
import dev.momo.fieldkit.menu.GearGrid;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Unified attachment/part pool spanning Hotbar/Pockets + Equipped Chest Rig/Storage Vest + Equipped Backpack.
 * Shared by Armor Refit, IFAK Medical Refit, and TaCZ Gun Refit so attachments inside rigs & backpacks
 * work seamlessly without dragging them into hotbar/pockets first.
 *
 * Slot token encoding:
 *   0 .. 999     -> player.getInventory() slot (token)
 *   1000 .. 1999 -> equipped Chest Rig / Storage Vest slot (token - 1000)
 *   2000 .. 2999 -> equipped Backpack slot (token - 2000)
 */
public final class RefitInventoryPool {
    public static final int RIG_OFFSET = 1000;
    public static final int BAG_OFFSET = 2000;
    public static final int TOKEN_STRIDE = 3000;

    public record Entry(int token, ItemStack stack) {}

    /** Sent by client GunRefitBagMixin when clicking a TaCZ gun attachment stored in Chest Rig or Backpack. */
    public record RefitGunPacket(int token, int gunSlot, int attachmentTypeOrdinal) implements CustomPacketPayload {
        public static final Type<RefitGunPacket> TYPE = new Type<>(FieldKit.id("refit_gun_bag"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RefitGunPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RefitGunPacket::token,
            ByteBufCodecs.VAR_INT, RefitGunPacket::gunSlot,
            ByteBufCodecs.VAR_INT, RefitGunPacket::attachmentTypeOrdinal,
            RefitGunPacket::new
        );
        @Override public Type<RefitGunPacket> type() { return TYPE; }
    }

    private RefitInventoryPool() {}

    public static ItemStack rigHolder(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (TacticalArmor.hasStorage(chest)) return chest;
        if (player.level().isClientSide) {
            return dev.momo.fieldkit.client.QuickMedicalClient.syncedRig();
        }
        return player.getData(FieldKit.EQUIPMENT).getStackInSlot(0);
    }

    public static ItemStack backpackHolder(Player player) {
        if (player.level().isClientSide) {
            return dev.momo.fieldkit.client.QuickMedicalClient.syncedBackpack();
        }
        return player.getData(FieldKit.EQUIPMENT).getStackInSlot(1);
    }

    public static List<Entry> listCandidates(Player player, Predicate<ItemStack> filter, boolean includePlayerInv) {
        List<Entry> out = new ArrayList<>();
        if (includePlayerInv) {
            var inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (!s.isEmpty() && filter.test(s)) out.add(new Entry(i, s));
            }
        }
        ItemStack rig = rigHolder(player);
        if (!rig.isEmpty() && rig.getItem() instanceof GearStorage storage) {
            GearContents c = new GearContents(() -> rig, storage);
            for (int i = 0; i < storage.capacity(); i++) {
                ItemStack s = c.getItem(i);
                if (!s.isEmpty() && filter.test(s)) out.add(new Entry(RIG_OFFSET + i, s));
            }
        }
        ItemStack bag = backpackHolder(player);
        if (!bag.isEmpty() && bag.getItem() instanceof GearStorage storage) {
            GearContents c = new GearContents(() -> bag, storage);
            for (int i = 0; i < storage.capacity(); i++) {
                ItemStack s = c.getItem(i);
                if (!s.isEmpty() && filter.test(s)) out.add(new Entry(BAG_OFFSET + i, s));
            }
        }
        return out;
    }

    public static ItemStack peek(Player player, int token) {
        if (token < 0) return ItemStack.EMPTY;
        if (token < RIG_OFFSET) {
            var inv = player.getInventory();
            return token < inv.getContainerSize() ? inv.getItem(token) : ItemStack.EMPTY;
        }
        if (token < BAG_OFFSET) {
            ItemStack rig = rigHolder(player);
            int idx = token - RIG_OFFSET;
            if (!rig.isEmpty() && rig.getItem() instanceof GearStorage storage && idx < storage.capacity()) {
                return new GearContents(() -> rig, storage).getItem(idx);
            }
            return ItemStack.EMPTY;
        }
        ItemStack bag = backpackHolder(player);
        int idx = token - BAG_OFFSET;
        if (!bag.isEmpty() && bag.getItem() instanceof GearStorage storage && idx < storage.capacity()) {
            return new GearContents(() -> bag, storage).getItem(idx);
        }
        return ItemStack.EMPTY;
    }

    public static ItemStack takeOne(ServerPlayer player, int token) {
        if (token < 0) return ItemStack.EMPTY;
        if (token < RIG_OFFSET) {
            var inv = player.getInventory();
            if (token >= inv.getContainerSize()) return ItemStack.EMPTY;
            ItemStack taken = inv.removeItem(token, 1);
            inv.setChanged();
            return taken;
        }
        if (token < BAG_OFFSET) {
            ItemStack rig = rigHolder(player);
            int idx = token - RIG_OFFSET;
            if (rig.isEmpty() || !(rig.getItem() instanceof GearStorage storage) || idx >= storage.capacity()) return ItemStack.EMPTY;
            GearContents c = new GearContents(() -> rig, storage);
            ItemStack taken = c.removeItem(idx, 1);
            saveRig(player, rig);
            return taken;
        }
        ItemStack bag = backpackHolder(player);
        int idx = token - BAG_OFFSET;
        if (bag.isEmpty() || !(bag.getItem() instanceof GearStorage storage) || idx >= storage.capacity()) return ItemStack.EMPTY;
        GearContents c = new GearContents(() -> bag, storage);
        ItemStack taken = c.removeItem(idx, 1);
        saveBackpack(player, bag);
        return taken;
    }

    /** Returns an unloaded or replaced attachment cleanly into Hotbar/Pockets -> Chest Rig -> Backpack -> Drop. */
    public static void returnItem(ServerPlayer player, ItemStack outgoing) {
        if (outgoing.isEmpty()) return;
        var inv = player.getInventory();
        int free = GearGrid.pickupSlot(inv, outgoing);
        if (free >= 0) {
            inv.setItem(free, outgoing);
            inv.setChanged();
            return;
        }
        if (GearGrid.storeInEquipped(inv, outgoing)) {
            syncToClient(player);
            inv.setChanged();
            return;
        }
        if (!outgoing.isEmpty()) {
            player.drop(outgoing, false);
        }
    }

    private static void saveRig(ServerPlayer player, ItemStack rig) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (TacticalArmor.hasStorage(chest)) {
            player.setItemSlot(EquipmentSlot.CHEST, rig);
        } else {
            player.getData(FieldKit.EQUIPMENT).setStackInSlot(0, rig);
        }
        player.getInventory().setChanged();
        syncToClient(player);
    }

    private static void saveBackpack(ServerPlayer player, ItemStack bag) {
        player.getData(FieldKit.EQUIPMENT).setStackInSlot(1, bag);
        player.getInventory().setChanged();
        syncToClient(player);
    }

    public static void syncToClient(ServerPlayer player) {
        var eq = player.getData(FieldKit.EQUIPMENT);
        PacketDistributor.sendToPlayer(player, new FieldKit.SyncRig(eq.getStackInSlot(0).copy(), eq.getStackInSlot(1).copy()));
    }

    /** Server handler for installing a TaCZ gun attachment straight out of Chest Rig or Backpack. */
    public static void handleRefitGun(ServerPlayer player, RefitGunPacket msg) {
        if (!player.isAlive() || player.isSpectator()) return;
        AttachmentType[] types = AttachmentType.values();
        if (msg.attachmentTypeOrdinal() < 0 || msg.attachmentTypeOrdinal() >= types.length) return;
        AttachmentType type = types[msg.attachmentTypeOrdinal()];

        var inv = player.getInventory();
        if (msg.gunSlot() < 0 || msg.gunSlot() >= inv.getContainerSize()) return;
        ItemStack gunStack = inv.getItem(msg.gunSlot());
        IGun iGun = IGun.getIGunOrNull(gunStack);
        if (iGun == null || iGun.hasAttachmentLock(gunStack)) return;

        ItemStack candidate = peek(player, msg.token());
        if (candidate.isEmpty()) return;
        IAttachment iAtt = IAttachment.getIAttachmentOrNull(candidate);
        if (iAtt == null || iAtt.getType(candidate) != type || !iGun.allowAttachment(gunStack, candidate)) return;

        var registries = player.registryAccess();
        ItemStack oldAtt = iGun.getAttachment(registries, gunStack, type);
        ItemStack taken = takeOne(player, msg.token());
        if (taken.isEmpty()) return;

        iGun.installAttachment(registries, gunStack, taken);
        if (!oldAtt.isEmpty()) {
            returnItem(player, oldAtt);
        }
        inv.setChanged();
        player.inventoryMenu.broadcastChanges();
        syncToClient(player);
        PacketDistributor.sendToPlayer(player, ServerMessageRefreshRefitScreen.INSTANCE);
    }
}

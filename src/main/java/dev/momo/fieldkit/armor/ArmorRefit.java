package dev.momo.fieldkit.armor;

import dev.momo.fieldkit.FieldKit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

public final class ArmorRefit {
    public enum Slot {
        FRONT("front_plate"), BACK("back_plate"), HEADSET("headset");

        public final String key;
        Slot(String key) { this.key = key; }
        public boolean accepts(ItemStack stack) {
            return this == HEADSET ? stack.getItem() instanceof HeadsetItem : stack.getItem() instanceof PlateItem;
        }
    }

    public static java.util.List<Slot> slots(ItemStack stack) {
        return stack.getItem() instanceof TacticalArmor armor ? armor.refitSlots() : java.util.List.of();
    }
    private static NonNullList<ItemStack> read(ItemStack stack) {
        var parts = NonNullList.withSize(Slot.values().length, ItemStack.EMPTY);
        stack.getOrDefault(FieldKit.ARMOR_ATTACHMENTS.get(), ItemContainerContents.EMPTY).copyInto(parts);
        return parts;
    }
    public static ItemStack part(ItemStack stack, Slot slot) { return read(stack).get(slot.ordinal()); }
    public static void setPart(ItemStack stack, Slot slot, ItemStack part) {
        var parts = read(stack);
        parts.set(slot.ordinal(), part);
        if (parts.stream().allMatch(ItemStack::isEmpty)) stack.remove(FieldKit.ARMOR_ATTACHMENTS.get());
        else stack.set(FieldKit.ARMOR_ATTACHMENTS.get(), ItemContainerContents.fromItems(parts));
    }

    public static boolean open(ServerPlayer player, BlockPos bench) {
        if (!player.isAlive() || player.isSpectator() || player.containerMenu != player.inventoryMenu
            || slots(player.getMainHandItem()).isEmpty()) return false;
        return player.openMenu(new SimpleMenuProvider((id, inv, owner) -> new ArmorRefitMenu(id, inv, bench),
            Component.translatable("refit.fieldkit.title"))).isPresent();
    }

    private ArmorRefit() {}
}

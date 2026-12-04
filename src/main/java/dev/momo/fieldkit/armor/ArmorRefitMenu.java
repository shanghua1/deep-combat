package dev.momo.fieldkit.armor;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.FieldSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class ArmorRefitMenu extends AbstractContainerMenu {
    private final Inventory inventory;
    private final ItemStack original;
    private final int selected;
    private final BlockPos bench;

    public ArmorRefitMenu(int id, Inventory inventory, BlockPos bench) {
        super(FieldKit.ARMOR_REFIT.get(), id);
        this.inventory = inventory;
        this.bench = bench;
        selected = inventory.selected;
        original = inventory.getSelected();
        addSlot(new Slot(inventory, selected, -1000, -1000));
        for (int i = 0; i < inventory.getContainerSize(); i++) addSlot(new Slot(inventory, i, -1000, -1000));
    }
    public ItemStack equipment() { return getSlot(0).getItem(); }
    public ItemStack candidate(int index) { return getSlot(index + 1).getItem(); }
    public int candidateCount() { return inventory.getContainerSize(); }
    @Override public boolean stillValid(Player player) {
        return player == inventory.player && player.isAlive() && !player.isSpectator()
            && inventory.selected == selected && equipment() == original
            && (bench == null || player.canInteractWithBlock(bench, 0)
                && player.level().getBlockState(bench).is(FieldKit.ARMORY.bench().get()));
    }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
    @Override public void clicked(int index, int button, ClickType type, Player player) {}
    @Override public boolean clickMenuButton(Player player, int action) {
        if (!stillValid(player) || action < 0) return false;
        int stride = candidateCount() + 1;
        int target = action / stride;
        var slots = ArmorRefit.slots(equipment());
        if (target >= slots.size()) return false;
        var slot = slots.get(target);
        ItemStack outgoing = ArmorRefit.part(original, slot);
        int source = action % stride - 1;
        if (source < 0) {
            if (outgoing.isEmpty()) return false;
            ArmorRefit.setPart(original, slot, ItemStack.EMPTY);
            FieldSounds.play(player, slot == ArmorRefit.Slot.HEADSET
                ? FieldSounds.HEADSET_CLICK.get() : FieldSounds.PLATE_REMOVE.get(), 0.8f, 1f);
        } else {
            if (!slot.accepts(candidate(source))) return false;
            ArmorRefit.setPart(original, slot, inventory.removeItem(source, 1));
            FieldSounds.play(player, slot == ArmorRefit.Slot.HEADSET
                ? FieldSounds.HEADSET_CLICK.get() : FieldSounds.PLATE_INSTALL.get(), 0.8f, 1f);
        }
        if (!outgoing.isEmpty()) inventory.placeItemBackInInventory(outgoing);
        inventory.setChanged();
        return true;
    }
}

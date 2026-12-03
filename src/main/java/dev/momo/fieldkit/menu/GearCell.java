package dev.momo.fieldkit.menu;

import dev.momo.fieldkit.GearItem.Footprint;
import dev.momo.fieldkit.layout.GridShape.Cell;
import dev.momo.fieldkit.layout.SlotGroup;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class GearCell extends Slot {
    private final GearGrid grid;
    public GearCell(Container storage, int index, SlotGroup group, Cell cell, GearGrid grid) {
        super(storage, index, group.iconX(cell), group.iconY(cell));
        this.grid = grid;
    }
    @Override public boolean isActive() {
        return (!(container instanceof GearWindows.Storage view) || view.active())
            && (!(container instanceof GearContents contents) || contents.active()) && !grid.covered(getContainerSlot());
    }
    @Override public boolean mayPlace(ItemStack stack) {
        return isActive() && (container instanceof Inventory || stack.canFitInsideContainerItems())
            && grid.mayPlace(getContainerSlot(), stack);
    }
    @Override public boolean mayPickup(Player player) { return isActive(); }
    public Footprint highlightSize(ItemStack carried) {
        return carried.isEmpty() ? visibleSize() : grid.placementSize(getContainerSlot(), carried);
    }
    public boolean containsOffset(int dx, int dy) { return grid.containsOffset(getContainerSlot(), dx, dy); }
    public Footprint visibleSize() { return grid.visibleSize(getContainerSlot()); }
}

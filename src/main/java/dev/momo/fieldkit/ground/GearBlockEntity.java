package dev.momo.fieldkit.ground;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class GearBlockEntity extends BaseContainerBlockEntity {
    private final GearItem gear;
    private NonNullList<ItemStack> items;
    private final java.util.List<dev.momo.fieldkit.menu.GearGrid> grids;
    public GearBlockEntity(BlockPos pos, BlockState state) {
        super(FieldKit.GEAR_ENTITY.get(), pos, state);
        gear = (GearItem)state.getBlock().asItem();
        items = NonNullList.withSize(gear.capacity(), ItemStack.EMPTY);
        grids = dev.momo.fieldkit.menu.GearGrid.compartments(this, gear.compartments(), 0);
    }
    @Override public int getContainerSize() { return items.size(); }
    @Override protected Component getDefaultName() { return gear.getName(gear.getDefaultInstance()); }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> value) { items = value; }
    @Override public boolean canPlaceItem(int index, ItemStack stack) {
        var grid = dev.momo.fieldkit.menu.GearGrid.at(grids, index);
        return grid != null && stack.canFitInsideContainerItems() && grid.mayPlace(index, stack);
    }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) { return new GroundGearMenu(id, inventory, gear, this); }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(gear.capacity(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
    }
}

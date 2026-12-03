package dev.momo.fieldkit.mixin;

import dev.momo.fieldkit.GearItem;
import dev.momo.fieldkit.menu.GearGrid;
import java.util.List;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
abstract class InventoryGridMixin implements GearGrid.PlayerGrids {
    @Unique private List<GearGrid> fieldkit$grids;
    @Override public List<GearGrid> fieldkit$grids() {
        if (fieldkit$grids == null) fieldkit$grids = GearGrid.playerGrids((Inventory)(Object)this);
        return fieldkit$grids;
    }
    @Inject(method="getFreeSlot", at=@At("HEAD"), cancellable=true)
    private void fieldkit$freeCell(CallbackInfoReturnable<Integer> result) {
        result.setReturnValue(GearGrid.freeSlot((Inventory)(Object)this, ItemStack.EMPTY));
    }
    @Inject(method="add(ILnet/minecraft/world/item/ItemStack;)Z", at=@At("HEAD"), cancellable=true)
    private void fieldkit$fitIncoming(int index, ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        Inventory inventory = (Inventory)(Object)this;
        if (index == -1 && dev.momo.fieldkit.ItemProfile.large(stack)) {
            int destination = GearGrid.pickupSlot(inventory, stack);
            result.setReturnValue(destination >= 0 && inventory.add(destination, stack));
        } else if (index >= 0 && !GearGrid.allows(inventory, index, stack)) result.setReturnValue(false);
    }
    @Redirect(method="placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;Z)V", at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Inventory;getFreeSlot()I"))
    private int fieldkit$returnCarried(Inventory inventory, ItemStack returning, boolean sendPacket) {
        return GearGrid.pickupSlot(inventory, returning);
    }
}

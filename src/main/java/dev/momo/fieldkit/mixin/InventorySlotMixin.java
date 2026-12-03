package dev.momo.fieldkit.mixin;

import dev.momo.fieldkit.menu.GearGrid;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Slot.class)
abstract class InventorySlotMixin {
    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void fieldkit$fit(ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        Slot slot = (Slot)(Object)this;
        if (slot.container instanceof Inventory inventory && !GearGrid.allows(inventory, slot.getContainerSlot(), stack))
            result.setReturnValue(false);
    }
}

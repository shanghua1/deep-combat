package dev.momo.fieldkit.mixin;

import dev.momo.fieldkit.ItemProfile;
import dev.momo.fieldkit.menu.GearGrid;
import java.util.List;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
abstract class InventoryGridMixin implements GearGrid.PlayerGrids {
    @Unique private List<GearGrid> fieldkit$grids;

    @Override public List<GearGrid> fieldkit$grids() {
        if (fieldkit$grids == null) fieldkit$grids = GearGrid.playerGrids((Inventory) (Object) this);
        return fieldkit$grids;
    }

    @Inject(method = "getSelectionSize", at = @At("HEAD"), cancellable = true)
    private static void fieldkit$tenSlotHotbarSize(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(GearGrid.HOTBAR_SIZE);
    }

    @Inject(method = "isHotbarSlot", at = @At("HEAD"), cancellable = true)
    private static void fieldkit$tenSlotHotbarCheck(int slot, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(slot >= 0 && slot < GearGrid.HOTBAR_SIZE);
    }

    @Inject(method = "getFreeSlot", at = @At("HEAD"), cancellable = true)
    private void fieldkit$freeCell(CallbackInfoReturnable<Integer> result) {
        result.setReturnValue(GearGrid.freeSlot((Inventory) (Object) this, ItemStack.EMPTY));
    }

    @Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void fieldkit$fitIncoming(int index, ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        Inventory inventory = (Inventory) (Object) this;
        if (index == -1 && ItemProfile.large(stack)) {
            int before = stack.getCount();
            if (stack.isStackable()) {
                for (int i = 0; i < GearGrid.PLAYER_SLOTS && !stack.isEmpty(); i++) {
                    ItemStack existing = inventory.getItem(i);
                    if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, stack)
                            && existing.getCount() < Math.min(inventory.getMaxStackSize(), existing.getMaxStackSize())) {
                        inventory.add(i, stack);
                    }
                }
            }
            while (!stack.isEmpty()) {
                int destination = GearGrid.pickupHotbarOrPocket(inventory, stack);
                if (destination < 0 || !inventory.add(destination, stack)) break;
            }
            if (!stack.isEmpty()) GearGrid.storeInEquipped(inventory, stack);
            result.setReturnValue(stack.getCount() < before);
        } else if (index >= 0 && !GearGrid.allows(inventory, index, stack)) {
            result.setReturnValue(false);
        }
    }

    @Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"), cancellable = true)
    private void fieldkit$overflowEquipped(int index, ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (index == -1 && !stack.isEmpty() && !ItemProfile.large(stack)) {
            if (GearGrid.storeInEquipped((Inventory) (Object) this, stack)) result.setReturnValue(true);
        }
    }

    @Redirect(method = "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;Z)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;getFreeSlot()I"))
    private int fieldkit$returnCarried(Inventory inventory, ItemStack returning, boolean sendPacket) {
        return GearGrid.pickupSlot(inventory, returning);
    }

    @Inject(method = "swapPaint", at = @At("HEAD"), cancellable = true)
    private void fieldkit$scrollDynamicHotbar(double direction, CallbackInfo ci) {
        Inventory inventory = (Inventory) (Object) this;
        int[] slots = GearGrid.activeHotbarSlots(inventory);
        int step = (int) Math.signum(direction);
        if (step != 0 && slots.length > 0) {
            int cur = GearGrid.visualHotbarIndex(inventory, slots);
            int next = Math.floorMod(cur - step, slots.length);
            inventory.selected = slots[next];
        }
        ci.cancel();
    }
}

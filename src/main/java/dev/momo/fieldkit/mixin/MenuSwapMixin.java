package dev.momo.fieldkit.mixin;

import dev.momo.fieldkit.menu.GearGrid;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
abstract class MenuSwapMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void fieldkit$fitNumberKey(int index, int button, ClickType type, Player player, CallbackInfo info) {
        AbstractContainerMenu menu = (AbstractContainerMenu)(Object)this;
        if (type != ClickType.SWAP || button < 0 || button >= 9 || index < 0 || index >= menu.slots.size()) return;
        Slot source = menu.getSlot(index);
        if (!GearGrid.allows(player.getInventory(), button, source.getItem())) info.cancel();
    }
}

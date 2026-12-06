package dev.momo.fieldkit.mixin.client;

import dev.momo.fieldkit.menu.GearGrid;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Maps hotbar number keys (1..9) dynamically onto the visible non-covered hotbar slots.
 * Pressing a key beyond the current dynamic hotbar slot count (e.g. 6..9 when only 5 slots exist) is ignored.
 */
@Mixin(Minecraft.class)
public abstract class DynamicHotbarInputMixin {

    @Redirect(
        method = "handleKeybinds",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/world/entity/player/Inventory;selected:I",
            opcode = Opcodes.PUTFIELD
        )
    )
    private void fieldkit$selectDynamicHotbar(Inventory inventory, int keyIndex) {
        int[] slots = GearGrid.activeHotbarSlots(inventory);
        if (keyIndex >= 0 && keyIndex < slots.length) {
            inventory.selected = slots[keyIndex];
        }
    }
}

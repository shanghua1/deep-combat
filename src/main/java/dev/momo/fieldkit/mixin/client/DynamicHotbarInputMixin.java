package dev.momo.fieldkit.mixin.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.momo.fieldkit.client.FieldClient;
import dev.momo.fieldkit.menu.GearGrid;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Dynamic 10-slot FPS hotbar & keybind input controller:
 *  - Maps keys 1..9 dynamically onto active visible hotbar slots (ignores keys past current slot count)
 *  - Maps key '0' onto the 10th dynamic slot when 10 slots are active
 *  - Disables vanilla offhand swap (F key stays completely free for TaCZ interact/door-opening)
 *  - Suppresses vanilla inventory key when Quick-Heal (default E) shares the same key
 */
@Mixin(Minecraft.class)
public abstract class DynamicHotbarInputMixin {
    @Shadow @Final public Options options;
    @Shadow @Nullable public LocalPlayer player;
    @Shadow @Nullable public Screen screen;

    @Unique private boolean fieldkit$zeroWasDown;

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void fieldkit$handleZeroKeyAndBlockOffhand(CallbackInfo ci) {
        // Drain vanilla swap-offhand (F) so offhand stays disabled and F remains free for TaCZ interact
        while (this.options.keySwapOffhand.consumeClick()) {
            // Intentionally ignored
        }
        // When Quick-Heal (default E) uses the same key as vanilla Inventory, drain vanilla inventory clicks
        // so E cleanly handles tap-to-heal / hold-for-wheel (even while crouched) while Tab opens Loadout
        if (!FieldClient.KEY_QUICK_MED.isUnbound()
            && FieldClient.KEY_QUICK_MED.getKey().equals(this.options.keyInventory.getKey())) {
            while (this.options.keyInventory.consumeClick()) {
                // Intentionally handled by QuickMedicalClient
            }
        }

        if (this.player == null || this.player.isSpectator() || this.screen != null) {
            this.fieldkit$zeroWasDown = false;
            return;
        }
        long window = ((Minecraft) (Object) this).getWindow().getWindow();
        boolean zeroDown = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_0);
        if (zeroDown && !this.fieldkit$zeroWasDown) {
            int[] slots = GearGrid.activeHotbarSlots(this.player.getInventory());
            if (slots.length >= 10) {
                this.player.getInventory().selected = slots[9];
            }
        }
        this.fieldkit$zeroWasDown = zeroDown;
    }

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

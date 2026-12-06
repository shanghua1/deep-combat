package dev.momo.fieldkit.mixin.client;

import com.tacz.guns.client.input.InteractKey;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Changes TaCZ's default Interact key from 'O' to 'F' so pure-FPS controls work out of the box
 * (and clicking Reset in Controls restores 'F' rather than 'O').
 * Players can still freely rebind it to any key in Minecraft's Controls menu.
 */
@Mixin(value = InteractKey.class, remap = false)
public abstract class TaczInteractKeyMixin {
    @ModifyArg(
        method = "<clinit>",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/KeyMapping;<init>(Ljava/lang/String;Lnet/neoforged/neoforge/client/settings/IKeyConflictContext;Lnet/neoforged/neoforge/client/settings/KeyModifier;Lcom/mojang/blaze3d/platform/InputConstants$Type;ILjava/lang/String;)V"
        ),
        index = 4
    )
    private static int fieldkit$defaultInteractToF(int originalKeyCode) {
        return originalKeyCode == GLFW.GLFW_KEY_O ? GLFW.GLFW_KEY_F : originalKeyCode;
    }
}

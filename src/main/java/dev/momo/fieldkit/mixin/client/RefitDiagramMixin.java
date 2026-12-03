package dev.momo.fieldkit.mixin.client;

import com.tacz.guns.client.gui.components.refit.GunPropertyDiagrams;
import dev.momo.fieldkit.client.TacticalRefitScreen;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GunPropertyDiagrams.class)
public abstract class RefitDiagramMixin {
    @Inject(method = "draw", at = @At("HEAD"), cancellable = true, remap = false)
    private static void fieldkit$equipmentTab(net.minecraft.client.gui.GuiGraphics graphics, net.minecraft.client.gui.Font font,
            int x, int y, CallbackInfo callback) {
        if (Minecraft.getInstance().screen instanceof TacticalRefitScreen) callback.cancel();
    }
}

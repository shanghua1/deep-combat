package dev.momo.fieldkit.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.tacz.guns.client.gui.overlay.GunHudOverlay;
import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearQuality;
import dev.momo.fieldkit.ItemProfile;
import dev.momo.fieldkit.medical.MedicalActions;
import dev.momo.fieldkit.medical.MedicalItem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps TaCZ's signature minimalist silhouette HUD for {@link MedicalItem} while replacing gun-only text. */
@Mixin(value = GunHudOverlay.class, remap = false)
public abstract class MedicalHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void fieldkit$renderMedicalHud(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator() || mc.options.hideGui) return;
        ItemStack stack = mc.player.getMainHandItem();
        if (!(stack.getItem() instanceof MedicalItem med)) return;
        ci.cancel();

        Font font = mc.font;
        Component name = stack.getHoverName();
        boolean empty;
        String countText;
        Component refitHint = null;
        if (med.kit) {
            int occ = MedicalActions.occupied(stack);
            empty = occ == 0;
            countText = String.format("%03d%%", occ * 25);
            refitHint = Component.translatable("medical.fieldkit.hud_refit");
        } else {
            int cur = MedicalActions.doses(stack), max = med.medicine.doses;
            empty = cur == 0;
            countText = cur + "/" + max;
        }
        int countColor = empty ? 0xffff5555 : 0xffffffff;

        int countW = (int) Math.ceil(font.width(countText) * 1.5f);
        int refitW = refitHint != null ? (int) Math.ceil(font.width(refitHint) * 0.80f) : 0;
        int topRowW = countW + (refitHint != null ? 6 + refitW : 0);
        int nameW = (int) Math.ceil(font.width(name) * 0.85f);
        int rightColW = Math.max(topRowW, nameW);

        int hudW = 54, hudH = 18;
        int right = g.guiWidth() - 14;
        int bottom = g.guiHeight() - 14;
        int divH = 24;
        int top = bottom - divH;
        int divX = right - rightColW - 7;
        int iconX = divX - 8 - hudW;
        int iconY = top + (divH - hudH) / 2;

        ResourceLocation hudIcon = FieldKit.id("textures/medical/" + (med.kit ? "ifak_medkit" : med.medicine.id) + "_hud.png");
        RenderSystem.enableBlend();
        if (empty) RenderSystem.setShaderColor(1.0f, 0.33f, 0.33f, 1.0f);
        else RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        g.blit(hudIcon, iconX, iconY, hudW, hudH, 0, 0, 192, 64, 192, 64);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();

        g.fill(divX, top, divX + 1, bottom, 0xffffffff);

        int textX = divX + 7;
        fieldkit$drawScaled(g, font, Component.literal(countText), textX, top + 1, 1.5f, countColor);
        if (refitHint != null) {
            fieldkit$drawScaled(g, font, refitHint, textX + countW + 6, top + 6, 0.80f, 0xffe6c86e);
        }
        fieldkit$drawScaled(g, font, name, textX, top + 16, 0.85f, 0xffe6ece6);
    }

    @Unique
    private static void fieldkit$drawScaled(GuiGraphics g, Font font, Component text, int x, int y, float scale, int color) {
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(scale, scale, 1f);
        g.drawString(font, text, 0, 0, color, true);
        pose.popPose();
    }
}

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

/** Replaces TaCZ's gun HUD with a Tarkov-style medical readout when holding a {@link MedicalItem}. */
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
        String countText;
        int countColor;
        String suffixText = null;
        Component refitHint = null;
        if (med.kit) {
            int occ = MedicalActions.occupied(stack);
            countText = occ + "/4";
            countColor = occ == 0 ? 0xffff6e66 : occ < 4 ? 0xffffd269 : 0xff95e69a;
            suffixText = " " + (occ * 25) + "%";
            refitHint = Component.translatable("medical.fieldkit.hud_refit");
        } else {
            int cur = MedicalActions.doses(stack), max = med.medicine.doses;
            countText = cur + "/" + max;
            countColor = cur == 0 ? 0xffff6e66 : cur < max ? 0xffffd269 : 0xffeef2ee;
        }

        int countW = (int) Math.ceil(font.width(countText) * 1.5f);
        int suffixW = suffixText != null ? (int) Math.ceil(font.width(suffixText) * 0.85f) : 0;
        int refitW = refitHint != null ? (int) Math.ceil(font.width(refitHint) * 0.80f) : 0;
        int topRowW = countW + suffixW + (refitHint != null ? 6 + refitW : 0);
        int nameW = (int) Math.ceil(font.width(name) * 0.85f);
        int rightColW = Math.max(topRowW, nameW);

        int padX = 7, padY = 6, iconSize = 24;
        int right = g.guiWidth() - 14;
        int bottom = g.guiHeight() - 12;
        int top = bottom - (padY * 2 + iconSize);
        int left = right - (padX + iconSize + 6 + 1 + 7 + rightColW + padX);

        GearQuality quality = ItemProfile.quality(stack);
        int accent = quality != null ? (0xff000000 | quality.text) : 0xff95d783;

        g.fill(left, top, right, bottom, 0x5512161a);
        g.fill(left, top, right, top + 1, accent);

        ResourceLocation icon = FieldKit.id("textures/item/" + (med.kit ? "ifak_medkit" : med.medicine.id) + ".png");
        RenderSystem.enableBlend();
        g.blit(icon, left + padX, top + padY, iconSize, iconSize, 0, 0, 64, 64, 64, 64);
        RenderSystem.disableBlend();

        int divX = left + padX + iconSize + 6;
        g.fill(divX, top + padY, divX + 1, top + padY + iconSize, 0x70ffffff);

        int textX = divX + 1 + 7;
        int textY = top + padY + 1;
        fieldkit$drawScaled(g, font, Component.literal(countText), textX, textY, 1.5f, countColor);
        if (suffixText != null) {
            fieldkit$drawScaled(g, font, Component.literal(suffixText), textX + countW, textY + 5, 0.85f, 0xffc8d0c8);
        }
        if (refitHint != null) {
            fieldkit$drawScaled(g, font, refitHint, right - padX - refitW, textY + 5, 0.80f, 0xffe6c86e);
        }
        fieldkit$drawScaled(g, font, name, textX, textY + 15, 0.85f, 0xffeef2ee);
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

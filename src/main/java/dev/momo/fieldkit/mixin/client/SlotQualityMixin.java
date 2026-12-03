package dev.momo.fieldkit.mixin.client;

import dev.momo.fieldkit.client.FieldScreen;
import dev.momo.fieldkit.client.GridPainter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
abstract class SlotQualityMixin {
    @org.spongepowered.asm.mixin.injection.ModifyConstant(method="renderFloatingItem",constant=@org.spongepowered.asm.mixin.injection.Constant(floatValue=232.0F))
    private float fieldkit$cursorDepth(float original) {
        return (Object)this instanceof dev.momo.fieldkit.client.GearScreen<?> screen ? original+screen.paneLayerZ() : original;
    }
    @Inject(method="renderFloatingItem", at=@At("HEAD"), cancellable=true)
    private void fieldkit$heldPreview(GuiGraphics g,net.minecraft.world.item.ItemStack stack,int x,int y,String text,CallbackInfo ci) {
        if (!((Object)this instanceof dev.momo.fieldkit.client.GearScreen<?> screen) || !dev.momo.fieldkit.ItemProfile.large(stack)) return;
        var size=dev.momo.fieldkit.ItemProfile.size(stack);
        int w=size.columns()*18, h=size.rows()*18;
        g.pose().pushPose(); g.pose().translate(0,0,232+screen.paneLayerZ());
        g.fill(x,y,x+w,y+h,0x35464e50);
        g.renderOutline(x,y,w,h,0xbdd6ded3);
        dev.momo.fieldkit.client.GearPreview.draw(g,stack,x,y,w,h);
        g.pose().popPose(); ci.cancel();
    }
    @Inject(method = "renderSlot", at = @At("HEAD"))
    private void fieldkit$qualityBackground(GuiGraphics graphics, Slot slot, CallbackInfo callback) {
        if (!((Object)this instanceof FieldScreen)) GridPainter.quality(graphics, slot.getItem(), slot.x, slot.y, 16);
    }
}

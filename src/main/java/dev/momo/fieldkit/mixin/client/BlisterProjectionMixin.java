package dev.momo.fieldkit.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import dev.momo.fieldkit.client.MedicalScreen;
import dev.momo.fieldkit.medical.MedicalItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=BedrockGunModel.class,remap=false)
public abstract class BlisterProjectionMixin {
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IILnet/minecraft/client/renderer/MultiBufferSource;)V",at=@At("HEAD"))
    private void fieldkit$platePositions(PoseStack pose,ItemStack stack,ItemDisplayContext context,RenderType type,
        int light,int overlay,MultiBufferSource buffer,CallbackInfo ci) {
        if(!context.firstPerson() || !(stack.getItem() instanceof MedicalItem item) || !item.kit ||
           !(Minecraft.getInstance().screen instanceof MedicalScreen))return;
        var model=(BedrockGunModel)(Object)this;
        for(int i=0;i<4;i++){
            var outline=model.getNode("s"+(i+1)+"_hover_outline");
            if(outline!=null)outline.illuminated=true;
            var plate=model.getNode("s"+(i+1)+"_blister_pack");
            if(plate==null)continue;
            pose.pushPose();
            fieldkit$applyParents(pose,plate);
            MedicalScreen.capturePlate(i,pose.last().pose());
            pose.popPose();
        }
    }
    private static void fieldkit$applyParents(PoseStack pose,BedrockPart part) {
        if(part.getParent()!=null)fieldkit$applyParents(pose,part.getParent());
        part.translateAndRotateAndScale(pose);
    }
}

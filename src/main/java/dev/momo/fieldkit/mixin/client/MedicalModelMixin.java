package dev.momo.fieldkit.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tacz.guns.util.RenderHelper;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import dev.momo.fieldkit.client.MedicalScreen;
import dev.momo.fieldkit.medical.MedicalItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=BedrockGunModel.class,remap=false)
public abstract class MedicalModelMixin {
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IILnet/minecraft/client/renderer/MultiBufferSource;)V",at=@At("HEAD"))
    private void fieldkit$platePositions(PoseStack pose,ItemStack stack,ItemDisplayContext context,RenderType type,
        int light,int overlay,MultiBufferSource buffer,CallbackInfo ci) {
        if(!context.firstPerson() || !(stack.getItem() instanceof MedicalItem item) || !item.kit ||
           !(Minecraft.getInstance().screen instanceof MedicalScreen))return;
        var model=(BedrockGunModel)(Object)this;
        var contents=dev.momo.fieldkit.medical.MedicalActions.contents(stack);
        for(int i=0;i<4;i++){
            if (!(contents.get(i).getItem() instanceof MedicalItem drug) || drug.kit) continue;
            String prefix="s"+(i+1)+"_";
            boolean pills=drug.medicine==dev.momo.fieldkit.medical.Medicine.PAINKILLERS;
            boolean bandage=drug.medicine==dev.momo.fieldkit.medical.Medicine.BANDAGE;
            if (!pills) prefix+=drug.medicine.id+"_";
            var outline=model.getNode(prefix+"hover_outline");
            if(outline!=null)outline.illuminated=true;
            var plate=model.getNode(prefix+(pills?"blister_pack":bandage?"bandage_roll":"injector_body"));
            if(plate==null)continue;
            pose.pushPose();
            if (fieldkit$applyParents(pose,plate)) MedicalScreen.capturePlate(i,pose.last().pose(),drug.medicine);
            pose.popPose();
        }
    }
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IILnet/minecraft/client/renderer/MultiBufferSource;)V",at=@At("RETURN"))
    private void fieldkit$renderMedicalArms(PoseStack pose, ItemStack stack, ItemDisplayContext context, RenderType type,
            int light, int overlay, MultiBufferSource buffer, CallbackInfo ci) {
        boolean isMed = stack.getItem() instanceof MedicalItem;
        boolean isRation = stack.getItem() instanceof dev.momo.fieldkit.RationItem;
        if (!context.firstPerson() || (!isMed && !isRation)) return;
        var model = (BedrockGunModel)(Object)this;
        var player = Minecraft.getInstance().player;
        if (player == null || player.isInvisible() || !model.getRenderHand()) return;
        boolean isKit = isMed && ((MedicalItem)stack.getItem()).kit;
        fieldkit$renderArms(model, player, pose, light, buffer, "", isKit ? 0.80F : 0.70F);
        if (isKit) {
            var tag=dev.momo.fieldkit.medical.MedicalActions.tag(stack);
            String kind=tag.getString("med_kind"+tag.getInt("med_slot"));
            String prefix=kind.isEmpty() || kind.equals("painkillers") ? "dose_" : "dose_"+kind+"_";
            fieldkit$renderArms(model,player,pose,light,buffer,prefix,0.70F);
        }
    }

    private static void fieldkit$renderArms(BedrockGunModel model, LocalPlayer player, PoseStack pose, int light,
            MultiBufferSource buffer, String prefix, float widthScale) {
        for (HumanoidArm arm : HumanoidArm.values()) {
            boolean left = arm == HumanoidArm.LEFT;
            var wrist = model.getNode(prefix + (left ? "left_wrist" : "right_wrist"));
            if (wrist == null) continue;
            pose.pushPose();
            try {
                if (!fieldkit$applyParents(pose, wrist)) continue;
                // Align the center of the vanilla palm with the animated Bedrock grip, facing +Z.
                boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
                float palmX = slim ? 5.5F : 6F;
                pose.translate(0, 0, 0.4F / 16F);
                pose.mulPose(Axis.YP.rotationDegrees(180F));
                pose.mulPose(Axis.XP.rotationDegrees(-90F));
                pose.scale(widthScale, 0.95F, widthScale);
                pose.translate((left ? -palmX : palmX) / 16F, -12F / 16F, 0);
                RenderHelper.renderFirstPersonArm(player, arm, pose, light, buffer);
            } finally {
                pose.popPose();
            }
        }
    }

    private static boolean fieldkit$applyParents(PoseStack pose, BedrockPart part) {
        if (!part.visible || part.xScale == 0 || part.yScale == 0 || part.zScale == 0) return false;
        if (part.getParent() != null && !fieldkit$applyParents(pose, part.getParent())) return false;
        part.translateAndRotateAndScale(pose);
        return true;
    }
}

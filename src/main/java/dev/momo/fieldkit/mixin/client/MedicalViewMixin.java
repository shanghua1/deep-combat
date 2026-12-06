package dev.momo.fieldkit.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.event.FirstPersonRenderGunEvent;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.resource.pojo.display.gun.AdsPath;
import dev.momo.fieldkit.medical.MedicalActions;
import dev.momo.fieldkit.medical.MedicalItem;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=FirstPersonRenderGunEvent.class,remap=false)
public abstract class MedicalViewMixin {
    @org.spongepowered.asm.mixin.Shadow private static org.joml.Matrix4f getPositioningNodeInverse(List<BedrockPart> path) { throw new AssertionError(); }

    @Inject(method="applyFirstPersonPositioningTransform",at=@At("HEAD"),cancellable=true)
    private static void fieldkit$medicalView(PoseStack pose,BedrockGunModel model,ItemStack stack,float aiming,float refit,AdsPath ads,CallbackInfo ci) {
        boolean isMed = stack.getItem() instanceof MedicalItem;
        boolean isRation = stack.getItem() instanceof dev.momo.fieldkit.RationItem;
        if(!isMed && !isRation)return;
        String camera="idle_view";
        if(isMed && ((MedicalItem)stack.getItem()).kit){
            camera=switch(MedicalActions.tag(stack).getInt("med_phase")){
                case 0,MedicalActions.LOAD -> "closed_view";
                case MedicalActions.TREAT,MedicalActions.DISCARD -> "dose_view";
                default -> "selection_view";
            };
        }
        var anchor=model.getNode(camera);
        if(anchor==null)return;
        // The authored medical view faces +Z. Use its inverse directly: there is no ADS/refit blend.
        pose.translate(0,1.5F,0);
        pose.last().pose().mul(getPositioningNodeInverse(List.of(anchor)));
        pose.translate(0,-1.5F,0);
        ci.cancel();
    }
}

package dev.momo.fieldkit.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.event.FirstPersonRenderGunEvent;
import com.tacz.guns.client.model.BedrockGunModel;
import dev.momo.fieldkit.medical.MedicalActions;
import dev.momo.fieldkit.medical.MedicalItem;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=FirstPersonRenderGunEvent.class,remap=false)
public abstract class MedicalViewMixin {
    @Inject(method="applyFirstPersonGunTransform",at=@At("HEAD"))
    private static void fieldkit$selectCamera(LocalPlayer player,ItemStack stack,PoseStack pose,BedrockGunModel model,float partialTick,CallbackInfo ci) {
        if(!(stack.getItem() instanceof MedicalItem item) || !item.kit)return;
        int phase=MedicalActions.tag(stack).getInt("med_phase");
        String anchor=switch(phase){
            case 0,MedicalActions.LOAD -> "closed_view";
            case MedicalActions.TREAT,MedicalActions.DISCARD -> "dose_view";
            default -> "selection_view";
        };
        var view=model.getNode("idle_view");
        var authored=model.getNode(anchor);
        if(view!=null && authored!=null){
            view.setPos(authored.x,authored.y,authored.z);
            view.xRot=authored.xRot;
        }
    }
}

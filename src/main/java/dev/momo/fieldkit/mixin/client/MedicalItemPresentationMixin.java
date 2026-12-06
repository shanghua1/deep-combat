package dev.momo.fieldkit.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import dev.momo.fieldkit.medical.MedicalItem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value=BedrockGunModel.class,remap=false)
public abstract class MedicalItemPresentationMixin {
    @Unique private static final String[] fieldkit$kitProps = {"left_hand","right_hand","dose_mount","s1_mount","s2_mount","s3_mount","s4_mount"};
    @Unique private static final String[] fieldkit$plateProps = {"left_hand","right_hand"};
    @Unique private static final String[] fieldkit$rationProps = {"left_hand","right_hand","spoon"};

    @WrapMethod(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IIFFFFLnet/minecraft/client/renderer/MultiBufferSource;)V")
    private void fieldkit$presentItem(PoseStack pose, ItemStack stack, ItemDisplayContext context, RenderType type,
            int light, int overlay, float red, float green, float blue, float alpha, MultiBufferSource buffers, Operation<Void> render) {
        boolean isMed = stack.getItem() instanceof MedicalItem;
        boolean isRation = stack.getItem() instanceof dev.momo.fieldkit.RationItem;
        if(context.firstPerson() || (!isMed && !isRation)) {
            render.call(pose,stack,context,type,light,overlay,red,green,blue,alpha,buffers);
            return;
        }
        var model=(BedrockGunModel)(Object)this;
        var props=isRation ? fieldkit$rationProps : (((MedicalItem)stack.getItem()).kit ? fieldkit$kitProps : fieldkit$plateProps);
        var restore=new BedrockPart[props.length];
        try {
            for(int i=0;i<props.length;i++) {
                var part=model.getNode(props[i]);
                if(part!=null && part.visible){restore[i]=part;part.visible=false;}
            }
            render.call(pose,stack,context,type,light,overlay,red,green,blue,alpha,buffers);
        } finally {
            for(var part:restore)if(part!=null)part.visible=true;
        }
    }
}

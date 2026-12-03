package dev.momo.fieldkit.mixin.client;

import com.tacz.guns.client.resource.GunDisplayInstance;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value=GunDisplayInstance.class,remap=false)
public abstract class MedicalExteriorMixin {
    // TaCZ bakes its external mesh independently from its animated BedrockGunModel.
    @ModifyArg(method="bakeExternalGunModel",at=@At(value="INVOKE",target="Lcom/tacz/guns/client/resource/ClientAssetsManager;getBedrockModelPOJO(Lnet/minecraft/resources/ResourceLocation;)Lcom/tacz/guns/client/resource/pojo/model/BedrockModelPOJO;"),index=0)
    private ResourceLocation fieldkit$exterior(ResourceLocation model) {
        if(model.getNamespace().equals("fieldkit") && (model.getPath().equals("medical/ifak_medkit") || model.getPath().equals("medical/painkillers")))
            return model.withSuffix("_exterior");
        return model;
    }
}

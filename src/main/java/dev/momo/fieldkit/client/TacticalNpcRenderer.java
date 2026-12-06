package dev.momo.fieldkit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.momo.fieldkit.ai.TacticalNpcEntity;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Logic-first humanoid renderer for TacticalNpcEntity:
 * renders vanilla Steve placeholder skin + ALL live Deep Combat 3D tactical armor,
 * dual-mode headsets (GSSh-01 / ComTac VIII), and held TaCZ firearms, plus optional /dc_ai debug label.
 */
public final class TacticalNpcRenderer extends HumanoidMobRenderer<TacticalNpcEntity, HumanoidModel<TacticalNpcEntity>> {
    private static final ResourceLocation DEFAULT_SKIN = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

    public TacticalNpcRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
        this.addLayer(new HumanoidArmorLayer<>(
            this,
            new HumanoidArmorModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
            new HumanoidArmorModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
            ctx.getModelManager()
        ));
        this.addLayer(new TacticalArmorLayer<>(this));
    }

    @Override public ResourceLocation getTextureLocation(TacticalNpcEntity entity) {
        return DEFAULT_SKIN;
    }

    @Override public void render(TacticalNpcEntity entity, float yaw, float partialTick, PoseStack pose,
                                 MultiBufferSource buffer, int light) {
        super.render(entity, yaw, partialTick, pose, buffer, light);
        String dbg = entity.debugLabel();
        if (dbg != null && !dbg.isEmpty()) {
            this.renderNameTag(entity, Component.literal(dbg), pose, buffer, light, partialTick);
        }
    }
}

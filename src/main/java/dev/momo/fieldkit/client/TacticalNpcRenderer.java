package dev.momo.fieldkit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.ai.AiFaction;
import dev.momo.fieldkit.ai.TacticalNpcEntity;
import java.util.EnumMap;
import java.util.Map;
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
 * High-fidelity humanoid renderer for {@link TacticalNpcEntity}:
 * <ul>
 *   <li>256x256 (4x HD) faction-specific character skin per {@link AiFaction}</li>
 *   <li>3D volumetric clothing &amp; gear overlay via {@link TacticalNpcOutfitLayer}</li>
 *   <li>Live 3D Deep Combat helmets, dual-mode headsets (GSSh-01 / ComTac VIII), vests &amp; TaCZ firearms</li>
 *   <li>Optional {@code /dc_ai debug on} tactical state telemetry nameplate</li>
 * </ul>
 */
public final class TacticalNpcRenderer extends HumanoidMobRenderer<TacticalNpcEntity, HumanoidModel<TacticalNpcEntity>> {
    private static final Map<AiFaction, ResourceLocation> FACTION_SKINS = new EnumMap<>(AiFaction.class);

    static {
        for (AiFaction f : AiFaction.values()) {
            FACTION_SKINS.put(f, FieldKit.id("textures/entity/npc/" + f.id + ".png"));
        }
    }

    public TacticalNpcRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
        this.addLayer(new TacticalNpcOutfitLayer(this));
        this.addLayer(new HumanoidArmorLayer<>(
            this,
            new HumanoidArmorModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
            new HumanoidArmorModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
            ctx.getModelManager()
        ));
        this.addLayer(new TacticalArmorLayer<>(this));
    }

    @Override
    public ResourceLocation getTextureLocation(TacticalNpcEntity entity) {
        return FACTION_SKINS.getOrDefault(entity.faction(), FACTION_SKINS.get(AiFaction.REFUGEE));
    }

    @Override
    public void render(TacticalNpcEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int light) {
        super.render(entity, yaw, partialTick, pose, buffer, light);
        String dbg = entity.debugLabel();
        if (dbg != null && !dbg.isEmpty()) {
            this.renderNameTag(entity, Component.literal(dbg), pose, buffer, light, partialTick);
        }
    }
}

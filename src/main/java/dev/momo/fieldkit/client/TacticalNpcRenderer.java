package dev.momo.fieldkit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearItem;
import dev.momo.fieldkit.ai.AiFaction;
import dev.momo.fieldkit.ai.TacticalNpcEntity;
import dev.momo.fieldkit.armor.TacticalArmor;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Clean modern 64x64 Minecraft humanoid renderer for {@link TacticalNpcEntity}:
 * <ul>
 *   <li>Native 64x64 modern MC character skin per {@link AiFaction} (with floating Hat-layer hair)</li>
 *   <li>All 3D armor rendered via real wearable {@link TacticalArmorLayer} equipment</li>
 *   <li>3D worn chest rigs &amp; backpacks rendered via {@link NpcWornGearLayer} (100% matching death drops)</li>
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
        this.addLayer(new HumanoidArmorLayer<>(
            this,
            new HumanoidArmorModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
            new HumanoidArmorModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
            ctx.getModelManager()
        ));
        this.addLayer(new TacticalArmorLayer<>(this));
        this.addLayer(new NpcWornGearLayer(this));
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

    private static final class NpcWornGearLayer extends RenderLayer<TacticalNpcEntity, HumanoidModel<TacticalNpcEntity>> {
        NpcWornGearLayer(RenderLayerParent<TacticalNpcEntity, HumanoidModel<TacticalNpcEntity>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poses, MultiBufferSource buffers, int light, TacticalNpcEntity npc,
                           float swing, float amount, float tick, float age, float yaw, float pitch) {
            if (npc.isInvisible()) return;
            String rigId = npc.wornRigId();
            String packId = npc.wornPackId();
            if (rigId.isEmpty() && packId.isEmpty()) return;

            var chestStack = npc.getItemBySlot(EquipmentSlot.CHEST);
            boolean chestArmor = !chestStack.isEmpty();
            boolean chestHasRig = TacticalArmor.hasStorage(chestStack);

            poses.pushPose();
            getParentModel().body.translateAndRotate(poses);
            var renderer = Minecraft.getInstance().getBlockRenderer();
            int overlay = LivingEntityRenderer.getOverlayCoords(npc, 0);

            if (!rigId.isEmpty() && !chestHasRig) {
                ResourceLocation rl = ResourceLocation.tryParse(rigId);
                if (rl != null && BuiltInRegistries.ITEM.get(rl) instanceof GearItem rig) {
                    poses.pushPose();
                    poses.scale(chestArmor ? 1.11F : 1F, 1F, chestArmor ? 1.25F : 1F);
                    float scale = rig.wornModelScale();
                    poses.translate(0, .35F * (1 - scale), 0);
                    poses.scale(scale, scale, scale);
                    poses.translate(.5, .696, -.5);
                    poses.scale(-1, -1, 1);
                    renderer.renderSingleBlock(rig.getBlock().defaultBlockState(), poses, buffers, light, overlay);
                    poses.popPose();
                }
            }
            if (!packId.isEmpty()) {
                ResourceLocation rl = ResourceLocation.tryParse(packId);
                if (rl != null && BuiltInRegistries.ITEM.get(rl) instanceof GearItem pack) {
                    poses.pushPose();
                    poses.translate(-.5, .735, chestArmor ? .92 : .87);
                    poses.scale(1, -1, -1);
                    renderer.renderSingleBlock(pack.getBlock().defaultBlockState(), poses, buffers, light, overlay);
                    poses.popPose();
                }
            }
            poses.popPose();
        }
    }
}

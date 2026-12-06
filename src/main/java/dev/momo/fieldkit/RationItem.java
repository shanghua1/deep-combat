package dev.momo.fieldkit;

import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.item.ModernKineticGunItem;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Full 3D TaCZ-animated military field ration (draw, idle, H-inspect, open_can, eat_bite with spoon,
 * discard_empty, put_away) with unified 3D hand/world/hideout presentation.
 */
public final class RationItem extends ModernKineticGunItem {
    private final ResourceLocation model;
    private final int nutrition;
    private final float saturation;
    private final GearQuality quality;
    private final int defaultGrams;

    public RationItem(String id, int nutrition, float saturation, GearQuality quality, int defaultGrams) {
        this.model = FieldKit.id(id);
        this.nutrition = nutrition;
        this.saturation = saturation;
        this.quality = quality;
        this.defaultGrams = defaultGrams;
    }

    public int nutrition() { return nutrition; }
    public float saturation() { return saturation; }
    public GearQuality quality() { return quality; }
    public int defaultGrams() { return defaultGrams; }

    @Override public ResourceLocation getGunId(ItemStack item) { return model; }
    @Override public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId()).withColor(quality.text);
    }
    @Override public Optional<TooltipComponent> getTooltipImage(ItemStack stack) { return Optional.empty(); }
    @Override public int getCurrentAmmoCount(ItemStack stack) { return 1; }
    @Override public boolean hasBulletInBarrel(ItemStack stack) { return false; }
    @Override public void shoot(ShooterDataHolder holder, ItemStack stack, Supplier<Float> pitch, Supplier<Float> yaw, LivingEntity entity) {}
    @Override public void melee(ShooterDataHolder holder, LivingEntity entity, ItemStack stack) {}
    @Override public void unloadAmmo(ShooterDataHolder holder, ItemStack stack, LivingEntity entity) {}
    @Override public boolean startReload(ShooterDataHolder holder, ItemStack stack, LivingEntity entity) { return false; }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        if (!player.isCreative() && !player.getFoodData().needsFood()) {
            return InteractionResultHolder.pass(stack);
        }
        if (player instanceof ServerPlayer server) {
            RationActions.start(server);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int index, boolean selected) {
        if (entity instanceof ServerPlayer p) {
            RationActions.clearStale(p, stack);
        }
    }
}

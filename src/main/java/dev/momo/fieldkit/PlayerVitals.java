package dev.momo.fieldkit;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/** Live vanilla values, shared by the bars, icons and their tooltips. */
public record PlayerVitals(float health, float maximum, float absorption, double armor, double toughness, int resistanceLevel) {
    /** Deep Combat standard base max health (vanilla 20 + 80 permanent modifier). */
    public static final float BASE_MAX_HEALTH = 100.0F;
    /** Deep Combat standard max hunger / food level (0..100, no saturation auto-regen). */
    public static final int MAX_FOOD = 100;

    private static final ResourceLocation SPRINT = ResourceLocation.withDefaultNamespace("sprinting");
    /** Walking attribute compared to normal walking speed, with vanilla's sprint-only multiplier removed. */
    public static double walkingRatio(Player player) {
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        double normal = player.getAbilities().getWalkingSpeed();
        if (speed == null || normal <= 0) return 0;
        var sprint = speed.getModifier(SPRINT);
        double walking = speed.getValue() / (sprint == null ? 1d : 1d+sprint.amount());
        double ratio = walking/normal;
        return Math.abs(ratio-1d)<.00001 ? 1d : Math.max(0d, ratio);
    }
    public static PlayerVitals read(LivingEntity entity) {
        var resistance = entity.getEffect(MobEffects.DAMAGE_RESISTANCE);
        return new PlayerVitals(entity.getHealth(), entity.getMaxHealth(), entity.getAbsorptionAmount(),
            entity.getAttributeValue(Attributes.ARMOR), entity.getAttributeValue(Attributes.ARMOR_TOUGHNESS),
            resistance == null ? 0 : resistance.getAmplifier() + 1);
    }
}

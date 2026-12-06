package dev.momo.fieldkit.skill;

import dev.momo.fieldkit.FieldKit;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.Holder;
import net.neoforged.neoforge.event.StatAwardEvent;
import dev.momo.fieldkit.CarryState;

public final class Training {
    private static final Map<ServerPlayer, Long> ACTIVE_UNTIL = new WeakHashMap<>();
    // This attachment is saved with the player but never sent each time a footstep changes it.
    private static void accumulate(ServerPlayer p, Skill skill, int units, int perPoint) {
        if (level(p, skill) >= skill.maxLevel()) return;
        var remainder = p.getData(FieldKit.TRAINING_REMAINDERS);
        long sum = (long)remainder.getInt(skill.key()) + units;
        remainder.putInt(skill.key(), (int)(sum % perPoint));
        earn(p, skill, (int)(sum / perPoint));
    }
    public static int xp(Player p, Skill skill) { return skill == Skill.CARE ? medicalUses(p) : p.getData(FieldKit.SKILLS).getInt(skill.key()); }
    public static int level(Player p, Skill skill) { return skill.level(xp(p, skill)); }
    public static int goldenSlots(Player p) { return dev.momo.fieldkit.menu.GearGrid.GOLDEN_SLOTS; }
    public static boolean training(ServerPlayer p) { return p.isAlive() && !p.isSpectator() && !p.isCreative(); }

    private static void earn(ServerPlayer p, Skill skill, int amount) {
        if (amount <= 0) return;
        int old = xp(p, skill);
        int value = (int)Math.min((long)old + amount, skill.threshold(skill.maxLevel()));
        if (value <= old) return;
        CompoundTag data = p.getData(FieldKit.SKILLS).copy();
        data.putInt(skill.key(), value);
        p.setData(FieldKit.SKILLS, data);
        if (skill.level(value) != skill.level(old)) applyAttributes(p);
    }
    public static void stat(StatAwardEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !training(p) || e.getStat().getType() != Stats.CUSTOM) return;
        var stat = e.getStat().getValue();
        if (stat != Stats.JUMP && stat != Stats.WALK_ONE_CM && stat != Stats.SPRINT_ONE_CM && stat != Stats.CROUCH_ONE_CM) return;
        int delta = e.getValue() - p.getStats().getValue(e.getStat());
        if (delta <= 0 || p.isPassenger() || p.getAbilities().flying) return;
        if (stat == Stats.JUMP) { earn(p, Skill.STRENGTH, delta); return; }
        var load = p.getData(FieldKit.CARRY);
        if (load.full()) return;
        ACTIVE_UNTIL.put(p, p.level().getGameTime() + 40);
        if (load.tier() == CarryState.Tier.GREEN) accumulate(p, Skill.SPEED, delta, 500);
        else accumulate(p, Skill.LOAD, Math.min(Integer.MAX_VALUE / 2, delta) * (load.tier() == CarryState.Tier.RED ? 2 : 1), 400);
    }
    public static void tick(ServerPlayer p) {
        if (p.tickCount == 1 || p.tickCount % 20 == 0) applyAttributes(p);
        if (!training(p)) return;
        if (p.getHealth() < p.getMaxHealth() || p.level().getGameTime() > ACTIVE_UNTIL.getOrDefault(p, -1L)) return;
        accumulate(p, Skill.HEALTH, 1, 1200);
    }
    public static void healed(ServerPlayer p, float actual) {
        if (!training(p) || actual <= 0) return;
        var remainder = p.getData(FieldKit.TRAINING_REMAINDERS);
        double healed = remainder.getDouble("healed") + actual;
        int points = (int)healed;
        remainder.putDouble("healed", healed - points);
        earn(p, Skill.TENACITY, points);
    }
    public static void exposure(ServerPlayer p, ResourceLocation type) {
        if (!training(p)) return;
        long now = p.level().getGameTime();
        var remainder = p.getData(FieldKit.TRAINING_REMAINDERS);
        String key = "exposure/" + type;
        if (now < remainder.getLong(key)) return;
        remainder.putLong(key, now + 1200);
        earn(p, Skill.METABOLISM, 2);
    }
    public static boolean harmful(MobEffectInstance effect) {
        return effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL;
    }
    public static int medicalUses(Player p) { return p.getData(FieldKit.MEDICAL_XP); }
    public static final int PRACTICED_LEVEL = 30;
    public static int noviceSpeedPermille(int level) {
        if (level >= PRACTICED_LEVEL) return 0; // Practiced clips carry their own timing.
        return Math.round(350f * Math.max(0, level) / (PRACTICED_LEVEL - 1));
    }
    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> MEDICAL_ITEMS =
        net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, FieldKit.id("medical_items"));

    public static void medicalItemFinished(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        var used = e.getItem();
        // Animated treatments report consumption at their own authoritative dose frame.
        if (used.getItem() instanceof dev.momo.fieldkit.medical.MedicalItem) return;
        if (used.is(MEDICAL_ITEMS)) { completedTreatment(p); return; }
        var potion = used.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
        if (potion != null && used.getItem() instanceof net.minecraft.world.item.PotionItem) {
            for (var effect : potion.getAllEffects()) {
                if (effect.getEffect().is(net.minecraft.world.effect.MobEffects.HEAL) || effect.getEffect().is(net.minecraft.world.effect.MobEffects.REGENERATION)) {
                    completedTreatment(p);
                    return;
                }
            }
        }
    }
    /** Count a consumed dose exactly once, whether standalone or taken from a container. */
    public static void completedTreatment(ServerPlayer p) {
        int current = medicalUses(p);
        if (current < Skill.CARE.threshold(Skill.CARE.maxLevel())) p.setData(FieldKit.MEDICAL_XP, current + 1);
    }
    public static void applyAttributes(ServerPlayer p) {
        var maxHealthAttr = p.getAttribute(Attributes.MAX_HEALTH);
        boolean firstBaseUpgrade = maxHealthAttr != null && maxHealthAttr.getModifier(FieldKit.id("base_health")) == null;
        skillModifier(p, Attributes.MAX_HEALTH, "base_health", dev.momo.fieldkit.PlayerVitals.BASE_MAX_HEALTH - 20.0, AttributeModifier.Operation.ADD_VALUE);
        skillModifier(p, Attributes.MAX_HEALTH, "skill_health", level(p, Skill.HEALTH), AttributeModifier.Operation.ADD_VALUE);
        if (firstBaseUpgrade && p.getHealth() > 0.0F && p.getHealth() <= 20.05F) {
            // Smoothly migrate fresh spawns & legacy 20-HP saves into the 100-HP scale
            p.setHealth(Math.min(p.getMaxHealth(), p.getHealth() * (dev.momo.fieldkit.PlayerVitals.BASE_MAX_HEALTH / 20.0F)));
        }
        skillModifier(p, Attributes.MOVEMENT_SPEED, "skill_speed", level(p, Skill.SPEED) * .01, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        skillModifier(p, Attributes.ARMOR, "skill_strength", level(p, Skill.STRENGTH) * .5, AttributeModifier.Operation.ADD_VALUE);
        skillModifier(p, Attributes.ARMOR_TOUGHNESS, "skill_tenacity", level(p, Skill.TENACITY) * .1, AttributeModifier.Operation.ADD_VALUE);
    }
    private static void skillModifier(Player p, Holder<Attribute> type, String key, double value, AttributeModifier.Operation operation) {
        var attribute = p.getAttribute(type);
        if (attribute == null) return;
        var id = FieldKit.id(key);
        var old = attribute.getModifier(id);
        if (old != null && old.amount() == value) return;
        if (old != null) attribute.removeModifier(id);
        if (value != 0) attribute.addPermanentModifier(new AttributeModifier(id, value, operation));
    }
    public static void immobilize(Player p, boolean full) {
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        var id = FieldKit.id("full_load");
        if (full && !speed.hasModifier(id)) speed.addTransientModifier(new AttributeModifier(id, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else if (!full && speed.hasModifier(id)) speed.removeModifier(id);
    }
    private Training() {}
}

package dev.momo.fieldkit.medical;

import dev.momo.fieldkit.FieldKit;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public enum Medicine {
    PAINKILLERS("painkillers", 6, 108, 51, 73, 42, 200, 20),
    BANDAGE("tactical_bandage", 3, 104, 65, 89, 56, 0, 0),
    ADRENALINE("adrenaline_injector", 1, 77, 43, 62, 37, 100, 40),
    MORPHINE("morphine_injector", 1, 77, 43, 62, 37, 200, 20),
    BLOOD("artificial_blood_injector", 1, 77, 43, 62, 37, 0, 0);

    public final String id;
    public final int doses;
    final int standalone, skilledStandalone, container, skilledContainer;
    private final int duration, healing;
    Medicine(String id, int doses, int standalone, int skilledStandalone, int container, int skilledContainer,
             int duration, int healing) {
        this.id=id; this.doses=doses; this.standalone=standalone; this.skilledStandalone=skilledStandalone;
        this.container=container; this.skilledContainer=skilledContainer; this.duration=duration; this.healing=healing;
    }

    void apply(ServerPlayer p) {
        switch (this) {
            case PAINKILLERS, MORPHINE -> {
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, this==MORPHINE ? 3600 : 6000, 0));
                if (this==MORPHINE) p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,3600,2));
            }
            case ADRENALINE -> p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,600,1));
            case BANDAGE -> p.heal(35);
            case BLOOD -> {
                p.heal(30);
                p.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST,400,1));
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,200,2));
                var cap=p.getAttribute(Attributes.MAX_ABSORPTION);
                var id=FieldKit.id("blood_absorption");
                float previous=p.getAbsorptionAmount();
                double existing=cap.getModifier(id)==null ? 0 : cap.getModifier(id).amount();
                cap.addOrReplacePermanentModifier(new AttributeModifier(id,Math.min(previous,existing)+25,AttributeModifier.Operation.ADD_VALUE));
                p.setAbsorptionAmount(previous+25);
            }
        }
        if (duration>0) {
            // Each completed dose has its own course, including overlapping doses and relogs.
            var data=p.getPersistentData();
            var timers=data.getIntArray("fieldkit_heal_"+id);
            timers=java.util.Arrays.copyOf(timers,timers.length+1);
            timers[timers.length-1]=duration;
            data.putIntArray("fieldkit_heal_"+id,timers);
        }
    }

    static void tick(ServerPlayer p) {
        var cap=p.getAttribute(Attributes.MAX_ABSORPTION);
        var blood=FieldKit.id("blood_absorption");
        if (p.getAbsorptionAmount()==0 && cap.hasModifier(blood)) cap.removeModifier(blood);
        var data=p.getPersistentData();
        for (var med:COURSES) {
            String key="fieldkit_heal_"+med.id;
            if (!data.contains(key)) continue;
            int[] timers=data.getIntArray(key);
            int count=0, points=0;
            for (int remaining:timers) {
                int elapsed=med.duration-remaining;
                points+=((elapsed+1)*med.healing)/med.duration-(elapsed*med.healing)/med.duration;
                if (remaining>1) timers[count++]=remaining-1;
            }
            if (points>0) p.heal(points);
            if (count==0) data.remove(key);
            else data.putIntArray(key,java.util.Arrays.copyOf(timers,count));
        }
    }
    private static final Medicine[] COURSES={PAINKILLERS,ADRENALINE,MORPHINE};
}

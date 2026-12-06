package dev.momo.fieldkit.armor;

import dev.momo.fieldkit.GearQuality;
import dev.momo.fieldkit.acoustics.AcousticProfile;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class HeadsetItem extends Item {
    private final String finish;
    private final AcousticProfile profile;
    private final GearQuality quality;

    public HeadsetItem(String finish) {
        this(finish, AcousticProfile.COMTAC_VIII, GearQuality.GOLD);
    }

    public HeadsetItem(String finish, AcousticProfile profile, GearQuality quality) {
        super(new Properties().stacksTo(1));
        this.finish = finish;
        this.profile = profile;
        this.quality = quality;
    }

    public AcousticProfile profile() { return profile; }
    public GearQuality quality() { return quality; }
    public double pickupRange() { return profile.frontRange(); }
    public float pickupGain() { return profile.tacticalGain(); }
    public float blastScale() { return profile.blastCeiling(); }
    public float ambientScale() { return profile.ambientScale(); }

    @Override public Component getName(ItemStack stack) {
        return Component.translatable("item.fieldkit.comtac8").withColor(quality.text);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("color.fieldkit.comtac8_" + finish).withColor(0xaaaaaa));
        int range = Math.round(profile.frontRange());
        int anc = profile.noiseReductionPercent();
        String rel = String.format(java.util.Locale.ROOT, "%.2fs", profile.releaseSeconds());
        tooltip.add(Component.translatable("tooltip.fieldkit.headset_specs", range, anc, rel).withColor(0x7fc4d8));
    }
}

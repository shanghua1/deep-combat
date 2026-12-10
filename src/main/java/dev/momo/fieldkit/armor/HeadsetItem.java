package dev.momo.fieldkit.armor;

import dev.momo.fieldkit.GearQuality;
import dev.momo.fieldkit.acoustics.AcousticProfile;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Modular tactical headset supporting two distinct physical configurations (never stacked):
 *  1) Bare-head / handheld / ground display: earcups_core + headband_bare
 *  2) Mounted on helmet ARC rail: earcups_core + rail_mounts (hides headband_bare & helmet default_headset)
 */
public final class HeadsetItem extends Item implements Equipable {
    private final String modelId;
    private final String nameKey;
    private final String colorKey;
    private final String descriptionKey;
    private final int defaultGrams;
    private final AcousticProfile profile;
    private final GearQuality quality;

    /** Legacy convenience constructor for 3M Peltor ComTac VIII finishes. */
    public HeadsetItem(String finish) {
        this("tactical_headset", "item.fieldkit.comtac8", "color.fieldkit.comtac8_" + finish,
            "description.fieldkit.comtac8", 380, AcousticProfile.COMTAC_VIII, GearQuality.GOLD);
    }

    public static HeadsetItem gssh01(String finish) {
        return new HeadsetItem("gssh01_headset", "item.fieldkit.gssh01", "color.fieldkit.gssh01_" + finish,
            "description.fieldkit.gssh01", 420, AcousticProfile.GSSH_RAW, GearQuality.GREEN);
    }

    public static HeadsetItem asSordin(String finish) {
        return new HeadsetItem("as_sordin_headset", "item.fieldkit.as_sordin", "color.fieldkit.as_sordin_" + finish,
            "description.fieldkit.as_sordin", 360, AcousticProfile.SORDIN_WARM, GearQuality.BLUE);
    }

    public HeadsetItem(String modelId, String nameKey, String colorKey, String descriptionKey,
                       int defaultGrams, AcousticProfile profile, GearQuality quality) {
        super(new Properties().stacksTo(1));
        this.modelId = modelId;
        this.nameKey = nameKey;
        this.colorKey = colorKey;
        this.descriptionKey = descriptionKey;
        this.defaultGrams = defaultGrams;
        this.profile = profile;
        this.quality = quality;
    }

    public String modelId() { return modelId; }
    public String descriptionKey() { return descriptionKey; }
    public int defaultGrams() { return defaultGrams; }
    public AcousticProfile profile() { return profile; }
    public GearQuality quality() { return quality; }
    public double pickupRange() { return profile.frontRange(); }
    public float pickupGain() { return profile.tacticalGain(); }
    public float blastScale() { return profile.blastCeiling(); }
    public float ambientScale() { return profile.ambientScale(); }

    @Override public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.HEAD; }

    @Override public EquipmentSlot getEquipmentSlot(ItemStack stack) { return EquipmentSlot.HEAD; }

    @Override public boolean canEquip(ItemStack stack, EquipmentSlot armorType, net.minecraft.world.entity.LivingEntity entity) {
        return armorType == EquipmentSlot.HEAD;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return swapWithEquipmentSlot(this, level, player, hand);
    }

    @Override public Component getName(ItemStack stack) {
        return Component.translatable(nameKey).withColor(quality.text);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(colorKey).withColor(0xaaaaaa));
        int range = Math.round(profile.frontRange());
        int anc = profile.noiseReductionPercent();
        String rel = String.format(java.util.Locale.ROOT, "%.2fs", profile.releaseSeconds());
        tooltip.add(Component.translatable("tooltip.fieldkit.headset_specs", range, anc, rel).withColor(0x7fc4d8));
    }
}

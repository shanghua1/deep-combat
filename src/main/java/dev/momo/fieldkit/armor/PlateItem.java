package dev.momo.fieldkit.armor;

import dev.momo.fieldkit.GearQuality;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class PlateItem extends BlockItem {
    final int armor, toughness;
    private final GearQuality quality;
    private final int defaultGrams;
    public PlateItem(PlateBlock block, int durability, int armor, int toughness, GearQuality quality, int defaultGrams) {
        super(block, new Properties().durability(durability));
        this.armor = armor;
        this.toughness = toughness;
        this.quality = quality;
        this.defaultGrams = defaultGrams;
    }
    public GearQuality quality() { return quality; }
    public int defaultGrams() { return defaultGrams; }
    @Override public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return repair.is(armor >= 4 ? dev.momo.fieldkit.FieldKit.AS_SUPPLY.get() : dev.momo.fieldkit.FieldKit.FX_SUPPLY.get());
    }
    @Override public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId()).withColor(quality.text);
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("refit.fieldkit.plate_profile", armor, toughness).withColor(0x86c5e8));
        tooltip.add(Component.translatable("refit.fieldkit.durability", stack.getMaxDamage() - stack.getDamageValue(),
            stack.getMaxDamage()).withColor(0xaaaaaa));
    }
}

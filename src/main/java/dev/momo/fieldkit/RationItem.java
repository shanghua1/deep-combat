package dev.momo.fieldkit;

import net.minecraft.network.chat.Component;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Military field rations: edible, weighted, quality-tiered, and upright-placeable for hideout display. */
public final class RationItem extends Item {
    private final int nutrition;
    private final GearQuality quality;
    private final int defaultGrams;

    public RationItem(int nutrition, float saturation, GearQuality quality, int defaultGrams) {
        super(new Properties()
            .stacksTo(8)
            .food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build()));
        this.nutrition = nutrition;
        this.quality = quality;
        this.defaultGrams = defaultGrams;
    }

    public int nutrition() { return nutrition; }
    public GearQuality quality() { return quality; }
    public int defaultGrams() { return defaultGrams; }

    @Override public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId()).withColor(quality.text);
    }
}

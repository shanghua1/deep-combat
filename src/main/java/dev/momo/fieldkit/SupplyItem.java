package dev.momo.fieldkit;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Tactical supply kits found in world chests or assembled at the workstation for upgrading gear. */
public final class SupplyItem extends Item {
    private final GearQuality quality;
    private final int defaultGrams;

    public SupplyItem(GearQuality quality, int defaultGrams) {
        super(new Properties().stacksTo(16));
        this.quality = quality;
        this.defaultGrams = defaultGrams;
    }

    public GearQuality quality() { return quality; }
    public int defaultGrams() { return defaultGrams; }

    @Override public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId()).withColor(quality.text);
    }
}

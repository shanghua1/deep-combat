package dev.momo.fieldkit;

import dev.momo.fieldkit.armor.HeadsetItem;
import dev.momo.fieldkit.armor.TacticalArmor;
import dev.momo.fieldkit.medical.MedicalItem;
import dev.momo.fieldkit.storage.JunkBox;
import net.minecraft.world.item.ItemStack;

public final class ItemProfile {
    private static final GearItem.Footprint SQUARE=new GearItem.Footprint(2,2);
    private static final GearItem.Footprint LEGS=new GearItem.Footprint(2,3), LEGS_TURNED=new GearItem.Footprint(3,2);
    private static final GearItem.Footprint CHEST=new GearItem.Footprint(3,4), BOX=new GearItem.Footprint(4,3);

    public static GearItem.Footprint size(ItemStack stack) {
        var item=stack.getItem();
        if (item instanceof GearItem gear) return gear.footprint(stack);
        boolean turned=GearItem.rotated(stack);
        if (item instanceof JunkBox.Item) return turned?CHEST:BOX;
        if (item instanceof HeadsetItem) return SQUARE;
        if (item instanceof TacticalArmor armor) return switch (armor.getType()) {
            case CHESTPLATE -> turned?BOX:CHEST;
            case LEGGINGS -> turned?LEGS_TURNED:LEGS;
            default -> SQUARE;
        };
        return GearItem.Footprint.SINGLE;
    }
    public static boolean large(ItemStack stack) {return size(stack)!=GearItem.Footprint.SINGLE;}
    public static GearQuality quality(ItemStack stack) {
        var item=stack.getItem();
        if (item instanceof GearItem gear) return gear.quality();
        if (item instanceof TacticalArmor || item instanceof HeadsetItem
            || item instanceof dev.momo.fieldkit.armor.WorkbenchBlock.Item) return GearQuality.GOLD;
        if (item instanceof dev.momo.fieldkit.armor.PlateItem plate) return plate.quality();
        if (item instanceof JunkBox.Item box) return box.quality();
        if (item instanceof SupplyItem supply) return supply.quality();
        if (item instanceof MedicalItem med) {
            if (med.kit) return GearQuality.PURPLE;
            return switch(med.medicine) {
                case BANDAGE, PAINKILLERS -> GearQuality.GREEN;
                case MORPHINE, ADRENALINE -> GearQuality.BLUE;
                case BLOOD -> GearQuality.PURPLE;
            };
        }
        return null;
    }
    private ItemProfile() {}
}

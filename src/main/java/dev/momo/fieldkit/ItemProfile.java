package dev.momo.fieldkit;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.block.AbstractGunSmithTableBlock;
import dev.momo.fieldkit.GearItem.Footprint;
import dev.momo.fieldkit.armor.HeadsetItem;
import dev.momo.fieldkit.armor.PlateItem;
import dev.momo.fieldkit.armor.TacticalArmor;
import dev.momo.fieldkit.armor.WorkbenchBlock;
import dev.momo.fieldkit.medical.MedicalItem;
import dev.momo.fieldkit.storage.JunkBox;
import java.util.Locale;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BeaconBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SmithingTableBlock;

public final class ItemProfile {
    private static final Footprint SQUARE = new Footprint(2, 2);
    private static final Footprint VANILLA_CHEST = new Footprint(3, 3);
    private static final Footprint WIDE_2X1 = new Footprint(2, 1), TALL_1X2 = new Footprint(1, 2);
    private static final Footprint LEGS = new Footprint(2, 3), LEGS_TURNED = new Footprint(3, 2);
    private static final Footprint CHEST = new Footprint(3, 4), BOX = new Footprint(4, 3);
    private static final Footprint RIFLE = new Footprint(4, 2), RIFLE_TURNED = new Footprint(2, 4);
    private static final Footprint HEAVY_GUN = new Footprint(5, 2), HEAVY_GUN_TURNED = new Footprint(2, 5);

    private static Footprint orient(Footprint normal, Footprint rotated, boolean turned) {
        return turned ? rotated : normal;
    }

    public static Footprint size(ItemStack stack) {
        var item = stack.getItem();
        if (item instanceof GearItem gear) return gear.footprint(stack);
        boolean turned = GearItem.rotated(stack);
        if (item instanceof JunkBox.Item) return orient(BOX, CHEST, turned);
        if (item instanceof HeadsetItem || item instanceof PlateItem || item instanceof WorkbenchBlock.Item) return SQUARE;
        if (item instanceof MedicalItem med) return med.kit ? SQUARE : Footprint.SINGLE;
        if (item instanceof TacticalArmor armor) return switch (armor.getType()) {
            case CHESTPLATE -> orient(CHEST, BOX, turned);
            case LEGGINGS -> orient(LEGS, LEGS_TURNED, turned);
            default -> SQUARE;
        };
        if (item instanceof IGun gun) {
            String type = TimelessAPI.getCommonGunIndex(gun.getGunId(stack))
                .map(index -> index.getType().toLowerCase(Locale.ROOT)).orElse("");
            return switch (type) {
                case "pistol" -> orient(WIDE_2X1, TALL_1X2, turned);
                case "smg" -> orient(LEGS_TURNED, LEGS, turned);
                case "rifle", "shotgun", "dmr" -> orient(RIFLE, RIFLE_TURNED, turned);
                case "sniper", "mg", "rpg" -> orient(HEAVY_GUN, HEAVY_GUN_TURNED, turned);
                default -> orient(LEGS_TURNED, LEGS, turned);
            };
        }
        if (item instanceof IAmmoBox) return orient(WIDE_2X1, TALL_1X2, turned);
        if (item instanceof IAttachment attachment) return switch (attachment.getType(stack)) {
            case SCOPE, MUZZLE, STOCK, EXTENDED_MAG -> orient(WIDE_2X1, TALL_1X2, turned);
            default -> Footprint.SINGLE;
        };
        if (item instanceof IAmmo) return Footprint.SINGLE;
        if (item instanceof ArmorItem armor) return switch (armor.getType()) {
            case CHESTPLATE -> VANILLA_CHEST;
            case LEGGINGS -> orient(LEGS, LEGS_TURNED, turned);
            default -> SQUARE;
        };
        if (item instanceof ShieldItem || item instanceof BedItem) return orient(LEGS, LEGS_TURNED, turned);
        if (item instanceof ElytraItem || item instanceof BoatItem || item instanceof MinecartItem) return SQUARE;
        if (item instanceof TieredItem || item instanceof FishingRodItem || item instanceof TridentItem || item instanceof MaceItem)
            return orient(TALL_1X2, WIDE_2X1, turned);
        if (item instanceof BowItem || item instanceof CrossbowItem)
            return orient(WIDE_2X1, TALL_1X2, turned);
        if (item instanceof BlockItem blockItem && isBulkyBlock(blockItem.getBlock())) return SQUARE;
        return Footprint.SINGLE;
    }

    private static boolean isBulkyBlock(Block block) {
        return block instanceof AbstractGunSmithTableBlock
            || block instanceof ShulkerBoxBlock
            || block instanceof ChestBlock
            || block instanceof EnderChestBlock
            || block instanceof BarrelBlock
            || block instanceof AbstractFurnaceBlock
            || block instanceof AnvilBlock
            || block instanceof EnchantingTableBlock
            || block instanceof CraftingTableBlock
            || block instanceof SmithingTableBlock
            || block instanceof BrewingStandBlock
            || block instanceof GrindstoneBlock
            || block instanceof BeaconBlock;
    }

    public static boolean large(ItemStack stack) { return size(stack) != Footprint.SINGLE; }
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

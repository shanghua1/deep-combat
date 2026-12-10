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
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SmithingTemplateItem;
import net.minecraft.world.item.SolidBucketItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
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
        if (item instanceof MedicalItem) return Footprint.SINGLE;
        if (item instanceof RationItem || item instanceof dev.momo.fieldkit.dogtag.DogTagItem) return Footprint.SINGLE;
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

    private static final Set<Item> RED_ITEMS = Set.of(
        Items.DRAGON_EGG, Items.ENCHANTED_GOLDEN_APPLE, Items.NETHERITE_BLOCK, Items.DRAGON_HEAD
    );
    private static final Set<Item> GOLD_ITEMS = Set.of(
        Items.NETHER_STAR, Items.BEACON, Items.HEART_OF_THE_SEA, Items.TOTEM_OF_UNDYING,
        Items.ELYTRA, Items.HEAVY_CORE, Items.MACE, Items.NETHERITE_INGOT,
        Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, Items.OMINOUS_TRIAL_KEY, Items.END_CRYSTAL, Items.CONDUIT
    );
    private static final Set<Item> PURPLE_ITEMS = Set.of(
        Items.DIAMOND, Items.DIAMOND_BLOCK, Items.DIAMOND_ORE, Items.DEEPSLATE_DIAMOND_ORE,
        Items.ANCIENT_DEBRIS, Items.NETHERITE_SCRAP, Items.TRIDENT, Items.SHULKER_SHELL,
        Items.ECHO_SHARD, Items.BREEZE_ROD, Items.RESPAWN_ANCHOR, Items.ENCHANTING_TABLE,
        Items.ENDER_CHEST, Items.RECOVERY_COMPASS, Items.DISC_FRAGMENT_5, Items.TRIAL_KEY,
        Items.WITHER_SKELETON_SKULL, Items.ENCHANTED_BOOK, Items.EXPERIENCE_BOTTLE, Items.GOLDEN_APPLE
    );
    private static final Set<Item> BLUE_ITEMS = Set.of(
        Items.EMERALD, Items.EMERALD_BLOCK, Items.EMERALD_ORE, Items.DEEPSLATE_EMERALD_ORE,
        Items.OBSIDIAN, Items.CRYING_OBSIDIAN, Items.BLAZE_ROD, Items.BLAZE_POWDER,
        Items.ENDER_PEARL, Items.ENDER_EYE, Items.GHAST_TEAR, Items.PHANTOM_MEMBRANE,
        Items.TURTLE_SCUTE, Items.TURTLE_HELMET, Items.CROSSBOW, Items.BREWING_STAND,
        Items.ANVIL, Items.CHIPPED_ANVIL, Items.DAMAGED_ANVIL, Items.SMITHING_TABLE,
        Items.JUKEBOX, Items.LODESTONE, Items.SPYGLASS, Items.NAME_TAG, Items.SADDLE,
        Items.DIAMOND_HORSE_ARMOR, Items.GOLDEN_HORSE_ARMOR, Items.WOLF_ARMOR, Items.NAUTILUS_SHELL,
        Items.SLIME_BALL, Items.SLIME_BLOCK, Items.MAGMA_CREAM, Items.AMETHYST_SHARD, Items.AMETHYST_BLOCK,
        Items.OMINOUS_BOTTLE, Items.WIND_CHARGE, Items.SNIFFER_EGG, Items.DRAGON_BREATH,
        Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION, Items.TIPPED_ARROW,
        Items.GLISTERING_MELON_SLICE, Items.GOLDEN_CARROT, Items.GOLD_BLOCK, Items.IRON_BLOCK
    );
    private static final Set<Item> GREEN_ITEMS = Set.of(
        Items.IRON_INGOT, Items.RAW_IRON, Items.IRON_ORE, Items.DEEPSLATE_IRON_ORE,
        Items.GOLD_INGOT, Items.RAW_GOLD, Items.GOLD_ORE, Items.DEEPSLATE_GOLD_ORE,
        Items.COPPER_INGOT, Items.RAW_COPPER, Items.COPPER_BLOCK, Items.REDSTONE, Items.REDSTONE_BLOCK,
        Items.LAPIS_LAZULI, Items.LAPIS_BLOCK, Items.QUARTZ, Items.QUARTZ_BLOCK,
        Items.GLOWSTONE_DUST, Items.GLOWSTONE, Items.PRISMARINE_SHARD, Items.PRISMARINE_CRYSTALS,
        Items.GUNPOWDER, Items.TNT, Items.BOW, Items.SHIELD, Items.SHEARS, Items.FLINT_AND_STEEL,
        Items.COMPASS, Items.CLOCK, Items.CHEST, Items.BARREL, Items.BLAST_FURNACE, Items.SMOKER,
        Items.GRINDSTONE, Items.STONECUTTER, Items.HOPPER, Items.PISTON, Items.STICKY_PISTON,
        Items.OBSERVER, Items.COMPARATOR, Items.REPEATER, Items.DISPENSER, Items.DROPPER,
        Items.BOOK, Items.WRITABLE_BOOK, Items.MAP, Items.FILLED_MAP,
        Items.COOKED_BEEF, Items.COOKED_PORKCHOP, Items.COOKED_MUTTON, Items.COOKED_CHICKEN,
        Items.COOKED_SALMON, Items.COOKED_COD, Items.CAKE, Items.PUMPKIN_PIE, Items.HONEY_BOTTLE
    );

    public static boolean large(ItemStack stack) { return size(stack) != Footprint.SINGLE; }
    public static GearQuality quality(ItemStack stack) {
        if (stack.isEmpty()) return null;
        var item = stack.getItem();
        if (item instanceof GearItem gear) return gear.quality();
        if (item instanceof TacticalArmor armor) return armor.quality();
        if (item instanceof WorkbenchBlock.Item) return GearQuality.GOLD;
        if (item instanceof HeadsetItem headset) return headset.quality();
        if (item instanceof PlateItem plate) return plate.quality();
        if (item instanceof JunkBox.Item box) return box.quality();
        if (item instanceof SupplyItem supply) return supply.quality();
        if (item instanceof RationItem ration) return ration.quality();
        if (item instanceof dev.momo.fieldkit.dogtag.DogTagItem) return dev.momo.fieldkit.dogtag.DogTagItem.qualityOf(stack);
        if (item instanceof MedicalItem med) {
            if (med.kit) return GearQuality.PURPLE;
            return switch(med.medicine) {
                case BANDAGE, PAINKILLERS -> GearQuality.GREEN;
                case MORPHINE, ADRENALINE -> GearQuality.BLUE;
                case BLOOD -> GearQuality.PURPLE;
            };
        }
        if (item instanceof IGun gun) return gunQuality(gun, stack);
        if (item instanceof IAmmo ammo) return ammoQuality(ammo, stack);
        if (item instanceof IAmmoBox box) return (box.isCreative(stack) || box.isAllTypeCreative(stack)) ? GearQuality.GOLD : GearQuality.BLUE;
        if (item instanceof IAttachment attachment) return attachmentQuality(attachment, stack);
        if (item instanceof BlockItem blockItem && blockItem.getBlock() instanceof AbstractGunSmithTableBlock) return GearQuality.GOLD;
        return vanillaQuality(stack, item);
    }

    private static GearQuality gunQuality(IGun gun, ItemStack stack) {
        ResourceLocation id = gun.getGunId(stack);
        String path = id == null ? "" : id.getPath().toLowerCase(Locale.ROOT);
        String type = TimelessAPI.getCommonGunIndex(id)
            .map(index -> index.getType().toLowerCase(Locale.ROOT)).orElse("");
        if ("rpg".equals(type) || path.contains("rpg") || path.contains("m107")
            || path.contains("m95") || path.contains("ai_awp") || path.contains("m320"))
            return GearQuality.GOLD;
        if ("sniper".equals(type) || "mg".equals(type)) return GearQuality.PURPLE;
        if ("rifle".equals(type) || "dmr".equals(type)) {
            if (path.contains("scar_h") || path.contains("hk416d") || path.contains("mk14") || path.contains("svd"))
                return GearQuality.PURPLE;
            return GearQuality.BLUE;
        }
        if ("smg".equals(type) || "shotgun".equals(type)) {
            if (path.contains("p90") || path.contains("vector45") || path.contains("aa12"))
                return GearQuality.BLUE;
            return GearQuality.GREEN;
        }
        if ("pistol".equals(type)) {
            if (path.contains("deagle") || path.contains("taurus500") || path.contains("timeless50"))
                return GearQuality.BLUE;
            return GearQuality.GREEN;
        }
        return GearQuality.BLUE;
    }

    private static GearQuality ammoQuality(IAmmo ammo, ItemStack stack) {
        ResourceLocation id = ammo.getAmmoId(stack);
        String path = id == null ? "" : id.getPath().toLowerCase(Locale.ROOT);
        if (path.contains("rpg_rocket")) return GearQuality.GOLD;
        if (path.contains("40mm") || path.contains("50bmg") || path.contains("338")) return GearQuality.PURPLE;
        if (path.contains("308") || path.contains("762x51") || path.contains("30_06")
            || path.contains("50ae") || path.contains("57x28") || path.contains("68x51")
            || path.contains("46x30") || path.contains("300blk")) return GearQuality.BLUE;
        if (path.contains("556x45") || path.contains("545x39") || path.contains("762x39")
            || path.contains("12g") || path.contains("357mag")) return GearQuality.GREEN;
        return GearQuality.WHITE;
    }

    private static GearQuality attachmentQuality(IAttachment attachment, ItemStack stack) {
        ResourceLocation id = attachment.getAttachmentId(stack);
        String path = id == null ? "" : id.getPath().toLowerCase(Locale.ROOT);
        return switch (attachment.getType(stack)) {
            case SCOPE -> (path.contains("sniper") || path.contains("elcan") || path.contains("lpvo")
                || path.contains("hd") || path.contains("contender") || path.contains("8x") || path.contains("10x"))
                ? GearQuality.PURPLE : GearQuality.BLUE;
            case MUZZLE, EXTENDED_MAG, STOCK -> GearQuality.BLUE;
            default -> GearQuality.GREEN;
        };
    }

    private static GearQuality vanillaQuality(ItemStack stack, Item item) {
        if (RED_ITEMS.contains(item)) return GearQuality.RED;
        if (GOLD_ITEMS.contains(item)
            || (item instanceof TieredItem tiered && tiered.getTier() == Tiers.NETHERITE)
            || (item instanceof ArmorItem armor && "netherite".equals(armorMaterial(armor))))
            return GearQuality.GOLD;
        if (PURPLE_ITEMS.contains(item)
            || (item instanceof TieredItem tiered && tiered.getTier() == Tiers.DIAMOND)
            || (item instanceof ArmorItem armor && "diamond".equals(armorMaterial(armor)))
            || (item instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock)
            || item instanceof SmithingTemplateItem
            || stack.has(DataComponents.JUKEBOX_PLAYABLE))
            return GearQuality.PURPLE;
        if (BLUE_ITEMS.contains(item)) return GearQuality.BLUE;
        if (GREEN_ITEMS.contains(item)
            || (item instanceof TieredItem tiered && (tiered.getTier() == Tiers.IRON || tiered.getTier() == Tiers.GOLD))
            || (item instanceof ArmorItem armor && switch (armorMaterial(armor)) {
                case "iron", "gold", "chainmail" -> true;
                default -> false;
            })
            || item instanceof BucketItem || item instanceof MilkBucketItem || item instanceof SolidBucketItem
            || item instanceof MinecartItem)
            return GearQuality.GREEN;
        return GearQuality.WHITE;
    }

    private static String armorMaterial(ArmorItem armor) {
        return armor.getMaterial().unwrapKey().map(k -> k.location().getPath()).orElse("");
    }

    private ItemProfile() {}
}

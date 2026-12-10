package dev.momo.fieldkit;

import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.block.AbstractGunSmithTableBlock;
import dev.momo.fieldkit.armor.HeadsetItem;
import dev.momo.fieldkit.armor.PlateItem;
import dev.momo.fieldkit.armor.TacticalArmor;
import dev.momo.fieldkit.armor.WorkbenchBlock;
import dev.momo.fieldkit.medical.MedicalItem;
import dev.momo.fieldkit.storage.JunkBox;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.AnimalArmorItem;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BookItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.BrushItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ExperienceBottleItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.HoneyBottleItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.KnowledgeBookItem;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SolidBucketItem;
import net.minecraft.world.item.SpyglassItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.WritableBookItem;
import net.minecraft.world.item.WrittenBookItem;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.BeaconBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DropperBlock;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SmithingTableBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.WoolCarpetBlock;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class CarryRules {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.DoubleValue YELLOW = BUILDER.comment("Over this weight, player enters encumbered state (slower sprinting & movement).")
        .defineInRange("yellowThresholdKg", 40.0, 0.0, 100_000.0);
    private static final ModConfigSpec.DoubleValue RED = BUILDER.comment("Over this weight, sprinting and jumping are disabled. Must exceed yellowThresholdKg.")
        .defineInRange("redThresholdKg", 70.0, 0.001, 100_001.0);
    private static final ModConfigSpec.DoubleValue LIMIT = BUILDER.comment("At this weight the player can no longer move voluntarily.")
        .defineInRange("maximumKg", 90.0, 0.002, 100_002.0);
    public static final ModConfigSpec CONFIG = BUILDER.build();
    private static final net.minecraft.resources.ResourceLocation GEAR_SPEED = FieldKit.id("rig_mobility");
    private static final net.minecraft.resources.ResourceLocation LOAD_SPEED = FieldKit.id("carry_burden");
    private static final java.util.Map<ServerPlayer, ItemStack> SYNCED_RIGS = new java.util.WeakHashMap<>();
    private static final java.util.Map<ServerPlayer, ItemStack> SYNCED_BAGS = new java.util.WeakHashMap<>();

    public static void tick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var equipment = player.getData(FieldKit.EQUIPMENT);
        // Older saves may have a sling in the backpack mount. Move the original stack with its contents.
        var oldPack = equipment.getStackInSlot(GearItem.Mount.BACKPACK.ordinal());
        if (oldPack.getItem() instanceof GearItem gear && gear.mount() == GearItem.Mount.RIG
                && player.containerMenu == player.inventoryMenu) {
            if (equipment.getStackInSlot(0).isEmpty() && !dev.momo.fieldkit.armor.TacticalArmor.hasStorage(
                    player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST))) {
                equipment.setStackInSlot(0, oldPack);
                equipment.setStackInSlot(1, ItemStack.EMPTY);
            } else {
                var inventory = player.getInventory();
                int slot = dev.momo.fieldkit.menu.GearGrid.freeSlot(inventory, oldPack);
                if (slot >= 0 && slot < dev.momo.fieldkit.menu.GearGrid.PLAYER_SLOTS) {
                    inventory.setItem(slot, oldPack);
                    equipment.setStackInSlot(1, ItemStack.EMPTY);
                }
            }
        }
        ItemStack rig = equipment.getStackInSlot(0), bag = equipment.getStackInSlot(1);
        ItemStack prevRig = SYNCED_RIGS.get(player);
        ItemStack prevBag = SYNCED_BAGS.get(player);
        if (prevRig == null || prevBag == null || !ItemStack.matches(prevRig, rig) || !ItemStack.matches(prevBag, bag)) {
            SYNCED_RIGS.put(player, rig.copy());
            SYNCED_BAGS.put(player, bag.copy());
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new FieldKit.SyncRig(rig.copy(), bag.copy()));
        }
        if (!rig.isEmpty() && dev.momo.fieldkit.armor.TacticalArmor.hasStorage(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST))) {
            // Commands, dispensers and other mods can bypass the loadout's equip checks.
            equipment.setStackInSlot(0, ItemStack.EMPTY);
            player.drop(rig, false);
            rig = ItemStack.EMPTY;
        }
        int speedPercent = wornSpeed(rig) + wornSpeed(bag);
        for (var stack:player.getArmorSlots()) if (stack.getItem() instanceof dev.momo.fieldkit.armor.TacticalArmor armor)
            speedPercent+=armor.wornSpeed();
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            var previous = speed.getModifier(GEAR_SPEED);
            double amount = speedPercent / 100.0;
            if (previous != null && previous.amount() != amount) speed.removeModifier(GEAR_SPEED);
            if (speedPercent != 0 && (previous == null || previous.amount() != amount))
                speed.addTransientModifier(new AttributeModifier(GEAR_SPEED, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        long sum = (long)mass(rig) + mass(bag) + mass(player.containerMenu.getCarried());
        var inv = player.getInventory();
        // Gracefully migrate any legacy offhand item (slot 40) from older saves into hotbar/pockets/gear
        ItemStack legacyOff = inv.offhand.get(0);
        if (!legacyOff.isEmpty()) {
            inv.offhand.set(0, ItemStack.EMPTY);
            ItemStack copy = legacyOff.copy();
            int dest = dev.momo.fieldkit.menu.GearGrid.pickupSlot(inv, copy);
            if (dest >= 0) {
                inv.setItem(dest, copy);
            } else if (!dev.momo.fieldkit.menu.GearGrid.storeInEquipped(inv, copy) && !copy.isEmpty()) {
                player.drop(copy, false);
            }
        }
        for (int i = 0; i < inv.getContainerSize(); i++) sum += mass(inv.getItem(i));
        // Inputs on the player's own 2x2 crafting grid are still being carried.
        for (int i = 1; i <= 4; i++) sum += mass(player.inventoryMenu.getSlot(i).getItem());
        dev.momo.fieldkit.menu.GearGrid.sanitizeSelected(inv);
        double scale = 1 + .02 * dev.momo.fieldkit.skill.Training.level(player, dev.momo.fieldkit.skill.Skill.LOAD);
        int yellow = (int)Math.round(YELLOW.get() * 1000 * scale);
        int red = Math.max(yellow + 1, (int)Math.round(RED.get() * 1000 * scale));
        int limit = Math.max(red + 1, (int)Math.round(LIMIT.get() * 1000 * scale));
        var registry=net.minecraft.core.registries.BuiltInRegistries.ITEM;
        var state = new CarryState((int)Math.min(Integer.MAX_VALUE, sum), yellow, red, limit, registry.getKey(rig.getItem()),registry.getKey(bag.getItem()), speedPercent);
        if (!state.equals(player.getData(FieldKit.CARRY))) player.setData(FieldKit.CARRY, state);
        if (speed != null) {
            double burden = loadSpeedPenalty(player, state);
            var prevBurden = speed.getModifier(LOAD_SPEED);
            if (prevBurden != null && Math.abs(prevBurden.amount() - burden) > 1e-4) speed.removeModifier(LOAD_SPEED);
            if (burden < -1e-4 && (prevBurden == null || Math.abs(prevBurden.amount() - burden) > 1e-4))
                speed.addTransientModifier(new AttributeModifier(LOAD_SPEED, burden, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        dev.momo.fieldkit.skill.Training.immobilize(player, state.full() && !player.getAbilities().flying && !player.isSpectator());
        // Yellow zone (40-70kg) allows slower sprinting; only Red zone (>70kg) disables sprinting & jumping.
        if (player.isSprinting() && CarryState.movementTier(player) == CarryState.Tier.RED) player.setSprinting(false);
    }

    private static double loadSpeedPenalty(ServerPlayer player, CarryState state) {
        if (player.isSpectator() || player.getAbilities().flying) return 0.0;
        int grams = state.grams();
        if (grams <= state.yellowAt()) return 0.0;
        if (grams <= state.redAt()) {
            double t = (double) (grams - state.yellowAt()) / Math.max(1, state.redAt() - state.yellowAt());
            // Smooth -8% -> -25% slowdown across Yellow zone (still able to sprint, just heavier/slower)
            return -(0.08 + 0.17 * t);
        }
        double t = Math.min(1.0, (double) (grams - state.redAt()) / Math.max(1, state.limit() - state.redAt()));
        // Heavy -28% -> -45% slowdown across Red zone (walk-only)
        return -(0.28 + 0.17 * t);
    }
    public static int mass(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        long unit = unitGrams(stack);
        var container = stack.get(DataComponents.CONTAINER);
        if (container != null && container != ItemContainerContents.EMPTY)
            for (ItemStack child : container.nonEmptyItems()) unit += mass(child);
        var attachments = stack.get(FieldKit.ARMOR_ATTACHMENTS.get());
        if (attachments != null) for (ItemStack child : attachments.nonEmptyItems()) unit += mass(child);
        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && bundle != BundleContents.EMPTY)
            for (ItemStack child : bundle.items()) unit += mass(child);
        return (int)Math.min(Integer.MAX_VALUE, Math.min(Integer.MAX_VALUE, unit) * stack.getCount());
    }
    private static int wornSpeed(ItemStack stack) { return stack.getItem() instanceof GearItem gear ? gear.speedPercent() : 0; }
    public static void defaultWeights(ModifyDefaultComponentsEvent event) {
        var weight = FieldKit.WEIGHT_GRAMS.get();
        event.getAllItems().filter(item -> item != Items.AIR && !item.components().has(weight))
            .forEach(item -> event.modify(item, builder -> builder.set(weight, defaultGrams(item))));
    }
    public static int unitGrams(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        var item = stack.getItem();
        if (!(item instanceof MedicalItem) && !(item instanceof RationItem)) {
            if (item instanceof IGun gun) return gunGrams(gun, stack);
            if (item instanceof IAmmo ammo) return caliberGrams(ammo.getAmmoId(stack));
            if (item instanceof IAmmoBox box) return ammoBoxGrams(box, stack);
            if (item instanceof IAttachment att) return attachmentGrams(att.getAttachmentId(stack), att.getType(stack));
        }
        return Math.max(0, stack.getOrDefault(FieldKit.WEIGHT_GRAMS.get(), 0));
    }

    private static int gunGrams(IGun gun, ItemStack stack) {
        var index = TimelessAPI.getCommonGunIndex(gun.getGunId(stack)).orElse(null);
        float weightKg = index != null && index.getGunData() != null ? index.getGunData().getWeight() : 0f;
        long total = weightKg > 0f ? Math.round(weightKg * 1000f) : fallbackGunGrams(index != null ? index.getType() : "");
        int rounds = Math.max(0, gun.getCurrentAmmoCount(stack)) + (gun.hasBulletInBarrel(stack) ? 1 : 0);
        if (rounds > 0) {
            ResourceLocation ammoId = index != null && index.getGunData() != null ? index.getGunData().getAmmoId() : null;
            total += (long) rounds * caliberGrams(ammoId);
        }
        for (AttachmentType type : AttachmentType.values()) {
            if (type == AttachmentType.NONE) continue;
            ResourceLocation attId = gun.getAttachmentId(stack, type);
            if (attId != null && !DefaultAssets.isEmptyAttachmentId(attId)) total += attachmentGrams(attId, type);
        }
        return (int) Math.min(Integer.MAX_VALUE, total);
    }

    private static int fallbackGunGrams(String gunType) {
        if (gunType == null) return 3_200;
        return switch (gunType.toLowerCase(Locale.ROOT)) {
            case "pistol" -> 950;
            case "smg" -> 2_600;
            case "rifle" -> 3_600;
            case "shotgun" -> 3_500;
            case "dmr" -> 4_100;
            case "sniper" -> 5_200;
            case "mg" -> 7_500;
            case "rpg" -> 6_800;
            default -> 3_200;
        };
    }

    private static int ammoBoxGrams(IAmmoBox box, ItemStack stack) {
        int count = box.isCreative(stack) || box.isAllTypeCreative(stack) ? 0 : Math.max(0, box.getAmmoCount(stack));
        return (int) Math.min(Integer.MAX_VALUE, 350L + (long) count * caliberGrams(box.getAmmoId(stack)));
    }

    private static int attachmentGrams(ResourceLocation attId, AttachmentType type) {
        if (attId != null) {
            var index = TimelessAPI.getCommonAttachmentIndex(attId).orElse(null);
            if (index != null && index.getData() != null && index.getData().getWeight() > 0f)
                return Math.round(index.getData().getWeight() * 1000f);
        }
        if (type == null) return 200;
        return switch (type) {
            case SCOPE -> 380;
            case MUZZLE -> 280;
            case STOCK -> 350;
            case EXTENDED_MAG -> 260;
            case GRIP -> 160;
            case LASER -> 180;
            default -> 200;
        };
    }

    private static int caliberGrams(ResourceLocation ammoId) {
        if (ammoId == null) return 18;
        String path = ammoId.getPath().toLowerCase(Locale.ROOT);
        if (path.contains("rocket") || path.equals("rpg_rocket")) return 1_200;
        if (path.contains("40mm") || path.contains("grenade")) return 450;
        if (path.contains("20x82")) return 140;
        if (path.contains("50bmg")) return 115;
        if (path.contains("338")) return 65;
        if (path.contains("50ae") || path.contains("500mag")) return 50;
        if (path.contains("12g") || path.contains("shot") || path.contains("gauge")) return 45;
        if (path.contains("45_70")) return 32;
        if (path.contains("762x54") || path.contains("792x57") || path.contains("30_06")) return 28;
        if (path.contains("762x51") || path.contains("308") || path.contains("68x51")) return 24;
        if (path.contains("762x39") || path.contains("6x43")) return 20;
        if (path.contains("300blk") || path.contains("556x45") || path.contains("545x39") || path.contains("58x42")) return 15;
        if (path.contains("46x30") || path.contains("57x28")) return 12;
        if (path.contains("45acp") || path.contains("357mag")) return 18;
        if (path.contains("9mm") || path.contains("762x25")) return 12;
        if (path.contains("22wmr") || path.contains("22lr")) return 6;
        return 18;
    }

    private static int defaultGrams(Item item) {
        if (item instanceof GearItem gear) return gear.defaultGrams();
        if (item instanceof TacticalArmor armor) return armor.defaultGrams();
        if (item instanceof PlateItem plate) return plate.defaultGrams();
        if (item instanceof HeadsetItem headset) return headset.defaultGrams();
        if (item instanceof MedicalItem med) return med.defaultGrams();
        if (item instanceof JunkBox.Item box) return box.defaultGrams();
        if (item instanceof SupplyItem supply) return supply.defaultGrams();
        if (item instanceof RationItem ration) return ration.defaultGrams();
        if (item instanceof dev.momo.fieldkit.dogtag.DogTagItem) return 30;
        if (item instanceof WorkbenchBlock.Item) return 12_000;
        if (item instanceof ArmorItem armor) return vanillaArmorGrams(armor);
        if (item instanceof TieredItem tiered) return tieredToolGrams(tiered);
        if (item instanceof ShieldItem) return 3_000;
        if (item instanceof ElytraItem) return 1_200;
        if (item instanceof BowItem) return 900;
        if (item instanceof CrossbowItem) return 1_600;
        if (item instanceof TridentItem) return 2_200;
        if (item instanceof MaceItem) return 2_800;
        if (item instanceof AnimalArmorItem) return 2_400;
        if (item instanceof BoatItem) return BuiltInRegistries.ITEM.getKey(item).getPath().contains("chest") ? 3_500 : 3_000;
        if (item instanceof MinecartItem) return 3_500;
        if (item instanceof BedItem) return 2_200;
        if (item == Items.BUCKET) return 400;
        if (item instanceof BucketItem || item instanceof MilkBucketItem || item instanceof SolidBucketItem) return 1_400;
        if (item instanceof PotionItem || item instanceof ExperienceBottleItem || item instanceof HoneyBottleItem
            || item == Items.GLASS_BOTTLE || item == Items.DRAGON_BREATH || item == Items.OMINOUS_BOTTLE) return 250;
        if (item instanceof FishingRodItem || item instanceof ShearsItem || item instanceof FlintAndSteelItem
            || item instanceof BrushItem || item instanceof SpyglassItem) return 350;
        if (item instanceof BookItem || item instanceof WrittenBookItem || item instanceof WritableBookItem
            || item instanceof EnchantedBookItem || item instanceof KnowledgeBookItem) return 250;
        if (item instanceof ArrowItem || item instanceof DyeItem) return 25;
        if (item instanceof BlockItem blockItem) return blockGrams(item, blockItem.getBlock());
        return miscItemGrams(item);
    }

    private static int vanillaArmorGrams(ArmorItem armor) {
        String material = armor.getMaterial().unwrapKey().map(k -> k.location().getPath()).orElse("");
        var type = armor.getType();
        return switch (material) {
            case "leather" -> switch (type) {
                case HELMET -> 350; case CHESTPLATE -> 900; case LEGGINGS -> 650; case BOOTS -> 400; case BODY -> 700;
            };
            case "chainmail" -> switch (type) {
                case HELMET -> 800; case CHESTPLATE -> 2_200; case LEGGINGS -> 1_600; case BOOTS -> 900; case BODY -> 1_800;
            };
            case "iron" -> switch (type) {
                case HELMET -> 1_100; case CHESTPLATE -> 3_000; case LEGGINGS -> 2_100; case BOOTS -> 1_000; case BODY -> 2_200;
            };
            case "gold" -> switch (type) {
                case HELMET -> 1_400; case CHESTPLATE -> 3_800; case LEGGINGS -> 2_700; case BOOTS -> 1_400; case BODY -> 2_800;
            };
            case "diamond" -> switch (type) {
                case HELMET -> 1_200; case CHESTPLATE -> 3_200; case LEGGINGS -> 2_300; case BOOTS -> 1_200; case BODY -> 2_400;
            };
            case "netherite" -> switch (type) {
                case HELMET -> 1_500; case CHESTPLATE -> 4_000; case LEGGINGS -> 2_900; case BOOTS -> 1_500; case BODY -> 3_000;
            };
            case "turtle" -> 900;
            case "armadillo" -> 1_200;
            default -> 1_000;
        };
    }

    private static int tieredToolGrams(TieredItem tiered) {
        if (tiered.getTier() instanceof Tiers tier) {
            return switch (tier) {
                case WOOD -> 400;
                case STONE -> 700;
                case IRON -> 1_000;
                case DIAMOND -> 1_200;
                case GOLD -> 1_400;
                case NETHERITE -> 1_600;
            };
        }
        return 900;
    }

    private static int blockGrams(Item item, Block block) {
        if (block instanceof AbstractGunSmithTableBlock) return 12_000;
        if (block instanceof AnvilBlock) return 6_000;
        if (block instanceof ShulkerBoxBlock) return 1_200;
        if (block instanceof ChestBlock || block instanceof BarrelBlock || block instanceof CraftingTableBlock) return 1_500;
        if (block instanceof EnderChestBlock || block instanceof AbstractFurnaceBlock || block instanceof EnchantingTableBlock
            || block instanceof SmithingTableBlock || block instanceof BeaconBlock || block instanceof RespawnAnchorBlock) return 2_200;
        if (block instanceof BrewingStandBlock || block instanceof GrindstoneBlock
            || block instanceof DispenserBlock || block instanceof DropperBlock || block instanceof HopperBlock) return 1_800;
        if (block == Blocks.NETHERITE_BLOCK) return 3_500;
        if (block == Blocks.OBSIDIAN || block == Blocks.CRYING_OBSIDIAN || block == Blocks.REINFORCED_DEEPSLATE) return 2_500;
        if (block == Blocks.IRON_BLOCK || block == Blocks.GOLD_BLOCK || block == Blocks.COPPER_BLOCK
            || block == Blocks.DIAMOND_BLOCK || block == Blocks.EMERALD_BLOCK || block == Blocks.LAPIS_BLOCK
            || block == Blocks.REDSTONE_BLOCK || block == Blocks.RAW_IRON_BLOCK || block == Blocks.RAW_GOLD_BLOCK
            || block == Blocks.RAW_COPPER_BLOCK || block == Blocks.COAL_BLOCK) return 1_800;
        if (block instanceof LeavesBlock || block instanceof WoolCarpetBlock || block instanceof BushBlock
            || block instanceof BaseTorchBlock || block instanceof VineBlock || block instanceof BannerBlock
            || block instanceof LadderBlock || block instanceof BaseRailBlock || block instanceof ScaffoldingBlock
            || block instanceof SnowLayerBlock) return 25;
        if (block instanceof StainedGlassBlock || block instanceof TransparentBlock || block instanceof IronBarsBlock) return 80;
        String path = BuiltInRegistries.ITEM.getKey(item).getPath();
        if (path.endsWith("_wool")) return 40;
        if (path.contains("glass")) return 80;
        if (path.endsWith("_log") || path.endsWith("_wood") || path.endsWith("_stem") || path.endsWith("_hyphae")) return 180;
        if (path.endsWith("_planks") || path.contains("oak_") || path.contains("spruce_") || path.contains("birch_")
            || path.contains("jungle_") || path.contains("acacia_") || path.contains("dark_oak_")
            || path.contains("mangrove_") || path.contains("cherry_") || path.contains("bamboo_")
            || path.contains("crimson_") || path.contains("warped_")) return 100;
        if (path.contains("dirt") || path.contains("sand") || path.contains("gravel") || path.contains("clay")
            || path.contains("mud") || path.equals("netherrack") || path.equals("soul_soil")) return 100;
        if (path.contains("stone") || path.contains("deepslate") || path.contains("granite") || path.contains("diorite")
            || path.contains("andesite") || path.contains("tuff") || path.contains("basalt") || path.contains("brick")
            || path.contains("terracotta") || path.contains("concrete") || path.contains("_ore")) return 150;
        return 120;
    }

    private static int miscItemGrams(Item item) {
        if (item == Items.IRON_NUGGET || item == Items.GOLD_NUGGET) return 30;
        if (item == Items.FEATHER || item == Items.PAPER || item == Items.STRING || item == Items.STICK
            || item == Items.WHEAT_SEEDS || item == Items.PUMPKIN_SEEDS || item == Items.MELON_SEEDS
            || item == Items.BEETROOT_SEEDS || item == Items.SUGAR || item == Items.BONE_MEAL) return 25;
        if (item == Items.RAW_COPPER || item == Items.RAW_IRON || item == Items.RAW_GOLD) return 250;
        if (item == Items.COPPER_INGOT) return 350;
        if (item == Items.IRON_INGOT) return 450;
        if (item == Items.GOLD_INGOT) return 500;
        if (item == Items.NETHERITE_INGOT) return 800;
        if (item == Items.NETHERITE_SCRAP) return 400;
        if (item == Items.BRICK || item == Items.NETHER_BRICK) return 200;
        if (item == Items.COAL || item == Items.CHARCOAL || item == Items.FLINT || item == Items.GUNPOWDER) return 80;
        if (item == Items.DIAMOND || item == Items.EMERALD || item == Items.LAPIS_LAZULI || item == Items.QUARTZ
            || item == Items.AMETHYST_SHARD || item == Items.REDSTONE || item == Items.GLOWSTONE_DUST
            || item == Items.PRISMARINE_SHARD || item == Items.PRISMARINE_CRYSTALS || item == Items.ECHO_SHARD) return 70;
        if (item == Items.ENDER_PEARL || item == Items.ENDER_EYE || item == Items.BLAZE_ROD
            || item == Items.SLIME_BALL || item == Items.MAGMA_CREAM || item == Items.BONE || item == Items.LEATHER) return 120;
        if (item == Items.GOLDEN_APPLE || item == Items.ENCHANTED_GOLDEN_APPLE || item == Items.GOLDEN_CARROT) return 350;
        if (item.components().has(DataComponents.FOOD)) return 100;
        return 80;
    }
    private CarryRules() {}
}

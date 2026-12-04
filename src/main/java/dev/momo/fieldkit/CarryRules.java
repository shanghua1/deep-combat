package dev.momo.fieldkit;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class CarryRules {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.DoubleValue YELLOW = BUILDER.comment("Over this weight, sprinting is disabled.")
        .defineInRange("yellowThresholdKg", 20.0, 0.0, 100_000.0);
    private static final ModConfigSpec.DoubleValue RED = BUILDER.comment("Over this weight, jumping is also disabled. Must exceed yellowThresholdKg.")
        .defineInRange("redThresholdKg", 35.0, 0.001, 100_001.0);
    private static final ModConfigSpec.DoubleValue LIMIT = BUILDER.comment("At this weight the player can no longer move voluntarily.")
        .defineInRange("maximumKg", 45.0, 0.002, 100_002.0);
    public static final ModConfigSpec CONFIG = BUILDER.build();
    private static final net.minecraft.resources.ResourceLocation GEAR_SPEED = FieldKit.id("rig_mobility");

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
                if (slot >= 0 && (slot < 15 || slot == 40)) {
                    inventory.setItem(slot, oldPack);
                    equipment.setStackInSlot(1, ItemStack.EMPTY);
                }
            }
        }
        ItemStack rig = equipment.getStackInSlot(0), bag = equipment.getStackInSlot(1);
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
        for (int i = 0; i < inv.getContainerSize(); i++) sum += mass(inv.getItem(i));
        // Inputs on the player's own 2x2 crafting grid are still being carried.
        for (int i = 1; i <= 4; i++) sum += mass(player.inventoryMenu.getSlot(i).getItem());
        double scale = 1 + .02 * dev.momo.fieldkit.skill.Training.level(player, dev.momo.fieldkit.skill.Skill.LOAD);
        int yellow = (int)Math.round(YELLOW.get() * 1000 * scale);
        int red = Math.max(yellow + 1, (int)Math.round(RED.get() * 1000 * scale));
        int limit = Math.max(red + 1, (int)Math.round(LIMIT.get() * 1000 * scale));
        var registry=net.minecraft.core.registries.BuiltInRegistries.ITEM;
        var state = new CarryState((int)Math.min(Integer.MAX_VALUE, sum), yellow, red, limit, registry.getKey(rig.getItem()),registry.getKey(bag.getItem()), speedPercent);
        if (!state.equals(player.getData(FieldKit.CARRY))) player.setData(FieldKit.CARRY, state);
        dev.momo.fieldkit.skill.Training.immobilize(player, state.full() && !player.getAbilities().flying && !player.isSpectator());
        if (player.isSprinting() && CarryState.movementTier(player) != CarryState.Tier.GREEN) player.setSprinting(false);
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
        return Math.max(0, stack.getOrDefault(FieldKit.WEIGHT_GRAMS.get(), 0));
    }
    private static int defaultGrams(Item item) {
        if (item instanceof GearItem gear) return gear.defaultGrams();
        if (item instanceof dev.momo.fieldkit.armor.TacticalArmor armor) return armor.defaultGrams();
        if (item instanceof dev.momo.fieldkit.armor.PlateItem plate) return plate.defaultGrams();
        if (item instanceof dev.momo.fieldkit.armor.HeadsetItem) return 380;
        if (item instanceof dev.momo.fieldkit.medical.MedicalItem med) return med.defaultGrams();
        if (item instanceof dev.momo.fieldkit.storage.JunkBox.Item box) return box.defaultGrams();
        if (item instanceof SupplyItem supply) return supply.defaultGrams();
        if (item instanceof dev.momo.fieldkit.armor.WorkbenchBlock.Item) return 12_000;
        if (item instanceof ArmorItem) return 1_000;
        if (item == Items.SHIELD) return 1_500;
        if (item == Items.IRON_INGOT || item == Items.COPPER_INGOT || item == Items.GOLD_INGOT) return 500;
        if (item == Items.ARROW || item == Items.FEATHER || item == Items.PAPER || item == Items.STRING) return 25;
        if (item instanceof BlockItem) return 250;
        return 100;
    }
    private CarryRules() {}
}

package dev.momo.fieldkit.armor;

import dev.momo.fieldkit.GearQuality;
import dev.momo.fieldkit.acoustics.AcousticProfile;
import dev.momo.fieldkit.layout.GridShape;
import dev.momo.fieldkit.layout.LoadoutLayout;
import dev.momo.fieldkit.layout.SlotFrame;
import dev.momo.fieldkit.layout.SlotGroup;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredRegister;

public record ArmorCatalog(Supplier<TacticalArmor> helmet, Supplier<TacticalArmor> vest,
                           Supplier<TacticalArmor> leggings, Supplier<TacticalArmor> boots,
                           Supplier<TacticalArmor> pasgtHelmet, Supplier<TacticalArmor> ar12RigArmor,
                           Supplier<TacticalArmor> bduLeggings, Supplier<TacticalArmor> txBoots,
                           List<Supplier<TacticalArmor>> rsh4Helmets, List<Supplier<TacticalArmor>> rbavArmors,
                           List<Supplier<TacticalArmor>> rg4Leggings, List<Supplier<TacticalArmor>> rbxBoots,
                           List<Supplier<TacticalArmor>> exo5Helmets, List<Supplier<TacticalArmor>> exo5Armors,
                           List<Supplier<TacticalArmor>> exo5Leggings, List<Supplier<TacticalArmor>> exo5Boots,
                           Supplier<WorkbenchBlock> bench, List<Supplier<PlateBlock>> plates,
                           List<Supplier<? extends Item>> items) {

    private static final List<String> T4_SKINS = List.of("", "night_crimson", "desert_sand", "arctic_cobalt");
    private static final List<String> T5_SKINS = List.of("", "obsidian_gold", "crimson_titan", "cobalt_aegis");

    private static SlotGroup rect(int x, int y, int columns, int rows) {
        return LoadoutLayout.group(x, y, new GridShape(Collections.nCopies(rows, "#".repeat(columns)).toArray(String[]::new)), SlotFrame.VANILLA);
    }

    public static ArmorCatalog register(DeferredRegister.Blocks blocks, DeferredRegister.Items items) {
        var equipment = new ArrayList<Supplier<? extends Item>>();

        // --- Gold Flagship Arctic Snow Set (AS-EXFIL / AS-IOTV / AS-Crye / AS-Lowa) ---
        var helmet = piece(items, "as_exfil_helmet", ArmorItem.Type.HELMET, 10, 4, ArmorRefit.Slot.HEADSET);
        var vest = piece(items, "as_iotv_armor", ArmorItem.Type.CHESTPLATE, 12, 6, ArmorRefit.Slot.FRONT, ArmorRefit.Slot.BACK);
        var leggings = piece(items, "as_crye_leggings", ArmorItem.Type.LEGGINGS, 6, 2);
        var boots = piece(items, "as_lowa_boots", ArmorItem.Type.BOOTS, 4, 4);
        equipment.addAll(List.of(helmet, vest, leggings, boots));

        // --- Blue Tier 3: AS Police Duty Armored-Rig 5-Piece Set ---
        // AS-AR12 built-in 12-cell rig layout (84x78px): top 1x2 x 3; bottom 1x1 + 2x2 (fits IFAK-4S) + 1x1
        List<SlotGroup> ar12Storage = List.of(
            rect(0, 0, 1, 2), rect(33, 0, 1, 2), rect(66, 0, 1, 2),
            rect(0, 42, 1, 1), rect(24, 42, 2, 2), rect(66, 42, 1, 1)
        );
        var pasgtHelmet = items.register("as_pasgt_helmet", () -> new TacticalArmor(
            ArmorItem.Type.HELMET, 6, 2, List.of(), List.of(ArmorRefit.Slot.HEADSET),
            "as_pasgt_helmet", "as_police_t3_armor", "item.fieldkit.as_pasgt_helmet",
            "color.fieldkit.as_pasgt_helmet", "description.fieldkit.as_pasgt_helmet",
            GearQuality.BLUE, 1250, -1, false, null, 1.0f));
        var ar12RigArmor = items.register("as_ar12_rig_armor", () -> new TacticalArmor(
            ArmorItem.Type.CHESTPLATE, 8, 3, ar12Storage, List.of(ArmorRefit.Slot.FRONT, ArmorRefit.Slot.BACK),
            "as_ar12_rig_armor", "as_police_t3_armor", "item.fieldkit.as_ar12_rig_armor",
            "color.fieldkit.as_ar12_rig_armor", "description.fieldkit.as_ar12_rig_armor",
            GearQuality.BLUE, 2650, -3, false, null, 1.0f));
        var bduLeggings = items.register("as_bdu_leggings", () -> new TacticalArmor(
            ArmorItem.Type.LEGGINGS, 4, 1, List.of(), List.of(),
            "as_bdu_leggings", "as_police_t3_armor", "item.fieldkit.as_bdu_leggings",
            "color.fieldkit.as_bdu_leggings", "description.fieldkit.as_bdu_leggings",
            GearQuality.BLUE, 1150, 0, false, null, 1.0f));
        var txBoots = items.register("as_tx_boots", () -> new TacticalArmor(
            ArmorItem.Type.BOOTS, 3, 2, List.of(), List.of(),
            "as_tx_boots", "as_police_t3_armor", "item.fieldkit.as_tx_boots",
            "color.fieldkit.as_tx_boots", "description.fieldkit.as_tx_boots",
            GearQuality.BLUE, 950, 0, false, null, 1.0f));
        equipment.addAll(List.of(pasgtHelmet, ar12RigArmor, bduLeggings, txBoots));

        // --- Purple Tier 4: AS Urban Heavy Riot 6-Piece Set (4 colorways each) ---
        var rsh4Helmets = registerArmorFamily(items, equipment, "as_rsh4_helmet", "as_riot_t4_armor", T4_SKINS,
            ArmorItem.Type.HELMET, 7, 3, GearQuality.PURPLE, 1750, -2, true,
            AcousticProfile.HELMET_MUFFLED, 0.90f); // Enclosed helmet: no HEADSET slot, -10% hearing
        var rbavArmors = registerArmorFamily(items, equipment, "as_rbav_armor", "as_riot_t4_armor", T4_SKINS,
            ArmorItem.Type.CHESTPLATE, 10, 4, GearQuality.PURPLE, 3600, -5, false,
            null, 1.0f, ArmorRefit.Slot.FRONT, ArmorRefit.Slot.BACK);
        var rg4Leggings = registerArmorFamily(items, equipment, "as_rg4_leggings", "as_riot_t4_armor", T4_SKINS,
            ArmorItem.Type.LEGGINGS, 5, 2, GearQuality.PURPLE, 1450, -1, false, null, 1.0f);
        var rbxBoots = registerArmorFamily(items, equipment, "as_rbx_boots", "as_riot_t4_armor", T4_SKINS,
            ArmorItem.Type.BOOTS, 4, 2, GearQuality.PURPLE, 1100, 0, false, null, 1.0f);

        // --- Gold Tier 5: AS Flagship Exoskeleton Assault 6-Piece Set (4 colorways each) ---
        var exo5Helmets = registerArmorFamily(items, equipment, "as_exo5_helmet", "as_exo5_armor", T5_SKINS,
            ArmorItem.Type.HELMET, 9, 4, GearQuality.GOLD, 1950, -2, true,
            AcousticProfile.HELMET_EXO_ACTIVE, 1.10f); // Enclosed exo helmet: no HEADSET slot, +10% built-in sensor array
        var exo5Armors = registerArmorFamily(items, equipment, "as_exo5_armor", "as_exo5_armor", T5_SKINS,
            ArmorItem.Type.CHESTPLATE, 12, 5, GearQuality.GOLD, 4400, -5, false,
            null, 1.0f, ArmorRefit.Slot.FRONT, ArmorRefit.Slot.BACK);
        var exo5Leggings = registerArmorFamily(items, equipment, "as_exo5_leggings", "as_exo5_armor", T5_SKINS,
            ArmorItem.Type.LEGGINGS, 6, 3, GearQuality.GOLD, 1700, -1, false, null, 1.0f);
        var exo5Boots = registerArmorFamily(items, equipment, "as_exo5_boots", "as_exo5_armor", T5_SKINS,
            ArmorItem.Type.BOOTS, 5, 3, GearQuality.GOLD, 1200, 0, false, null, 1.0f);

        // --- Plates, Headsets & Workbench ---
        var bench = blocks.register("deep_combat_workbench", () -> new WorkbenchBlock());
        var plates = new ArrayList<Supplier<PlateBlock>>();
        plate(blocks, items, equipment, plates, "lv3_steel", 80, 2, 0, GearQuality.BLUE, 3600);
        plate(blocks, items, equipment, plates, "lv4_ceramic", 64, 3, 1, GearQuality.PURPLE, 2500);
        plate(blocks, items, equipment, plates, "lv5_titanium", 100, 4, 2, GearQuality.PURPLE, 2150);
        plate(blocks, items, equipment, plates, "lv6_uhmwpe", 88, 5, 3, GearQuality.GOLD, 1600);
        for (String finish : List.of("olive_drab", "wolf_gray", "snow_camo", "desert_camo"))
            equipment.add(items.register("comtac8_" + finish, () -> new HeadsetItem(finish)));
        for (String finish : List.of("night_black", "police_blue", "wolf_gray"))
            equipment.add(items.register("as_sordin_" + finish, () -> HeadsetItem.asSordin(finish)));
        for (String finish : List.of("olive_drab", "tactical_black", "desert_sand"))
            equipment.add(items.register("gssh01_" + finish, () -> HeadsetItem.gssh01(finish)));
        equipment.add(items.register("deep_combat_workbench", () -> new WorkbenchBlock.Item(bench.get())));

        return new ArmorCatalog(
            helmet, vest, leggings, boots,
            pasgtHelmet, ar12RigArmor, bduLeggings, txBoots,
            List.copyOf(rsh4Helmets), List.copyOf(rbavArmors), List.copyOf(rg4Leggings), List.copyOf(rbxBoots),
            List.copyOf(exo5Helmets), List.copyOf(exo5Armors), List.copyOf(exo5Leggings), List.copyOf(exo5Boots),
            bench, List.copyOf(plates), List.copyOf(equipment));
    }

    private static List<Supplier<TacticalArmor>> registerArmorFamily(
            DeferredRegister.Items items, List<Supplier<? extends Item>> equipment,
            String baseId, String baseTexture, List<String> skins,
            ArmorItem.Type type, int armor, int toughness, GearQuality quality,
            int grams, int speedPenalty, boolean translucent,
            @Nullable AcousticProfile builtInAcoustics, float hearingMultiplier, ArmorRefit.Slot... slots) {
        var result = new ArrayList<Supplier<TacticalArmor>>();
        for (String suffix : skins) {
            String id = suffix.isEmpty() ? baseId : baseId + "_" + suffix;
            String tex = suffix.isEmpty() ? baseTexture : baseTexture + "_" + suffix;
            var reg = items.register(id, () -> new TacticalArmor(
                type, armor, toughness, List.of(), List.of(slots),
                baseId, tex, "item.fieldkit." + baseId,
                "color.fieldkit." + id, "description.fieldkit." + baseId,
                quality, grams, speedPenalty, translucent, builtInAcoustics, hearingMultiplier));
            result.add(reg);
            equipment.add(reg);
        }
        return result;
    }

    private static Supplier<TacticalArmor> piece(DeferredRegister.Items items, String id, ArmorItem.Type type, int armor, int toughness, ArmorRefit.Slot... slots) {
        return items.register(id, () -> new TacticalArmor(type, armor, toughness, List.of(), List.of(slots)));
    }

    private static void plate(DeferredRegister.Blocks blocks, DeferredRegister.Items items,
            List<Supplier<? extends Item>> equipment, List<Supplier<PlateBlock>> plates,
            String suffix, int durability, int armor, int toughness, GearQuality quality, int defaultGrams) {
        String id = "sapi_plate_" + suffix;
        var block = blocks.register(id, () -> new PlateBlock());
        plates.add(block);
        equipment.add(items.register(id, () -> new PlateItem(block.get(), durability, armor, toughness, quality, defaultGrams)));
    }
}

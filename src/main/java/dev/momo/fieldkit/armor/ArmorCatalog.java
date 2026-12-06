package dev.momo.fieldkit.armor;

import dev.momo.fieldkit.GearQuality;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredRegister;

public record ArmorCatalog(Supplier<TacticalArmor> helmet, Supplier<TacticalArmor> vest,
                           Supplier<TacticalArmor> leggings, Supplier<TacticalArmor> boots,
                           Supplier<TacticalArmor> policeHelmet, Supplier<TacticalArmor> policeVest,
                           Supplier<TacticalArmor> policeLeggings, Supplier<TacticalArmor> policeBoots,
                           Supplier<WorkbenchBlock> bench, List<Supplier<PlateBlock>> plates, List<Supplier<? extends Item>> items) {
    public static ArmorCatalog register(DeferredRegister.Blocks blocks, DeferredRegister.Items items) {
        var helmet = piece(items, "as_exfil_helmet", ArmorItem.Type.HELMET, 10, 4, ArmorRefit.Slot.HEADSET);
        var vest = piece(items, "as_iotv_armor", ArmorItem.Type.CHESTPLATE, 12, 6, ArmorRefit.Slot.FRONT, ArmorRefit.Slot.BACK);
        var leggings = piece(items, "as_crye_leggings", ArmorItem.Type.LEGGINGS, 6, 2);
        var boots = piece(items, "as_lowa_boots", ArmorItem.Type.BOOTS, 4, 4);
        var policeHelmet = customPiece(items, "as_police_helmet", ArmorItem.Type.HELMET, 8, 3,
            "as_police_armor", GearQuality.PURPLE, 1350, -1, ArmorRefit.Slot.HEADSET);
        var policeVest = customPiece(items, "as_police_vest", ArmorItem.Type.CHESTPLATE, 10, 4,
            "as_police_armor", GearQuality.PURPLE, 3100, -4, ArmorRefit.Slot.FRONT, ArmorRefit.Slot.BACK);
        var policeLeggings = customPiece(items, "as_police_leggings", ArmorItem.Type.LEGGINGS, 5, 2,
            "as_police_armor", GearQuality.PURPLE, 1300, -1);
        var policeBoots = customPiece(items, "as_police_boots", ArmorItem.Type.BOOTS, 4, 3,
            "as_police_armor", GearQuality.PURPLE, 1050, 0);
        var bench = blocks.register("deep_combat_workbench", () -> new WorkbenchBlock());
        var equipment = new java.util.ArrayList<Supplier<? extends Item>>(
            List.of(helmet, vest, leggings, boots, policeHelmet, policeVest, policeLeggings, policeBoots));
        var plates = new java.util.ArrayList<Supplier<PlateBlock>>();
        plate(blocks, items, equipment, plates, "lv3_steel", 80, 2, 0, GearQuality.BLUE, 3600);
        plate(blocks, items, equipment, plates, "lv4_ceramic", 64, 3, 1, GearQuality.PURPLE, 2500);
        plate(blocks, items, equipment, plates, "lv5_titanium", 100, 4, 2, GearQuality.PURPLE, 2150);
        plate(blocks, items, equipment, plates, "lv6_uhmwpe", 88, 5, 3, GearQuality.GOLD, 1600);
        for (String finish : List.of("olive_drab", "wolf_gray", "snow_camo", "desert_camo"))
            equipment.add(items.register("comtac8_" + finish, () -> new HeadsetItem(finish)));
        for (String finish : List.of("olive_drab", "tactical_black", "desert_sand"))
            equipment.add(items.register("gssh01_" + finish, () -> HeadsetItem.gssh01(finish)));
        equipment.add(items.register("deep_combat_workbench", () -> new WorkbenchBlock.Item(bench.get())));
        return new ArmorCatalog(helmet, vest, leggings, boots,
            policeHelmet, policeVest, policeLeggings, policeBoots,
            bench, List.copyOf(plates), List.copyOf(equipment));
    }
    private static Supplier<TacticalArmor> piece(DeferredRegister.Items items, String id, ArmorItem.Type type, int armor, int toughness, ArmorRefit.Slot... slots) {
        return items.register(id, () -> new TacticalArmor(type, armor, toughness, List.of(), List.of(slots)));
    }
    private static Supplier<TacticalArmor> customPiece(DeferredRegister.Items items, String id, ArmorItem.Type type, int armor, int toughness,
            String textureKey, GearQuality quality, int grams, int speedPenalty, ArmorRefit.Slot... slots) {
        return items.register(id, () -> new TacticalArmor(type, armor, toughness, List.of(), List.of(slots), textureKey, quality, grams, speedPenalty));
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

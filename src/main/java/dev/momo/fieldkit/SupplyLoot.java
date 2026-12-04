package dev.momo.fieldkit;

import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.neoforged.neoforge.event.LootTableLoadEvent;

/** Injects K-Runner sport bags, tactical supply packs, and field medical gear into vanilla chest loot tables. */
public final class SupplyLoot {
    private static final Set<String> FRONTIER_CHESTS = Set.of(
        "chests/simple_dungeon",
        "chests/abandoned_mineshaft",
        "chests/desert_pyramid",
        "chests/jungle_temple",
        "chests/igloo_chest",
        "chests/pillager_outpost",
        "chests/shipwreck_supply",
        "chests/shipwreck_treasure",
        "chests/underwater_ruin_small",
        "chests/underwater_ruin_big",
        "chests/buried_treasure"
    );

    private static final Set<String> HIGH_TIER_CHESTS = Set.of(
        "chests/nether_bridge",
        "chests/bastion_treasure",
        "chests/bastion_other",
        "chests/bastion_bridge",
        "chests/bastion_hoglin_stable",
        "chests/stronghold_corridor",
        "chests/stronghold_crossing",
        "chests/stronghold_library",
        "chests/woodland_mansion",
        "chests/ancient_city",
        "chests/end_city_treasure",
        "chests/trial_chambers/reward_common",
        "chests/trial_chambers/reward_rare",
        "chests/trial_chambers/reward_unique"
    );

    public static void onLootTableLoad(LootTableLoadEvent event) {
        ResourceLocation id = event.getName();
        if (!"minecraft".equals(id.getNamespace())) return;
        String path = id.getPath();
        if (path.startsWith("chests/village/") || FRONTIER_CHESTS.contains(path)) {
            LootPool.Builder pool = LootPool.lootPool().name("fieldkit_frontier_supplies").setRolls(ConstantValue.exactly(1))
                .add(EmptyLootItem.emptyItem().setWeight(65))
                .add(LootItem.lootTableItem(FieldKit.FX_SUPPLY.get()).setWeight(12))
                .add(LootItem.lootTableItem(FieldKit.PILLS.get()).setWeight(5));
            addById(pool, "tactical_bandage", 5);
            addById(pool, "sport_sling", 4);
            addById(pool, "sport_sling_flame_red", 4);
            addById(pool, "sport_sling_volt_grape", 4);
            addById(pool, "sport_backpack", 3);
            addById(pool, "sport_backpack_crimson_street", 3);
            addById(pool, "sport_backpack_cyber_mint", 3);
            event.getTable().addPool(pool.build());
        } else if (HIGH_TIER_CHESTS.contains(path)) {
            LootPool.Builder pool = LootPool.lootPool().name("fieldkit_high_tier_supplies").setRolls(ConstantValue.exactly(1))
                .add(EmptyLootItem.emptyItem().setWeight(50))
                .add(LootItem.lootTableItem(FieldKit.AS_SUPPLY.get()).setWeight(16))
                .add(LootItem.lootTableItem(FieldKit.FX_SUPPLY.get()).setWeight(14))
                .add(LootItem.lootTableItem(FieldKit.RIG.get()).setWeight(4))
                .add(LootItem.lootTableItem(FieldKit.BAG.get()).setWeight(4))
                .add(LootItem.lootTableItem(FieldKit.IFAK.get()).setWeight(4));
            addById(pool, "adrenaline_injector", 3);
            addById(pool, "morphine_injector", 3);
            addById(pool, "artificial_blood_injector", 2);
            event.getTable().addPool(pool.build());
        }
    }

    private static void addById(LootPool.Builder pool, String itemPath, int weight) {
        var item = BuiltInRegistries.ITEM.get(FieldKit.id(itemPath));
        if (item != net.minecraft.world.item.Items.AIR) pool.add(LootItem.lootTableItem(item).setWeight(weight));
    }

    private SupplyLoot() {}
}

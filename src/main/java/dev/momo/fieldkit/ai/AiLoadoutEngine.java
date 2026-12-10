package dev.momo.fieldkit.ai;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.armor.ArmorRefit;
import dev.momo.fieldkit.armor.TacticalArmor;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Strict Two-Pool Data-Driven AI Loadout Generator.
 *
 * <p>Generation flow:
 * <ol>
 *   <li><b>Top-Level Pool Roll</b>: Faction squads roll cleanly between their <b>Internal Faction Pool (50%)</b>
 *       and the <b>External Universal Pool (50%)</b>; whichever side is chosen is calculated strictly by that
 *       pool's own rules (AI players always draw 100% from the External Universal Pool).</li>
 *   <li><b>Internal Faction Pool</b>: Uses that faction's dedicated tier/mix ratios (e.g. AS Police:
 *       ~60% mix-and-match where half only mixes backpack or rig/armored-rig, ~25% full T4 Riot,
 *       ~5% full T3 Duty, ~10% rare T5 Exo mostly matched with occasional mix), plus a tiny (~4%)
 *       chance of cross-faction gear (full or mixed).</li>
 *   <li><b>External Universal Pool</b>: Every registered item in the game can appear, sampled along the
 *       current {@link RaidMapProfile} curve (defined per map, e.g. {@code default}, {@code streets},
 *       {@code institute} — better average gear on high-value maps while NEVER gating out cheap gear)
 *       and bent per slot by the unit's {@link AiPlayStyle} (e.g. Rats wear cheap/minimal armor with
 *       oversized loot backpacks; Hunters wear stronger armor/ANC headsets with agile combat packs).</li>
 * </ol>
 */
public final class AiLoadoutEngine {
    private static final String[] T4_SKINS = { "", "_night_crimson", "_desert_sand", "_arctic_cobalt" };
    private static final String[] T5_SKINS = { "", "_obsidian_gold", "_crimson_titan", "_cobalt_aegis" };
    private static final String[] AS_ELITE_SKINS = { "", "_urban_gray", "_night_black", "_police_blue", "_snow_camo", "_desert_camo" };
    private static final String[] SORDIN_IDS = { "as_sordin_night_black", "as_sordin_police_blue", "as_sordin_wolf_gray" };
    private static final String[] GSSH_IDS = { "gssh01_olive_drab", "gssh01_tactical_black", "gssh01_desert_sand" };
    private static final String[] COMTAC_IDS = { "comtac8_olive_drab", "comtac8_wolf_gray", "comtac8_snow_camo", "comtac8_desert_camo" };

    // External Universal Pool grouped by tier [0=White, 1=Green, 2=Blue, 3=Purple, 4=Gold]
    private static final List<List<String>> EXT_RIGS = List.of(
        List.of("simple_satchel", "simple_satchel_forest", "simple_satchel_snow", "simple_satchel_night"),
        List.of("sport_sling", "sport_sling_flame_red", "sport_sling_volt_grape", "basic_rig"),
        List.of("basic_rig", "sport_sling"),
        List.of("as_cr16_riot_rig", "as_cr16_riot_rig_night_crimson", "as_cr16_riot_rig_desert_sand", "as_cr16_riot_rig_arctic_cobalt"),
        List.of("as_cr22_exo_rig", "as_cr22_exo_rig_obsidian_gold", "as_cr22_exo_rig_crimson_titan", "as_cr22_exo_rig_cobalt_aegis",
            "as_medical_rig", "as_medical_rig_urban_gray", "as_medical_rig_night_black", "as_medical_rig_snow_camo")
    );
    private static final List<List<String>> EXT_PACKS = List.of(
        List.of("canvas_sack", "canvas_sack_forest", "canvas_sack_snow", "canvas_sack_night"),
        List.of("sport_backpack", "sport_backpack_crimson_street", "sport_backpack_cyber_mint"),
        List.of("field_pack", "as_bp24_backpack"),
        List.of("as_bp36_riot_pack", "as_bp36_riot_pack_night_crimson", "as_bp36_riot_pack_desert_sand", "as_bp36_riot_pack_arctic_cobalt"),
        List.of("as_bp48_exo_pack", "as_bp48_exo_pack_obsidian_gold", "as_bp48_exo_pack_crimson_titan", "as_bp48_exo_pack_cobalt_aegis",
            "as_elite_backpack", "as_elite_backpack_urban_gray", "as_elite_backpack_night_black", "as_elite_backpack_snow_camo")
    );

    /** Per-playstyle & tier curve shifts: separates armor/protection, headset priority, and backpack size! */
    public record CurveProfile(float armorShift, float headsetShift, float rigShift, float packShift, float bareHeadChance) {}

    private AiLoadoutEngine() {}

    public static void equip(TacticalNpcEntity npc, AiPreset preset, AiPlayStyle style, AiTier memberTier,
                             RaidMapProfile map, RandomSource rng) {
        RaidMapProfile effectiveMap = map != null ? map : RaidMapProfile.active();
        CurveProfile curves = curveProfileFor(style, memberTier);
        float internalProb = internalPoolProbability(preset);

        // Clean top-level 2-pool roll: Internal Faction Pool vs External Universal Pool
        if (internalProb > 0.0f && rng.nextFloat() < internalProb) {
            equipInternalPool(npc, preset, style, effectiveMap, rng);
        } else {
            equipExternalUniversalPool(npc, style, curves, effectiveMap, rng);
        }

        // Enforce hardware mutual-exclusion invariants (zero illegal stacking)
        enforceHardwareInvariants(npc);

        // 100% WYSIWYG armor/rig/pack drop on death (guns at 35% to avoid firearm inflation)
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            npc.setDropChance(slot, slot == EquipmentSlot.MAINHAND ? 0.35f : 1.0f);
        }
    }

    /**
     * Top-level probability of rolling the Internal Faction Pool vs. External Universal Pool:
     *  - Organized squads (AS Police / FX / Sager): clean 50% Internal / 50% External.
     *  - Locals (Militia 85% / Refugee 90%): heavy internal local pool with a small 10-15% external
     *    pool chance (so seeing a Militia/Refugee in rare AS/FX gear is an exciting Easter egg!).
     *  - AS Elite & Bosses: strong signature identity (70% Internal / 30% External).
     *  - Human-like AI Players: 0% Internal / 100% External Universal Pool.
     */
    private static float internalPoolProbability(AiPreset preset) {
        return switch (preset.id()) {
            case "as_police", "fx_squad", "sager_squad" -> 0.50f;
            case "militia" -> 0.85f;
            case "refugee" -> 0.90f;
            case "as_elite", "boss_guard", "boss", "elite_boss" -> 0.70f;
            default -> 0.0f; // AI Players: 100% External Universal Pool
        };
    }

    private static CurveProfile curveProfileFor(AiPlayStyle style, AiTier tier) {
        float tierShift = switch (tier) {
            case T1_REFUGEE -> -2.0f;
            case T2_MILITIA -> -0.8f;
            case T3_REGULAR -> 0.15f;
            case T4_ELITE -> 1.05f;
            case T5_BOSS_GUARD -> 1.25f;
            case T6_BOSS -> 1.65f;
            case T6_ELITE_BOSS -> 2.10f;
        };

        return switch (style) {
            // RAT: cheap/minimal armor, loves low-cost high-pickup GSSh-01, carries BIG loot backpacks!
            case RAT -> new CurveProfile(
                tierShift - 1.15f,   //烂甲 / 裸甲
                tierShift - 0.15f,   // 重视平价听声 (GSSh-01 / AS-Sordin)
                tierShift - 0.85f,   // 廉价胸挂
                tierShift + 1.45f,   // 大背包专用来塞物资！
                0.68f
            );
            // HUNTER (Streamer / aggressive pusher): strong armor, top ANC headset, agile combat rig, medium pack
            case HUNTER -> new CurveProfile(
                tierShift + 0.85f,
                tierShift + 1.05f,
                tierShift + 0.65f,
                tierShift + 0.15f,
                0.15f
            );
            // TACTICAL (Disciplined operator / duo friends): balanced protection, ears, and carry
            case TACTICAL -> new CurveProfile(
                tierShift + 0.20f,
                tierShift + 0.30f,
                tierShift + 0.20f,
                tierShift + 0.25f,
                0.28f
            );
            // PANIC (Scav / rookie): bare/civilian gear, cheap packs
            case PANIC -> new CurveProfile(
                tierShift - 1.45f,
                tierShift - 1.55f,
                tierShift - 1.25f,
                tierShift - 0.85f,
                0.85f
            );
        };
    }

    // =========================================================================
    // 1. INTERNAL FACTION POOLS (STRICTLY SELF-CONTAINED RATIOS)
    // =========================================================================

    private static void equipInternalPool(TacticalNpcEntity npc, AiPreset preset, AiPlayStyle style,
                                          RaidMapProfile map, RandomSource rng) {
        switch (preset.id()) {
            case "as_police" -> equipAsPoliceInternal(npc, style, rng);
            case "as_elite" -> equipAsEliteInternal(npc, rng);
            case "fx_squad" -> equipFxInternal(npc, rng);
            case "sager_squad" -> equipSagerInternal(npc, rng);
            case "boss_guard", "boss", "elite_boss" -> equipBossInternal(npc, preset.tier(), rng);
            case "militia" -> equipMilitiaInternal(npc, rng);
            default -> equipRefugeeInternal(npc, rng);
        }
    }

    /**
     * AS Police Internal Faction Pool (rolled 50% of the time; strictly governed by its own ratios):
     *  -  4% tiny cross-faction intrusion (half full foreign outfit, half mixed 1-2 foreign pieces)
     *  - Remaining 96% pure AS Police ratios:
     *      * 10% Rare Gold T5 Exo5 (78% full/core matched set, 22% occasional mix with T4)
     *      * 25% Full Purple T4 Riot 6-piece set (4 colorways)
     *      *  5% Full Blue T3 Duty 5-piece set + AS-Sordin
     *      * 60% Mix-and-Match (split 50/50: pack/rig-only swap vs. multi-piece T3/T4 cross-tier mix)
     */
    private static void equipAsPoliceInternal(TacticalNpcEntity npc, AiPlayStyle style, RandomSource rng) {
        if (rng.nextFloat() < 0.04f) {
            equipAsPoliceCrossFaction(npc, style, rng);
            return;
        }
        equipAsPolicePureInternal(npc, style, rng);
    }

    private static void equipAsPolicePureInternal(TacticalNpcEntity npc, AiPlayStyle style, RandomSource rng) {
        String t4Skin = pick(T4_SKINS, rng);
        String t5Skin = pick(T5_SKINS, rng);
        float roll = rng.nextFloat();

        if (roll < 0.10f) {
            // 10%: Rare Gold T5 Exo5 — usually matched set (78%), occasionally mixed (22%)
            if (rng.nextFloat() < 0.78f) {
                if (rng.nextFloat() < 0.65f) {
                    equipFullAsT5(npc, t5Skin);
                } else {
                    // Core matched Gold set with an occasional T4 pack swap
                    equipFullAsT5(npc, t5Skin);
                    npc.setWornPack(stackOf("as_bp36_riot_pack" + t4Skin));
                }
            } else {
                // Occasional Gold mix-and-match with T4 Riot
                equipFullAsT4(npc, t4Skin, rng);
                if (rng.nextBoolean()) {
                    ItemStack armor = stackOf("as_exo5_armor" + t5Skin);
                    installPlates(armor, "sapi_plate_lv5_titanium");
                    npc.setItemSlot(EquipmentSlot.CHEST, armor);
                    npc.setWornRig(stackOf("as_cr22_exo_rig" + t5Skin));
                } else {
                    npc.setItemSlot(EquipmentSlot.HEAD, stackOf("as_exo5_helmet" + t5Skin));
                    npc.setWornPack(stackOf("as_bp48_exo_pack" + t5Skin));
                }
            }
            return;
        }

        if (roll < 0.35f) {
            // 25%: Full Purple T4 Urban Riot 6-piece set
            equipFullAsT4(npc, t4Skin, rng);
            return;
        }

        if (roll < 0.40f) {
            // 5%: Full Blue T3 Duty armored-rig 5-piece set + AS-Sordin
            equipFullAsT3(npc, rng);
            return;
        }

        // 60%: Mix-and-Match!
        if (rng.nextBoolean()) {
            // Half (~30%): ONLY mixes backpack or rig/armored-rig!
            int mode = rng.nextInt(3);
            if (mode == 0) {
                equipFullAsT4(npc, t4Skin, rng);
                npc.setWornPack(stackOf("as_bp24_backpack"));
            } else if (mode == 1) {
                npc.setItemSlot(EquipmentSlot.HEAD, stackOf("as_rsh4_helmet" + t4Skin));
                ItemStack ar12 = stackOf("as_ar12_rig_armor");
                installPlates(ar12, "sapi_plate_lv4_ceramic");
                npc.setItemSlot(EquipmentSlot.CHEST, ar12);
                npc.setItemSlot(EquipmentSlot.LEGS, stackOf("as_rg4_leggings" + t4Skin));
                npc.setItemSlot(EquipmentSlot.FEET, stackOf("as_rbx_boots" + t4Skin));
                npc.setWornRig(ItemStack.EMPTY);
                npc.setWornPack(stackOf("as_bp36_riot_pack" + t4Skin));
            } else {
                equipFullAsT3(npc, rng);
                npc.setWornPack(stackOf("as_bp36_riot_pack" + t4Skin));
            }
        } else {
            // Half (~30%): Multi-piece T3/T4 cross-tier mix
            float hRoll = rng.nextFloat();
            if (hRoll < 0.52f) {
                ItemStack h = stackOf("as_pasgt_helmet");
                if (rng.nextFloat() < 0.85f) {
                    ArmorRefit.setPart(h, ArmorRefit.Slot.HEADSET, stackOf(pick(SORDIN_IDS, rng)));
                }
                npc.setItemSlot(EquipmentSlot.HEAD, h);
            } else if (hRoll < 0.88f) {
                npc.setItemSlot(EquipmentSlot.HEAD, stackOf("as_rsh4_helmet" + t4Skin));
            } else {
                npc.setItemSlot(EquipmentSlot.HEAD, stackOf(pick(SORDIN_IDS, rng)));
            }

            boolean useArmoredRig = style == AiPlayStyle.HUNTER ? rng.nextFloat() < 0.35f : rng.nextFloat() < 0.55f;
            if (useArmoredRig) {
                ItemStack ar12 = stackOf("as_ar12_rig_armor");
                installPlates(ar12, rng.nextBoolean() ? "sapi_plate_lv3_steel" : "sapi_plate_lv4_ceramic");
                npc.setItemSlot(EquipmentSlot.CHEST, ar12);
                npc.setWornRig(ItemStack.EMPTY);
            } else {
                ItemStack rbav = stackOf("as_rbav_armor" + t4Skin);
                installPlates(rbav, rng.nextBoolean() ? "sapi_plate_lv4_ceramic" : "sapi_plate_lv5_titanium");
                npc.setItemSlot(EquipmentSlot.CHEST, rbav);
                npc.setWornRig(stackOf("as_cr16_riot_rig" + t4Skin));
            }
            npc.setItemSlot(EquipmentSlot.LEGS, stackOf(rng.nextBoolean() ? "as_bdu_leggings" : "as_rg4_leggings" + t4Skin));
            npc.setItemSlot(EquipmentSlot.FEET, stackOf(rng.nextBoolean() ? "as_tx_boots" : "as_rbx_boots" + t4Skin));
            npc.setWornPack(stackOf(rng.nextBoolean() ? "as_bp24_backpack" : "as_bp36_riot_pack" + t4Skin));
        }
    }

    /** Tiny ~4% cross-faction intrusion: either full foreign outfit OR mixed 1-2 foreign items. */
    private static void equipAsPoliceCrossFaction(TacticalNpcEntity npc, AiPlayStyle style, RandomSource rng) {
        if (rng.nextBoolean()) {
            // Full other-faction set
            if (rng.nextBoolean()) equipFxInternal(npc, rng);
            else equipAsEliteInternal(npc, rng);
        } else {
            // Cross-faction mix: AS Police core + 1-2 foreign items
            equipAsPolicePureInternal(npc, style, rng);
            int swap = rng.nextInt(3);
            if (swap == 0) npc.setWornPack(stackOf("field_pack"));
            else if (swap == 1) npc.setWornPack(stackOf("as_elite_backpack_snow_camo"));
            else if (npc.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof TacticalArmor ta
                && ta.refitSlots().contains(ArmorRefit.Slot.HEADSET)) {
                ArmorRefit.setPart(npc.getItemBySlot(EquipmentSlot.HEAD), ArmorRefit.Slot.HEADSET, stackOf(pick(GSSH_IDS, rng)));
            } else {
                npc.setItemSlot(EquipmentSlot.HEAD, stackOf(pick(GSSH_IDS, rng)));
            }
        }
    }

    private static void equipAsEliteInternal(TacticalNpcEntity npc, RandomSource rng) {
        if (rng.nextFloat() < 0.45f) {
            equipFullAsT5(npc, pick(T5_SKINS, rng));
        } else {
            ItemStack h = new ItemStack(FieldKit.ARMORY.helmet().get());
            ArmorRefit.setPart(h, ArmorRefit.Slot.HEADSET, stackOf(pick(COMTAC_IDS, rng)));
            npc.setItemSlot(EquipmentSlot.HEAD, h);
            ItemStack v = new ItemStack(FieldKit.ARMORY.vest().get());
            installPlates(v, rng.nextBoolean() ? "sapi_plate_lv6_uhmwpe" : "sapi_plate_lv5_titanium");
            npc.setItemSlot(EquipmentSlot.CHEST, v);
            npc.setItemSlot(EquipmentSlot.LEGS, new ItemStack(FieldKit.ARMORY.leggings().get()));
            npc.setItemSlot(EquipmentSlot.FEET, new ItemStack(FieldKit.ARMORY.boots().get()));
            String asSkin = rng.nextFloat() < 0.65f ? "_snow_camo" : pick(AS_ELITE_SKINS, rng);
            npc.setWornRig(stackOf("as_medical_rig" + asSkin));
            npc.setWornPack(stackOf("as_elite_backpack" + asSkin));
        }
    }

    private static void equipFxInternal(TacticalNpcEntity npc, RandomSource rng) {
        if (rng.nextFloat() < 0.55f) {
            ItemStack h = stackOf("as_pasgt_helmet");
            ArmorRefit.setPart(h, ArmorRefit.Slot.HEADSET, stackOf(rng.nextBoolean() ? pick(SORDIN_IDS, rng) : pick(GSSH_IDS, rng)));
            npc.setItemSlot(EquipmentSlot.HEAD, h);
        } else {
            npc.setItemSlot(EquipmentSlot.HEAD, stackOf(pick(SORDIN_IDS, rng)));
        }
        ItemStack ar12 = stackOf("as_ar12_rig_armor");
        installPlates(ar12, "sapi_plate_lv3_steel");
        npc.setItemSlot(EquipmentSlot.CHEST, ar12);
        npc.setItemSlot(EquipmentSlot.LEGS, stackOf("as_bdu_leggings"));
        npc.setItemSlot(EquipmentSlot.FEET, stackOf("as_tx_boots"));
        npc.setWornPack(stackOf("field_pack"));
    }

    private static void equipSagerInternal(TacticalNpcEntity npc, RandomSource rng) {
        if (rng.nextFloat() < 0.50f) {
            ItemStack h = stackOf("as_pasgt_helmet");
            ArmorRefit.setPart(h, ArmorRefit.Slot.HEADSET, stackOf(pick(GSSH_IDS, rng)));
            npc.setItemSlot(EquipmentSlot.HEAD, h);
        } else {
            npc.setItemSlot(EquipmentSlot.HEAD, stackOf(pick(GSSH_IDS, rng)));
        }
        if (rng.nextFloat() < 0.50f) {
            ItemStack v = stackOf("as_rbav_armor_desert_sand");
            installPlates(v, "sapi_plate_lv4_ceramic");
            npc.setItemSlot(EquipmentSlot.CHEST, v);
            npc.setWornRig(stackOf(rng.nextBoolean() ? "as_cr16_riot_rig_desert_sand" : "basic_rig"));
        } else {
            ItemStack ar12 = stackOf("as_ar12_rig_armor");
            installPlates(ar12, "sapi_plate_lv3_steel");
            npc.setItemSlot(EquipmentSlot.CHEST, ar12);
        }
        npc.setItemSlot(EquipmentSlot.LEGS, stackOf("as_rg4_leggings_desert_sand"));
        npc.setItemSlot(EquipmentSlot.FEET, stackOf("as_tx_boots"));
        npc.setWornPack(stackOf(rng.nextBoolean() ? "as_bp36_riot_pack_desert_sand" : "field_pack"));
    }

    private static void equipBossInternal(TacticalNpcEntity npc, AiTier tier, RandomSource rng) {
        if (tier == AiTier.T5_BOSS_GUARD) {
            equipFullAsT4(npc, pick(T4_SKINS, rng), rng);
            return;
        }
        if (rng.nextBoolean()) equipFullAsT5(npc, pick(T5_SKINS, rng));
        else equipAsEliteInternal(npc, rng);
    }

    private static void equipMilitiaInternal(TacticalNpcEntity npc, RandomSource rng) {
        if (rng.nextFloat() < 0.55f) npc.setItemSlot(EquipmentSlot.HEAD, stackOf(pick(GSSH_IDS, rng)));
        npc.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
        if (rng.nextFloat() < 0.60f) npc.setWornRig(stackOf(rng.nextBoolean() ? "simple_satchel" : "basic_rig"));
        if (rng.nextFloat() < 0.65f) npc.setWornPack(stackOf(rng.nextBoolean() ? "canvas_sack" : "sport_backpack"));
    }

    private static void equipRefugeeInternal(TacticalNpcEntity npc, RandomSource rng) {
        if (rng.nextFloat() < 0.35f) npc.setWornRig(stackOf(pick(EXT_RIGS.get(0), rng)));
        if (rng.nextFloat() < 0.50f) npc.setWornPack(stackOf(pick(EXT_PACKS.get(0), rng)));
    }

    // =========================================================================
    // 2. EXTERNAL UNIVERSAL POOL (MAP CURVE + PLAYSTYLE MATCHING)
    // =========================================================================

    private static void equipExternalUniversalPool(TacticalNpcEntity npc, AiPlayStyle style, CurveProfile curves,
                                                   RaidMapProfile map, RandomSource rng) {
        int armorTier = map.sampleTier(rng, curves.armorShift);
        int headsetTier = map.sampleTier(rng, curves.headsetShift);
        int rigTier = map.sampleTier(rng, curves.rigShift);
        int packTier = map.sampleTier(rng, curves.packShift);

        // Coherent high-tier pairing: when external pool rolls Purple/Gold armor, tend toward partial matched pairs
        boolean highTierPaired = armorTier >= RaidMapProfile.TIER_PURPLE && rng.nextFloat() < 0.72f;
        String t4Skin = pick(T4_SKINS, rng);
        String t5Skin = pick(T5_SKINS, rng);

        // --- A. Chest & Legs & Boots ---
        switch (armorTier) {
            case RaidMapProfile.TIER_WHITE -> {
                if (rng.nextFloat() < 0.35f) npc.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
            }
            case RaidMapProfile.TIER_GREEN -> {
                npc.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
                if (rng.nextFloat() < 0.45f) npc.setItemSlot(EquipmentSlot.FEET, stackOf("as_tx_boots"));
            }
            case RaidMapProfile.TIER_BLUE -> {
                ItemStack ar12 = stackOf("as_ar12_rig_armor");
                installPlates(ar12, "sapi_plate_lv3_steel");
                npc.setItemSlot(EquipmentSlot.CHEST, ar12);
                if (rng.nextFloat() < 0.70f) npc.setItemSlot(EquipmentSlot.LEGS, stackOf("as_bdu_leggings"));
                npc.setItemSlot(EquipmentSlot.FEET, stackOf("as_tx_boots"));
            }
            case RaidMapProfile.TIER_PURPLE -> {
                ItemStack rbav = stackOf("as_rbav_armor" + t4Skin);
                installPlates(rbav, rng.nextBoolean() ? "sapi_plate_lv4_ceramic" : "sapi_plate_lv5_titanium");
                npc.setItemSlot(EquipmentSlot.CHEST, rbav);
                npc.setItemSlot(EquipmentSlot.LEGS, stackOf(highTierPaired ? "as_rg4_leggings" + t4Skin : "as_bdu_leggings"));
                npc.setItemSlot(EquipmentSlot.FEET, stackOf(highTierPaired ? "as_rbx_boots" + t4Skin : "as_tx_boots"));
            }
            default -> { // TIER_GOLD
                if (rng.nextBoolean()) {
                    ItemStack exo = stackOf("as_exo5_armor" + t5Skin);
                    installPlates(exo, rng.nextFloat() < 0.65f ? "sapi_plate_lv6_uhmwpe" : "sapi_plate_lv5_titanium");
                    npc.setItemSlot(EquipmentSlot.CHEST, exo);
                    npc.setItemSlot(EquipmentSlot.LEGS, stackOf(highTierPaired ? "as_exo5_leggings" + t5Skin : "as_rg4_leggings" + t4Skin));
                    npc.setItemSlot(EquipmentSlot.FEET, stackOf(highTierPaired ? "as_exo5_boots" + t5Skin : "as_rbx_boots" + t4Skin));
                } else {
                    ItemStack iotv = new ItemStack(FieldKit.ARMORY.vest().get());
                    installPlates(iotv, "sapi_plate_lv6_uhmwpe");
                    npc.setItemSlot(EquipmentSlot.CHEST, iotv);
                    npc.setItemSlot(EquipmentSlot.LEGS, new ItemStack(FieldKit.ARMORY.leggings().get()));
                    npc.setItemSlot(EquipmentSlot.FEET, new ItemStack(FieldKit.ARMORY.boots().get()));
                }
            }
        }

        // --- B. Head (Helmet + Headset or Bare Headset) ---
        ItemStack pickedHeadset = sampleHeadsetForTier(headsetTier, style, rng);
        boolean bareHead = rng.nextFloat() < curves.bareHeadChance || armorTier <= RaidMapProfile.TIER_GREEN;
        if (bareHead && !highTierPaired) {
            if (!pickedHeadset.isEmpty()) npc.setItemSlot(EquipmentSlot.HEAD, pickedHeadset);
        } else {
            int headTier = highTierPaired ? armorTier : Math.min(armorTier, map.sampleTier(rng, curves.armorShift));
            if (headTier >= RaidMapProfile.TIER_GOLD) {
                if (rng.nextBoolean()) {
                    npc.setItemSlot(EquipmentSlot.HEAD, stackOf("as_exo5_helmet" + t5Skin));
                } else {
                    ItemStack exfil = new ItemStack(FieldKit.ARMORY.helmet().get());
                    if (!pickedHeadset.isEmpty()) ArmorRefit.setPart(exfil, ArmorRefit.Slot.HEADSET, pickedHeadset);
                    npc.setItemSlot(EquipmentSlot.HEAD, exfil);
                }
            } else if (headTier == RaidMapProfile.TIER_PURPLE) {
                npc.setItemSlot(EquipmentSlot.HEAD, stackOf("as_rsh4_helmet" + t4Skin));
            } else if (headTier == RaidMapProfile.TIER_BLUE) {
                ItemStack pasgt = stackOf("as_pasgt_helmet");
                if (!pickedHeadset.isEmpty()) ArmorRefit.setPart(pasgt, ArmorRefit.Slot.HEADSET, pickedHeadset);
                npc.setItemSlot(EquipmentSlot.HEAD, pasgt);
            } else if (!pickedHeadset.isEmpty()) {
                npc.setItemSlot(EquipmentSlot.HEAD, pickedHeadset);
            }
        }

        // --- C. Chest Rig (ONLY if chest isn't already an armored rig!) ---
        if (!TacticalArmor.hasStorage(npc.getItemBySlot(EquipmentSlot.CHEST))) {
            boolean equipRig = rigTier >= RaidMapProfile.TIER_GREEN || rng.nextFloat() < 0.65f;
            if (equipRig) {
                if (highTierPaired && armorTier == RaidMapProfile.TIER_PURPLE && rng.nextFloat() < 0.65f) {
                    npc.setWornRig(stackOf("as_cr16_riot_rig" + t4Skin));
                } else if (highTierPaired && armorTier == RaidMapProfile.TIER_GOLD && rng.nextFloat() < 0.65f) {
                    npc.setWornRig(stackOf("as_cr22_exo_rig" + t5Skin));
                } else {
                    npc.setWornRig(stackOf(pick(EXT_RIGS.get(rigTier), rng)));
                }
            }
        }

        // --- D. Backpack (PlayStyle-driven: Rats love big loot packs!) ---
        boolean equipPack = style == AiPlayStyle.RAT || packTier >= RaidMapProfile.TIER_GREEN || rng.nextFloat() < 0.70f;
        if (equipPack) {
            if (style == AiPlayStyle.RAT && packTier < RaidMapProfile.TIER_BLUE && rng.nextFloat() < 0.65f) {
                packTier = RaidMapProfile.TIER_BLUE;
            }
            npc.setWornPack(stackOf(pick(EXT_PACKS.get(packTier), rng)));
        }
    }

    private static ItemStack sampleHeadsetForTier(int tier, AiPlayStyle style, RandomSource rng) {
        if (tier == RaidMapProfile.TIER_WHITE) {
            return (style == AiPlayStyle.RAT && rng.nextFloat() < 0.65f) ? stackOf(pick(GSSH_IDS, rng)) : ItemStack.EMPTY;
        }
        if (tier == RaidMapProfile.TIER_GREEN) return stackOf(pick(GSSH_IDS, rng));
        if (tier == RaidMapProfile.TIER_BLUE) return stackOf(pick(SORDIN_IDS, rng));
        if (tier == RaidMapProfile.TIER_PURPLE) return stackOf(rng.nextFloat() < 0.65f ? pick(SORDIN_IDS, rng) : pick(COMTAC_IDS, rng));
        return stackOf(pick(COMTAC_IDS, rng));
    }

    // =========================================================================
    // 3. SHARED HELPERS & HARDWARE INVARIANT GUARD
    // =========================================================================

    private static void equipFullAsT3(TacticalNpcEntity npc, RandomSource rng) {
        ItemStack h = stackOf("as_pasgt_helmet");
        ArmorRefit.setPart(h, ArmorRefit.Slot.HEADSET, stackOf(pick(SORDIN_IDS, rng)));
        npc.setItemSlot(EquipmentSlot.HEAD, h);
        ItemStack ar12 = stackOf("as_ar12_rig_armor");
        installPlates(ar12, "sapi_plate_lv3_steel");
        npc.setItemSlot(EquipmentSlot.CHEST, ar12);
        npc.setItemSlot(EquipmentSlot.LEGS, stackOf("as_bdu_leggings"));
        npc.setItemSlot(EquipmentSlot.FEET, stackOf("as_tx_boots"));
        npc.setWornRig(ItemStack.EMPTY);
        npc.setWornPack(stackOf("as_bp24_backpack"));
    }

    private static void equipFullAsT4(TacticalNpcEntity npc, String skin, RandomSource rng) {
        npc.setItemSlot(EquipmentSlot.HEAD, stackOf("as_rsh4_helmet" + skin));
        ItemStack v = stackOf("as_rbav_armor" + skin);
        installPlates(v, rng.nextBoolean() ? "sapi_plate_lv4_ceramic" : "sapi_plate_lv5_titanium");
        npc.setItemSlot(EquipmentSlot.CHEST, v);
        npc.setItemSlot(EquipmentSlot.LEGS, stackOf("as_rg4_leggings" + skin));
        npc.setItemSlot(EquipmentSlot.FEET, stackOf("as_rbx_boots" + skin));
        npc.setWornRig(stackOf("as_cr16_riot_rig" + skin));
        npc.setWornPack(stackOf("as_bp36_riot_pack" + skin));
    }

    private static void equipFullAsT5(TacticalNpcEntity npc, String skin) {
        npc.setItemSlot(EquipmentSlot.HEAD, stackOf("as_exo5_helmet" + skin));
        ItemStack v = stackOf("as_exo5_armor" + skin);
        installPlates(v, "sapi_plate_lv6_uhmwpe");
        npc.setItemSlot(EquipmentSlot.CHEST, v);
        npc.setItemSlot(EquipmentSlot.LEGS, stackOf("as_exo5_leggings" + skin));
        npc.setItemSlot(EquipmentSlot.FEET, stackOf("as_exo5_boots" + skin));
        npc.setWornRig(stackOf("as_cr22_exo_rig" + skin));
        npc.setWornPack(stackOf("as_bp48_exo_pack" + skin));
    }

    private static void enforceHardwareInvariants(TacticalNpcEntity npc) {
        if (TacticalArmor.hasStorage(npc.getItemBySlot(EquipmentSlot.CHEST))) {
            npc.setWornRig(ItemStack.EMPTY);
        }
        ItemStack head = npc.getItemBySlot(EquipmentSlot.HEAD);
        if (head.getItem() instanceof TacticalArmor helmet && !helmet.refitSlots().contains(ArmorRefit.Slot.HEADSET)) {
            ArmorRefit.setPart(head, ArmorRefit.Slot.HEADSET, ItemStack.EMPTY);
        }
    }

    private static void installPlates(ItemStack vest, String plateId) {
        Item plate = BuiltInRegistries.ITEM.get(FieldKit.id(plateId));
        if (plate != Items.AIR && vest.getItem() instanceof TacticalArmor ta && ta.refitSlots().contains(ArmorRefit.Slot.FRONT)) {
            ArmorRefit.setPart(vest, ArmorRefit.Slot.FRONT, new ItemStack(plate));
            ArmorRefit.setPart(vest, ArmorRefit.Slot.BACK, new ItemStack(plate));
        }
    }

    private static String pick(String[] arr, RandomSource rng) { return arr[rng.nextInt(arr.length)]; }
    private static String pick(List<String> list, RandomSource rng) { return list.get(rng.nextInt(list.size())); }
    private static ItemStack stackOf(String path) {
        Item item = BuiltInRegistries.ITEM.get(FieldKit.id(path));
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }
}

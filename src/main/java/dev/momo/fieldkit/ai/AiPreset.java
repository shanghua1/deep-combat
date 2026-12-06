package dev.momo.fieldkit.ai;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.index.CommonGunIndex;
import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.armor.ArmorRefit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Ready-to-spawn tactical AI presets covering:
 *  - Zone factions (Refugees, Militia, FX Squad, Sager Armed, AS Elite, Boss Guard, Boss, Elite Boss)
 *  - Human-like AI Players (Solo Streamer, Solo Rat, Duo Friends, Matchmade Random Duo/Trio/Quad)
 * Note: ZERO hardcoded world spawn counts here; maps will configure spawn densities independently!
 */
public record AiPreset(
    String id,
    String zhTitle,
    AiFaction faction,
    AiTier tier,
    List<AiPlayStyle> stylePool,     // random-queue squads sample mixed styles so teammates behave differently!
    TeamCohesion cohesion,
    int defaultCount,
    int weaponTier,                  // 1=pistol/smg, 2=rifle, 3=heavy rifle/marksman
    int armorTier                    // 0=none, 1=light/bare headset, 2=gssh+lv3, 3=exfil+lv4/5, 4=exfil+comtac8+lv6
) {
    private static final Map<String, AiPreset> REGISTRY = new LinkedHashMap<>();

    static {
        // --- Zone Factions ---
        reg(new AiPreset("refugee",      "难民",         AiFaction.REFUGEE,     AiTier.T1_REFUGEE,    List.of(AiPlayStyle.PANIC, AiPlayStyle.RAT), TeamCohesion.SOLO, 1, 1, 0));
        reg(new AiPreset("militia",      "自卫队",       AiFaction.MILITIA,     AiTier.T2_MILITIA,    List.of(AiPlayStyle.TACTICAL), TeamCohesion.RANDOM_LOOSE, 2, 1, 1));
        reg(new AiPreset("fx_squad",     "FX 特勤小队",  AiFaction.FX_SQUAD,    AiTier.T3_REGULAR,    List.of(AiPlayStyle.TACTICAL), TeamCohesion.MILITARY_SQUAD, 3, 2, 2));
        reg(new AiPreset("sager_squad",  "赛格武装小队", AiFaction.SAGER_ARMED, AiTier.T3_REGULAR,    List.of(AiPlayStyle.TACTICAL, AiPlayStyle.HUNTER), TeamCohesion.MILITARY_SQUAD, 3, 2, 2));
        reg(new AiPreset("as_elite",     "AS 精英小队",  AiFaction.AS_DEFENSE,  AiTier.T4_ELITE,      List.of(AiPlayStyle.TACTICAL, AiPlayStyle.HUNTER), TeamCohesion.MILITARY_SQUAD, 3, 3, 4));
        reg(new AiPreset("boss_guard",   "Boss 护卫",    AiFaction.BOSS,        AiTier.T5_BOSS_GUARD, List.of(AiPlayStyle.TACTICAL), TeamCohesion.MILITARY_SQUAD, 2, 3, 3));
        reg(new AiPreset("boss",         "战区首领",     AiFaction.BOSS,        AiTier.T6_BOSS,       List.of(AiPlayStyle.HUNTER), TeamCohesion.MILITARY_SQUAD, 1, 3, 4));
        reg(new AiPreset("elite_boss",   "精英首领",     AiFaction.BOSS,        AiTier.T6_ELITE_BOSS, List.of(AiPlayStyle.HUNTER), TeamCohesion.MILITARY_SQUAD, 1, 3, 4));

        // --- Human-Like AI Players (Solo / Friends / Matchmade Randoms) ---
        reg(new AiPreset("player_streamer",    "独狼主播",   AiFaction.AI_PLAYER, AiTier.T4_ELITE,   List.of(AiPlayStyle.HUNTER), TeamCohesion.SOLO, 1, 3, 4));
        reg(new AiPreset("player_rat",         "独狼老鼠",   AiFaction.AI_PLAYER, AiTier.T2_MILITIA, List.of(AiPlayStyle.RAT), TeamCohesion.SOLO, 1, 1, 1));
        reg(new AiPreset("player_duo_friends", "双排好友",   AiFaction.AI_PLAYER, AiTier.T3_REGULAR, List.of(AiPlayStyle.TACTICAL, AiPlayStyle.HUNTER), TeamCohesion.FRIENDS_TIGHT, 2, 2, 3));
        reg(new AiPreset("player_random_duo",  "双排路人",   AiFaction.AI_PLAYER, AiTier.T2_MILITIA, List.of(AiPlayStyle.HUNTER, AiPlayStyle.TACTICAL, AiPlayStyle.RAT), TeamCohesion.RANDOM_LOOSE, 2, 2, 2));
        reg(new AiPreset("player_random_trio", "三排路人",   AiFaction.AI_PLAYER, AiTier.T3_REGULAR, List.of(AiPlayStyle.HUNTER, AiPlayStyle.TACTICAL, AiPlayStyle.RAT), TeamCohesion.RANDOM_LOOSE, 3, 2, 2));
        reg(new AiPreset("player_random_quad", "四排野队",   AiFaction.AI_PLAYER, AiTier.T2_MILITIA, List.of(AiPlayStyle.HUNTER, AiPlayStyle.TACTICAL, AiPlayStyle.RAT, AiPlayStyle.PANIC), TeamCohesion.RANDOM_LOOSE, 4, 2, 2));
    }

    private static void reg(AiPreset p) { REGISTRY.put(p.id, p); }

    public static AiPreset byId(String id) { return REGISTRY.get(id); }
    public static List<String> allIds() { return List.copyOf(REGISTRY.keySet()); }

    /** Spawns a squad or solo entity using this preset (with automatic unique teamId for AI players & bosses). */
    public List<TacticalNpcEntity> spawn(ServerLevel level, Vec3 origin, int countOverride) {
        int count = countOverride > 0 ? countOverride : defaultCount;
        RandomSource rng = level.random;
        String teamId = (cohesion == TeamCohesion.SOLO && count == 1)
            ? id + "_" + rng.nextInt(999999)
            : id + "_team_" + (level.getGameTime() & 0xFFFF) + "_" + rng.nextInt(9999);

        List<TacticalNpcEntity> spawned = new ArrayList<>();
        TacticalNpcEntity leader = null;
        for (int i = 0; i < count; i++) {
            TacticalNpcEntity npc = FieldKit.TACTICAL_NPC.get().create(level);
            if (npc == null) continue;
            double ang = (Math.PI * 2.0 * i) / Math.max(1, count);
            double rad = count == 1 ? 0.0 : 1.6;
            npc.moveTo(origin.x + Math.cos(ang) * rad, origin.y, origin.z + Math.sin(ang) * rad, rng.nextFloat() * 360.0f, 0.0f);

            AiPlayStyle style = stylePool.get(rng.nextInt(stylePool.size()));
            // Random-queue squads also vary individual skill slightly (one carries, one is weaker!)
            AiTier memberTier = tier;
            if (cohesion == TeamCohesion.RANDOM_LOOSE && count > 1 && i == 0 && rng.nextFloat() < 0.45f) {
                memberTier = AiTier.T3_REGULAR;
            }
            npc.configure(this.id, this.zhTitle, faction, memberTier, style, cohesion, teamId);
            if (i == 0) {
                leader = npc;
            } else if (leader != null) {
                npc.setSquadLeader(leader.getUUID());
            }
            equipPlaceholderLoadout(npc, rng);
            level.addFreshEntity(npc);
            spawned.add(npc);
        }
        return spawned;
    }

    /** Equips real fieldkit armor, headsets, plates & a live installed TaCZ gun (placeholder until custom guns arrive). */
    public void equipPlaceholderLoadout(TacticalNpcEntity npc, RandomSource rng) {
        // 1. Real TaCZ firearm selected from installed gunpacks matching weaponTier
        ItemStack gun = pickTaczGun(weaponTier, rng);
        if (!gun.isEmpty()) {
            npc.setItemSlot(EquipmentSlot.MAINHAND, gun);
            if (gun.getItem() instanceof IGun ig) {
                npc.setEquippedGunId(ig.getGunId(gun));
            }
        }

        // 2. Real fieldkit armor / plates / headsets matching faction & armorTier (0..4)
        Item gssh = BuiltInRegistries.ITEM.get(FieldKit.id(rng.nextBoolean() ? "gssh01_olive_drab" : "gssh01_tactical_black"));
        Item comtac = BuiltInRegistries.ITEM.get(FieldKit.id(rng.nextBoolean() ? "comtac8_olive_drab" : "comtac8_wolf_gray"));
        boolean useAsPolice = (faction == AiFaction.AS_DEFENSE);
        Item helmet = (useAsPolice ? FieldKit.ARMORY.policeHelmet() : FieldKit.ARMORY.helmet()).get();
        Item vest = (useAsPolice ? FieldKit.ARMORY.policeVest() : FieldKit.ARMORY.vest()).get();
        Item legs = (useAsPolice ? FieldKit.ARMORY.policeLeggings() : FieldKit.ARMORY.leggings()).get();
        Item boots = (useAsPolice ? FieldKit.ARMORY.policeBoots() : FieldKit.ARMORY.boots()).get();

        switch (armorTier) {
            case 0 -> {
                // Refugee: civilian / unarmored
            }
            case 1 -> {
                // Militia / Rat: bare GSSh-01 headset (50%) + light vanilla leather vest placeholder
                if (rng.nextFloat() < 0.55f && gssh != Items.AIR) {
                    npc.setItemSlot(EquipmentSlot.HEAD, new ItemStack(gssh));
                }
                npc.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
            }
            case 2 -> {
                // Organized squad (FX / Sager) / Randoms: bare GSSh-01 + Lv.3/4 plated vest
                if (gssh != Items.AIR) npc.setItemSlot(EquipmentSlot.HEAD, new ItemStack(gssh));
                ItemStack v = new ItemStack(vest);
                Item p3 = BuiltInRegistries.ITEM.get(FieldKit.id(rng.nextBoolean() ? "sapi_plate_lv3_steel" : "sapi_plate_lv4_ceramic"));
                if (p3 != Items.AIR) {
                    ArmorRefit.setPart(v, ArmorRefit.Slot.FRONT, new ItemStack(p3));
                    ArmorRefit.setPart(v, ArmorRefit.Slot.BACK, new ItemStack(p3));
                }
                npc.setItemSlot(EquipmentSlot.CHEST, v);
                npc.setItemSlot(EquipmentSlot.FEET, new ItemStack(boots));
            }
            case 3 -> {
                // Duo Friends / Boss Guard: AS-EXFIL helmet mounted with GSSh-01 + Lv.5 plated IOTV
                ItemStack h = new ItemStack(helmet);
                if (gssh != Items.AIR) ArmorRefit.setPart(h, ArmorRefit.Slot.HEADSET, new ItemStack(gssh));
                npc.setItemSlot(EquipmentSlot.HEAD, h);
                ItemStack v = new ItemStack(vest);
                Item p5 = BuiltInRegistries.ITEM.get(FieldKit.id("sapi_plate_lv5_titanium"));
                if (p5 != Items.AIR) {
                    ArmorRefit.setPart(v, ArmorRefit.Slot.FRONT, new ItemStack(p5));
                    ArmorRefit.setPart(v, ArmorRefit.Slot.BACK, new ItemStack(p5));
                }
                npc.setItemSlot(EquipmentSlot.CHEST, v);
                npc.setItemSlot(EquipmentSlot.LEGS, new ItemStack(legs));
                npc.setItemSlot(EquipmentSlot.FEET, new ItemStack(boots));
            }
            default -> {
                // AS Elite / Streamer / Boss: AS-EXFIL + ComTac VIII + Lv.6 XSAPI IOTV full kit!
                ItemStack h = new ItemStack(helmet);
                if (comtac != Items.AIR) ArmorRefit.setPart(h, ArmorRefit.Slot.HEADSET, new ItemStack(comtac));
                npc.setItemSlot(EquipmentSlot.HEAD, h);
                ItemStack v = new ItemStack(vest);
                Item p6 = BuiltInRegistries.ITEM.get(FieldKit.id("sapi_plate_lv6_uhmwpe"));
                if (p6 != Items.AIR) {
                    ArmorRefit.setPart(v, ArmorRefit.Slot.FRONT, new ItemStack(p6));
                    ArmorRefit.setPart(v, ArmorRefit.Slot.BACK, new ItemStack(p6));
                }
                npc.setItemSlot(EquipmentSlot.CHEST, v);
                npc.setItemSlot(EquipmentSlot.LEGS, new ItemStack(legs));
                npc.setItemSlot(EquipmentSlot.FEET, new ItemStack(boots));
            }
        }

        // Prevent vanilla random drop obliteration; AI drops realistic worn gear cleanly when defeated
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            npc.setDropChance(slot, slot == EquipmentSlot.MAINHAND ? 0.35f : 0.25f);
        }
    }

    /** Picks a genuine TaCZ firearm from installed gunpacks (skipping fieldkit medical/ration IGun items!). */
    private static ItemStack pickTaczGun(int weaponTier, RandomSource rng) {
        List<ResourceLocation> preferred = new ArrayList<>();
        List<ResourceLocation> fallback = new ArrayList<>();
        for (var entry : TimelessAPI.getAllCommonGunIndex()) {
            ResourceLocation gid = entry.getKey();
            if (FieldKit.ID.equals(gid.getNamespace())) continue; // skip our own medical/ration items!
            CommonGunIndex idx = entry.getValue();
            if (idx == null || idx.getGunData() == null || idx.getBulletData() == null) continue;
            String type = idx.getType() == null ? "" : idx.getType().toLowerCase();
            fallback.add(gid);
            boolean match = switch (weaponTier) {
                case 1 -> type.equals("pistol") || type.equals("smg") || type.equals("shotgun");
                case 2 -> type.equals("rifle") || type.equals("smg");
                default -> type.equals("rifle") || type.equals("mg") || type.equals("sniper");
            };
            if (match) preferred.add(gid);
        }
        List<ResourceLocation> pool = !preferred.isEmpty() ? preferred : fallback;
        if (pool.isEmpty()) return ItemStack.EMPTY;

        ResourceLocation chosen = pool.get(rng.nextInt(pool.size()));
        Item modernGun = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tacz", "modern_kinetic_gun"));
        if (modernGun == Items.AIR) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(modernGun);
        if (stack.getItem() instanceof IGun ig) {
            ig.setGunId(stack, chosen);
            var idx = TimelessAPI.getCommonGunIndex(chosen);
            if (idx.isPresent()) {
                ig.setCurrentAmmoCount(stack, idx.get().getGunData().getAmmoAmount());
            }
        }
        return stack;
    }
}

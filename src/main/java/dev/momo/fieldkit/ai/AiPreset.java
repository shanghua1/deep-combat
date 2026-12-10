package dev.momo.fieldkit.ai;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.index.CommonGunIndex;
import dev.momo.fieldkit.FieldKit;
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
 *  - Zone factions (Refugees, Militia, FX Squad, Sager Armed, AS Police Tactical Squad, AS Elite, Boss Guard, Boss, Elite Boss)
 *  - Human-like AI Players (Solo Streamer, Solo Rat, Duo Friends, Matchmade Random Duo/Trio/Quad)
 * Note: ZERO hardcoded world spawn counts here; maps configure spawn densities and {@link RaidMapProfile} independently!
 */
public record AiPreset(
    String id,
    String zhTitle,
    AiFaction faction,
    AiTier tier,
    List<AiPlayStyle> stylePool,     // random-queue squads sample mixed styles so teammates behave & dress differently!
    TeamCohesion cohesion,
    int defaultCount,
    int weaponTier,                  // 1=pistol/smg, 2=rifle, 3=heavy rifle/marksman
    int armorTier                    // baseline threat hint (0..4)
) {
    private static final Map<String, AiPreset> REGISTRY = new LinkedHashMap<>();

    static {
        // --- Zone Factions ---
        reg(new AiPreset("refugee",      "难民",           AiFaction.REFUGEE,     AiTier.T1_REFUGEE,    List.of(AiPlayStyle.PANIC, AiPlayStyle.RAT), TeamCohesion.SOLO, 1, 1, 0));
        reg(new AiPreset("militia",      "自卫队",         AiFaction.MILITIA,     AiTier.T2_MILITIA,    List.of(AiPlayStyle.TACTICAL), TeamCohesion.RANDOM_LOOSE, 2, 1, 1));
        reg(new AiPreset("fx_squad",     "FX 特勤小队",    AiFaction.FX_SQUAD,    AiTier.T3_REGULAR,    List.of(AiPlayStyle.TACTICAL), TeamCohesion.MILITARY_SQUAD, 3, 2, 2));
        reg(new AiPreset("sager_squad",  "赛格武装小队",   AiFaction.SAGER_ARMED, AiTier.T3_REGULAR,    List.of(AiPlayStyle.TACTICAL, AiPlayStyle.HUNTER), TeamCohesion.MILITARY_SQUAD, 3, 2, 2));
        reg(new AiPreset("as_police",    "AS 警务特勤小队", AiFaction.AS_DEFENSE,  AiTier.T3_REGULAR,    List.of(AiPlayStyle.TACTICAL, AiPlayStyle.HUNTER), TeamCohesion.MILITARY_SQUAD, 3, 2, 3));
        reg(new AiPreset("as_elite",     "AS 精英小队",    AiFaction.AS_DEFENSE,  AiTier.T4_ELITE,      List.of(AiPlayStyle.TACTICAL, AiPlayStyle.HUNTER), TeamCohesion.MILITARY_SQUAD, 3, 3, 4));
        reg(new AiPreset("boss_guard",   "Boss 护卫",      AiFaction.BOSS,        AiTier.T5_BOSS_GUARD, List.of(AiPlayStyle.TACTICAL), TeamCohesion.MILITARY_SQUAD, 2, 3, 3));
        reg(new AiPreset("boss",         "战区首领",       AiFaction.BOSS,        AiTier.T6_BOSS,       List.of(AiPlayStyle.HUNTER), TeamCohesion.MILITARY_SQUAD, 1, 3, 4));
        reg(new AiPreset("elite_boss",   "精英首领",       AiFaction.BOSS,        AiTier.T6_ELITE_BOSS, List.of(AiPlayStyle.HUNTER), TeamCohesion.MILITARY_SQUAD, 1, 3, 4));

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

    /** Spawns a squad or solo entity using the current active {@link RaidMapProfile}. */
    public List<TacticalNpcEntity> spawn(ServerLevel level, Vec3 origin, int countOverride) {
        return spawn(level, origin, countOverride, RaidMapProfile.active());
    }

    /** Spawns a squad or solo entity under a specific {@link RaidMapProfile}. */
    public List<TacticalNpcEntity> spawn(ServerLevel level, Vec3 origin, int countOverride, RaidMapProfile map) {
        RaidMapProfile effectiveMap = map != null ? map : RaidMapProfile.active();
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
            if (faction == AiFaction.AI_PLAYER) {
                npc.setOperatorIdentity(
                    dev.momo.fieldkit.dogtag.DogTagEvents.randomAiPlayerCallsign(rng),
                    dev.momo.fieldkit.dogtag.DogTagEvents.randomPlayableFaction(rng),
                    dev.momo.fieldkit.dogtag.DogTagEvents.randomAiPlayerLevel(memberTier, rng)
                );
            }
            if (i == 0) {
                leader = npc;
            } else if (leader != null) {
                npc.setSquadLeader(leader.getUUID());
            }

            // 1. Live TaCZ firearm matching weaponTier & individual playstyle (Rats prefer cheap SMGs/pistols)
            int gunTier = (style == AiPlayStyle.RAT && weaponTier > 1 && rng.nextFloat() < 0.65f) ? 1 : weaponTier;
            ItemStack gun = pickTaczGun(gunTier, rng);
            if (!gun.isEmpty()) {
                npc.setItemSlot(EquipmentSlot.MAINHAND, gun);
                if (gun.getItem() instanceof IGun ig) {
                    npc.setEquippedGunId(ig.getGunId(gun));
                }
            }

            // 2. Dual-pool gear generation (50/50 Internal Faction Pool vs. External Map-Curve Universal Pool)
            AiLoadoutEngine.equip(npc, this, style, memberTier, effectiveMap, rng);

            level.addFreshEntity(npc);
            spawned.add(npc);
        }
        return spawned;
    }

    private static volatile List<List<ResourceLocation>> cachedGunBuckets = null;
    private static volatile List<ResourceLocation> cachedAllGuns = null;

    /** Clears cached gun buckets on server/datapack reload if needed. */
    public static void clearGunCache() {
        cachedGunBuckets = null;
        cachedAllGuns = null;
    }

    /** Picks a genuine TaCZ firearm in O(1) time using lazy tier buckets (skipping fieldkit medical/ration IGun items!). */
    private static ItemStack pickTaczGun(int weaponTier, RandomSource rng) {
        if (cachedGunBuckets == null) {
            List<ResourceLocation> t1 = new ArrayList<>();
            List<ResourceLocation> t2 = new ArrayList<>();
            List<ResourceLocation> t3 = new ArrayList<>();
            List<ResourceLocation> all = new ArrayList<>();
            for (var entry : TimelessAPI.getAllCommonGunIndex()) {
                ResourceLocation gid = entry.getKey();
                if (FieldKit.ID.equals(gid.getNamespace())) continue; // skip our own medical/ration items!
                CommonGunIndex idx = entry.getValue();
                if (idx == null || idx.getGunData() == null || idx.getBulletData() == null) continue;
                String type = idx.getType() == null ? "" : idx.getType().toLowerCase();
                all.add(gid);
                if (type.equals("pistol") || type.equals("smg") || type.equals("shotgun")) t1.add(gid);
                if (type.equals("rifle") || type.equals("smg")) t2.add(gid);
                if (type.equals("rifle") || type.equals("mg") || type.equals("sniper")) t3.add(gid);
            }
            if (!all.isEmpty()) {
                cachedGunBuckets = List.of(List.copyOf(t1), List.copyOf(t2), List.copyOf(t3));
                cachedAllGuns = List.copyOf(all);
            }
        }
        if (cachedAllGuns == null || cachedAllGuns.isEmpty()) return ItemStack.EMPTY;
        int idxBucket = Math.clamp(weaponTier - 1, 0, 2);
        List<ResourceLocation> preferred = cachedGunBuckets.get(idxBucket);
        List<ResourceLocation> pool = !preferred.isEmpty() ? preferred : cachedAllGuns;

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

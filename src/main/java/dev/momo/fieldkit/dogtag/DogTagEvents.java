package dev.momo.fieldkit.dogtag;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.ai.AiFaction;
import dev.momo.fieldkit.ai.AiTier;
import dev.momo.fieldkit.ai.TacticalNpcEntity;
import java.time.Instant;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Manages personal Dog Tags for real players and human-like AI players ({@link AiFaction#AI_PLAYER}).
 * Non-player faction AI (AS, FX, Sager, Militia, Refugee, Boss) NEVER carry or drop dog tags.
 */
public final class DogTagEvents {
    private static final List<String> PLAYABLE_FACTIONS = List.of(
        AiFaction.AS_DEFENSE.id, AiFaction.FX_SQUAD.id, AiFaction.SAGER_ARMED.id,
        AiFaction.MILITIA.id, AiFaction.REFUGEE.id
    );

    private static final String[] AI_PLAYER_CALLSIGNS = {
        "Ghost_07", "Killa_CN", "RatKing_99", "NightWolf", "LootGoblin", "Viper_47",
        "Fox_Zero", "Shadow_98", "SoloCarry", "M4_Runner", "Sniper_AK", "ZeroPing",
        "DarkScav", "BunkerRat", "FrostByte", "Echo_Six", "IronSight", "AshWalker",
        "RedDot_X", "TacticalTea", "HeadEyes", "StashMax"
    };

    private static final SuggestionProvider<CommandSourceStack> FACTION_SUGGESTIONS =
        (ctx, builder) -> SharedSuggestionProvider.suggest(PLAYABLE_FACTIONS, builder);

    private DogTagEvents() {}

    /** Picks a realistic callsign for an AI player operator. */
    public static String randomAiPlayerCallsign(RandomSource rng) {
        return AI_PLAYER_CALLSIGNS[rng.nextInt(AI_PLAYER_CALLSIGNS.length)];
    }

    /** Picks a realistic faction affiliation worn by an AI player operator. */
    public static String randomPlayableFaction(RandomSource rng) {
        return PLAYABLE_FACTIONS.get(rng.nextInt(3)); // AS / FX / Sager
    }

    /** Computes a realistic operator level for an AI player matching their combat tier. */
    public static int randomAiPlayerLevel(AiTier tier, RandomSource rng) {
        return switch (tier) {
            case T1_REFUGEE -> 1 + rng.nextInt(8);
            case T2_MILITIA -> 6 + rng.nextInt(15);
            case T3_REGULAR -> 18 + rng.nextInt(18);
            case T4_ELITE -> 32 + rng.nextInt(24);
            default -> 40 + rng.nextInt(20);
        };
    }

    /** Ensures a real player always carries their personal alive Dog Tag in the right-side Dog Tag slot. */
    public static void ensurePersonalTag(ServerPlayer player) {
        var holder = player.getData(FieldKit.DOGTAG);
        String factionId = player.getData(FieldKit.PLAYER_FACTION);
        if (factionId == null || factionId.isEmpty()) factionId = AiFaction.AS_DEFENSE.id;
        int lv = Math.max(1, player.experienceLevel + 1);
        ItemStack current = holder.getStackInSlot(0);
        if (current.isEmpty() || !(current.getItem() instanceof DogTagItem)) {
            holder.setStackInSlot(0, DogTagItem.create(DogTagData.alive(player.getGameProfile().getName(), factionId, lv)));
        } else {
            DogTagData cur = DogTagItem.data(current);
            if (!cur.fallen() && (!cur.factionId().equals(factionId) || cur.level() != lv)) {
                holder.setStackInSlot(0, DogTagItem.create(DogTagData.alive(player.getGameProfile().getName(), factionId, lv)));
            }
        }
    }

    /** Drops an engraved Fallen Trophy Dog Tag when a real player or AI_PLAYER is defeated. */
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        DamageSource source = event.getSource();

        if (victim instanceof ServerPlayer player) {
            String factionId = player.getData(FieldKit.PLAYER_FACTION);
            if (factionId == null || factionId.isEmpty()) factionId = AiFaction.AS_DEFENSE.id;
            int lv = Math.max(1, player.experienceLevel + 1);
            ItemStack trophy = buildFallenTag(player.getGameProfile().getName(), factionId, lv, victim, source);
            spawnTagDrop(victim, trophy);
            return;
        }

        if (victim instanceof TacticalNpcEntity npc && npc.faction() == AiFaction.AI_PLAYER) {
            String owner = npc.callsign().isEmpty() ? npc.getName().getString() : npc.callsign();
            String factionId = npc.dogTagFaction().isEmpty() ? AiFaction.AI_PLAYER.id : npc.dogTagFaction();
            ItemStack trophy = buildFallenTag(owner, factionId, npc.operatorLevel(), victim, source);
            spawnTagDrop(victim, trophy);
        }
    }

    private static ItemStack buildFallenTag(String victimName, String factionId, int level,
                                            LivingEntity victim, DamageSource source) {
        Entity attacker = source.getEntity();
        String killerName;
        String weaponName = "";
        float dist = 0.0f;

        if (attacker instanceof LivingEntity killer) {
            killerName = killer instanceof TacticalNpcEntity npc && !npc.callsign().isEmpty()
                ? npc.callsign()
                : killer.getName().getString();
            dist = (float) victim.position().distanceTo(killer.position());
            weaponName = resolveWeaponName(killer.getMainHandItem());
        } else if (attacker != null) {
            killerName = attacker.getName().getString();
            dist = (float) victim.position().distanceTo(attacker.position());
        } else {
            killerName = source.getMsgId();
        }

        DogTagData data = DogTagData.fallen(
            victimName, factionId, level,
            killerName, weaponName, dist,
            Instant.now().getEpochSecond()
        );
        return DogTagItem.create(data);
    }

    private static String resolveWeaponName(ItemStack stack) {
        if (stack.isEmpty()) return "";
        if (stack.getItem() instanceof IGun ig) {
            ResourceLocation gid = ig.getGunId(stack);
            if (gid != null) {
                var idx = TimelessAPI.getCommonGunIndex(gid);
                if (idx.isPresent()) {
                    String nameKey = idx.get().getPojo().getName();
                    if (nameKey != null && !nameKey.isEmpty()) {
                        return Component.translatable(nameKey).getString();
                    }
                }
                return gid.getPath();
            }
        }
        return stack.getHoverName().getString();
    }

    private static void spawnTagDrop(LivingEntity victim, ItemStack tagStack) {
        ItemEntity drop = new ItemEntity(victim.level(), victim.getX(), victim.getY() + 0.45, victim.getZ(), tagStack);
        drop.setDefaultPickUpDelay();
        victim.level().addFreshEntity(drop);
    }

    /** Registers {@code /dc_faction <faction_id>} so real players can select which faction they represent. */
    public static void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
            Commands.literal("dc_faction")
                .executes(ctx -> {
                    if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) return 0;
                    AiFaction cur = AiFaction.byId(player.getData(FieldKit.PLAYER_FACTION));
                    ctx.getSource().sendSuccess(() -> Component.literal(
                        "[Deep Combat] 当前所选扮演阵营: " + cur.zhName + " (" + cur.id + ") | 可选: " + String.join(", ", PLAYABLE_FACTIONS)), false);
                    return 1;
                })
                .then(Commands.argument("faction", StringArgumentType.word())
                    .suggests(FACTION_SUGGESTIONS)
                    .executes(ctx -> {
                        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) return 0;
                        String id = StringArgumentType.getString(ctx, "faction");
                        if (!PLAYABLE_FACTIONS.contains(id)) {
                            ctx.getSource().sendFailure(Component.literal("无效阵营，可选: " + String.join(", ", PLAYABLE_FACTIONS)));
                            return 0;
                        }
                        player.setData(FieldKit.PLAYER_FACTION, id);
                        ensurePersonalTag(player);
                        AiFaction f = AiFaction.byId(id);
                        ctx.getSource().sendSuccess(() -> Component.literal(
                            "[Deep Combat] 已切换扮演阵营为: " + f.zhName + "，个人狗牌铭文已同步更新！"), false);
                        return 1;
                    }))
        );
    }
}

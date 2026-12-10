package dev.momo.fieldkit.ai;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * In-game tactical AI testing &amp; inspection commands:
 * <ul>
 *   <li>{@code /dc_ai spawn <preset> [count] [map]} — spawn a solo combatant or squad under current or specified map profile</li>
 *   <li>{@code /dc_ai map [map_id]} — inspect or switch active map equipment curve (currently {@code default})</li>
 *   <li>{@code /dc_ai list} — list all registered faction &amp; AI player presets</li>
 *   <li>{@code /dc_ai debug <on|off>} — toggle overhead tactical state &amp; HP/ammo telemetry</li>
 *   <li>{@code /dc_ai clear [radius]} — discard tactical AI within radius (default 128m)</li>
 * </ul>
 */
public final class AiCommands {
    private static final SuggestionProvider<CommandSourceStack> PRESET_SUGGESTIONS =
        (ctx, builder) -> SharedSuggestionProvider.suggest(AiPreset.allIds(), builder);
    private static final SuggestionProvider<CommandSourceStack> MAP_SUGGESTIONS =
        (ctx, builder) -> SharedSuggestionProvider.suggest(RaidMapProfile.allIds(), builder);

    private AiCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(
            Commands.literal("dc_ai")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("spawn")
                    .then(Commands.argument("preset", StringArgumentType.word())
                        .suggests(PRESET_SUGGESTIONS)
                        .executes(ctx -> spawn(ctx.getSource(), StringArgumentType.getString(ctx, "preset"), -1, null))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 12))
                            .executes(ctx -> spawn(ctx.getSource(),
                                StringArgumentType.getString(ctx, "preset"),
                                IntegerArgumentType.getInteger(ctx, "count"), null))
                            .then(Commands.argument("map", StringArgumentType.word())
                                .suggests(MAP_SUGGESTIONS)
                                .executes(ctx -> spawn(ctx.getSource(),
                                    StringArgumentType.getString(ctx, "preset"),
                                    IntegerArgumentType.getInteger(ctx, "count"),
                                    StringArgumentType.getString(ctx, "map")))))))
                .then(Commands.literal("map")
                    .executes(ctx -> showMap(ctx.getSource()))
                    .then(Commands.argument("map_id", StringArgumentType.word())
                        .suggests(MAP_SUGGESTIONS)
                        .executes(ctx -> setMap(ctx.getSource(), StringArgumentType.getString(ctx, "map_id")))))
                .then(Commands.literal("list")
                    .executes(ctx -> listPresets(ctx.getSource())))
                .then(Commands.literal("debug")
                    .then(Commands.literal("on").executes(ctx -> setDebug(ctx.getSource(), true)))
                    .then(Commands.literal("off").executes(ctx -> setDebug(ctx.getSource(), false))))
                .then(Commands.literal("clear")
                    .executes(ctx -> clear(ctx.getSource(), 128))
                    .then(Commands.argument("radius", IntegerArgumentType.integer(8, 512))
                        .executes(ctx -> clear(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius")))))
        );
    }

    private static int spawn(CommandSourceStack src, String presetId, int countOverride, String mapId) {
        AiPreset preset = AiPreset.byId(presetId);
        if (preset == null) {
            src.sendFailure(Component.literal("未知 AI 预设: " + presetId + "，可用: " + String.join(", ", AiPreset.allIds())));
            return 0;
        }
        RaidMapProfile map = RaidMapProfile.active();
        if (mapId != null) {
            map = RaidMapProfile.byId(mapId);
            if (map == null) {
                src.sendFailure(Component.literal("未知地图配置: " + mapId + "，可用: " + String.join(", ", RaidMapProfile.allIds())));
                return 0;
            }
        }
        ServerLevel level = src.getLevel();
        Vec3 pos = src.getPosition();
        if (src.getEntity() != null) {
            Vec3 flatLook = src.getEntity().getLookAngle().multiply(1, 0, 1);
            Vec3 forward = flatLook.lengthSqr() > 1e-4
                ? flatLook.normalize()
                : Vec3.directionFromRotation(0.0f, src.getEntity().getYRot());
            pos = pos.add(forward.scale(4.5));
        }
        var spawned = preset.spawn(level, pos, countOverride, map);
        final RaidMapProfile usedMap = map;
        src.sendSuccess(() -> Component.literal(
            String.format("[Deep Combat AI] 已生成 %d 名 [%s]（阵营:%s · 强度:%s · 默契:%s · 地图:%s）",
                spawned.size(), preset.zhTitle(), preset.faction().zhName, preset.tier().badge,
                preset.cohesion().zhLabel, usedMap.zhName())), true);
        return spawned.size();
    }

    private static int showMap(CommandSourceStack src) {
        RaidMapProfile cur = RaidMapProfile.active();
        src.sendSuccess(() -> Component.literal(
            String.format("[Deep Combat AI] 当前地图: %s (%s) | 外部通用池曲线: %s | 已注册地图: %s",
                cur.zhName(), cur.id(), cur.formatCurve(), String.join(", ", RaidMapProfile.allIds()))), false);
        return 1;
    }

    private static int setMap(CommandSourceStack src, String mapId) {
        RaidMapProfile next = RaidMapProfile.byId(mapId);
        if (next == null) {
            src.sendFailure(Component.literal("未知地图配置: " + mapId + "，可用: " + String.join(", ", RaidMapProfile.allIds())));
            return 0;
        }
        RaidMapProfile.setActive(next);
        src.sendSuccess(() -> Component.literal(
            String.format("[Deep Combat AI] 已切换当前地图至 %s (%s) | 外部池曲线: %s",
                next.zhName(), next.id(), next.formatCurve())), true);
        return 1;
    }

    private static int listPresets(CommandSourceStack src) {
        StringBuilder sb = new StringBuilder("[Deep Combat AI] 可用预设 (").append(AiPreset.allIds().size()).append("): ");
        sb.append(String.join(", ", AiPreset.allIds()));
        src.sendSuccess(() -> Component.literal(sb.toString()), false);
        return AiPreset.allIds().size();
    }

    private static int setDebug(CommandSourceStack src, boolean on) {
        TacticalNpcEntity.DEBUG_OVERHEAD = on;
        src.sendSuccess(() -> Component.literal("[Deep Combat AI] 头顶状态调试已" + (on ? "开启" : "关闭")), false);
        return 1;
    }

    private static int clear(CommandSourceStack src, int radius) {
        ServerLevel level = src.getLevel();
        Vec3 pos = src.getPosition();
        var list = level.getEntitiesOfClass(TacticalNpcEntity.class, new AABB(pos, pos).inflate(radius));
        Set<String> clearedTeams = new HashSet<>();
        for (TacticalNpcEntity npc : list) {
            if (!npc.teamId().isEmpty()) clearedTeams.add(npc.teamId());
            npc.discard();
        }
        for (String team : clearedTeams) {
            SquadBlackboard.remove(team);
        }
        int n = list.size();
        src.sendSuccess(() -> Component.literal("[Deep Combat AI] 已清理半径 " + radius + "m 内 " + n + " 名战术 AI"), false);
        return n;
    }
}

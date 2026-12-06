package dev.momo.fieldkit.client.acoustics;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.momo.fieldkit.acoustics.AcousticProfile;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Client-side command /dc_audio for live A/B listening tests and spatial telemetry:
 *  - /dc_audio status
 *  - /dc_audio preset <auto|comtac8|delta_open|sordin_warm|razor_balanced|gssh_raw|naked>
 *  - /dc_audio debug <on|off>
 */
public final class AcousticCommands {
    private static final SuggestionProvider<CommandSourceStack> PRESET_SUGGESTIONS = (ctx, builder) -> {
        List<String> opts = new ArrayList<>();
        opts.add("auto");
        opts.addAll(AcousticProfile.allIds());
        return SharedSuggestionProvider.suggest(opts, builder);
    };

    private AcousticCommands() {}

    public static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(
            Commands.literal("dc_audio")
                .then(Commands.literal("status").executes(ctx -> showStatus(ctx.getSource())))
                .then(Commands.literal("preset")
                    .then(Commands.argument("id", StringArgumentType.word())
                        .suggests(PRESET_SUGGESTIONS)
                        .executes(ctx -> setPreset(ctx.getSource(), StringArgumentType.getString(ctx, "id")))))
                .then(Commands.literal("debug")
                    .then(Commands.literal("on").executes(ctx -> setDebug(ctx.getSource(), true)))
                    .then(Commands.literal("off").executes(ctx -> setDebug(ctx.getSource(), false))))
        );
    }

    private static int showStatus(CommandSourceStack src) {
        AcousticProfile active = DynamicAcousticEngine.activeProfile();
        VoxelSpatialSolver.RoomAcoustics room = DynamicAcousticEngine.currentRoom();
        String mode = DynamicAcousticEngine.presetOverride() != null ? "手动试听覆盖" : "自动跟随穿戴耳机";
        src.sendSuccess(() -> Component.literal(
            "§6[深度作战 · 战术声学]\n"
            + "§7当前配置：§f" + active.displayName() + " §8(" + active.id() + " / " + mode + ")\n"
            + "§7米制拾音：§a前向 " + Math.round(active.frontRange()) + "m §7/ 侧后 " + Math.round(active.rearRange()) + "m"
            + "  §7环境降噪：§b" + active.noiseReductionPercent() + "%"
            + "  §7压枪上限：§c" + Math.round(active.blastCeiling() * 100) + "% (" + String.format(java.util.Locale.ROOT, "%.2fs", active.releaseSeconds()) + ")\n"
            + "§7环境空间：§e" + room.label() + " §7(封闭度 " + Math.round(room.enclosure() * 100) + "% / 混响衰减 "
            + String.format(java.util.Locale.ROOT, "%.2fs", room.decayTime()) + " / 回音湿比 " + Math.round(room.wetLevel() * 100) + "%)\n"
            + "§7引擎状态：§fHRTF=" + (DynamicAcousticEngine.isHrtfActive() ? "§a开启" : "§c关闭")
            + " §f| EFX滤波=" + (DynamicAcousticEngine.isEfxAvailable() ? "§a开启" : "§c关闭")
            + " §f| 空间模式=" + (DynamicAcousticEngine.isSprLoaded() ? "§bSPR兼容协同" : "§a彩六门洞绕射+EFX矿洞混响") + "\n"
            + "§7最近声源：§f" + DynamicAcousticEngine.lastTelemetry()
        ), false);
        return 1;
    }

    private static int setPreset(CommandSourceStack src, String id) {
        if ("auto".equalsIgnoreCase(id)) {
            DynamicAcousticEngine.setPresetOverride(null);
            AcousticProfile cur = DynamicAcousticEngine.activeProfile();
            src.sendSuccess(() -> Component.literal("§a[声学] 已恢复自动跟随穿戴耳机（当前：" + cur.displayName() + "）"), false);
            return 1;
        }
        AcousticProfile target = AcousticProfile.byId(id.toLowerCase(java.util.Locale.ROOT));
        if (target == null) {
            src.sendFailure(Component.literal("§c未知预设：" + id + "。可用：auto, " + String.join(", ", AcousticProfile.allIds())));
            return 0;
        }
        DynamicAcousticEngine.setPresetOverride(target);
        src.sendSuccess(() -> Component.literal(
            "§a[声学] 已实时切换至 §e" + target.displayName()
            + " §7(前向 " + Math.round(target.frontRange()) + "m / 降噪 " + target.noiseReductionPercent()
            + "% / 压枪恢复 " + String.format(java.util.Locale.ROOT, "%.2fs", target.releaseSeconds()) + ")"
        ), false);
        return 1;
    }

    private static int setDebug(CommandSourceStack src, boolean on) {
        DynamicAcousticEngine.setDebugHud(on);
        src.sendSuccess(() -> Component.literal("§b[声学] 实时空间/门洞绕射监控条已" + (on ? "§a开启" : "§7关闭")), false);
        return 1;
    }
}

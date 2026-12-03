package dev.momo.fieldkit.mixin.client;

import net.minecraft.client.gui.Gui;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Gui.HeartType.class)
public interface HeartTypeAccess {
    /** Uses the same poison, wither, freezing and modded-heart selection as the vanilla HUD. */
    @Invoker("forPlayer")
    static Gui.HeartType fieldkit$forPlayer(Player player) { throw new AssertionError(); }
}

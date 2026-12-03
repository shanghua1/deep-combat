package dev.momo.fieldkit.mixin.client;

import com.tacz.guns.client.input.RefitKey;
import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.armor.ArmorRefit;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RefitKey.class)
public abstract class ArmorRefitKeyMixin {
    @Inject(method = "onRefitPress", at = @At("HEAD"), cancellable = true, remap = false)
    private static void fieldkit$refitArmor(CallbackInfo callback) {
        var mc = Minecraft.getInstance();
        if (com.tacz.guns.util.InputExtraCheck.isInGame() && mc.player != null && !mc.player.isSpectator()
            && !ArmorRefit.slots(mc.player.getMainHandItem()).isEmpty()) {
            PacketDistributor.sendToServer(FieldKit.OpenArmorRefit.INSTANCE);
            callback.cancel();
        }
    }
}

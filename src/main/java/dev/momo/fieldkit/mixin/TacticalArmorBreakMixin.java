package dev.momo.fieldkit.mixin;

import dev.momo.fieldkit.armor.TacticalArmor;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStack.class)
public abstract class TacticalArmorBreakMixin {
    @Inject(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"), cancellable = true)
    private void fieldkit$keepZeroDurability(int damage, ServerLevel level, LivingEntity wearer, Consumer<Item> onBreak, CallbackInfo callback) {
        ItemStack stack = (ItemStack)(Object)this;
        if (!(stack.getItem() instanceof TacticalArmor)) return;
        stack.setDamageValue(stack.getMaxDamage());
        callback.cancel();
    }
}

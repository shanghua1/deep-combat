package dev.momo.fieldkit.armor;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class PlateItem extends BlockItem {
    final int armor, toughness;
    public PlateItem(PlateBlock block, int durability, int armor, int toughness) {
        super(block, new Properties().durability(durability));
        this.armor = armor;
        this.toughness = toughness;
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("refit.fieldkit.plate_profile", armor, toughness).withColor(0x86c5e8));
        tooltip.add(Component.translatable("refit.fieldkit.durability", stack.getMaxDamage() - stack.getDamageValue(),
            stack.getMaxDamage()).withColor(0xaaaaaa));
    }
}

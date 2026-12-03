package dev.momo.fieldkit.armor;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class HeadsetItem extends Item {
    private final String finish;
    public HeadsetItem(String finish) {
        super(new Properties().stacksTo(1));
        this.finish = finish;
    }
    @Override public Component getName(ItemStack stack) {
        return Component.translatable("item.fieldkit.comtac8").withColor(dev.momo.fieldkit.GearQuality.GOLD.text);
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("color.fieldkit.comtac8_" + finish).withColor(0xaaaaaa));
    }
}

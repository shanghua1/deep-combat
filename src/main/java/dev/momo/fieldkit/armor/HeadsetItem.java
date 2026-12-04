package dev.momo.fieldkit.armor;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class HeadsetItem extends Item {
    private final String finish;
    private final double pickupRange;
    private final float pickupGain, blastScale, ambientScale;

    public HeadsetItem(String finish) {
        this(finish, 36.0, 1.85f, 0.55f, 0.28f);
    }

    public HeadsetItem(String finish, double pickupRange, float pickupGain, float blastScale, float ambientScale) {
        super(new Properties().stacksTo(1));
        this.finish = finish;
        this.pickupRange = pickupRange;
        this.pickupGain = pickupGain;
        this.blastScale = blastScale;
        this.ambientScale = ambientScale;
    }

    public double pickupRange() { return pickupRange; }
    public float pickupGain() { return pickupGain; }
    public float blastScale() { return blastScale; }
    public float ambientScale() { return ambientScale; }
    @Override public Component getName(ItemStack stack) {
        return Component.translatable("item.fieldkit.comtac8").withColor(dev.momo.fieldkit.GearQuality.GOLD.text);
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("color.fieldkit.comtac8_" + finish).withColor(0xaaaaaa));
    }
}

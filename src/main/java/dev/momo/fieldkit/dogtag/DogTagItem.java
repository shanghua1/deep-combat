package dev.momo.fieldkit.dogtag;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearQuality;
import dev.momo.fieldkit.ai.AiFaction;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Operator identification dog tag (1x1, 30g).
 * Carried exclusively by real players and AI players ({@link AiFaction#AI_PLAYER}).
 * Supports 3D tabletop display in hideouts and automatic upgrade to a custom Blockbench model once supplied.
 */
public final class DogTagItem extends Item {
    private static final DateTimeFormatter TIME_FMT =
        DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault());

    public DogTagItem() {
        super(new Properties().stacksTo(1));
    }

    public static DogTagData data(ItemStack stack) {
        return stack.getOrDefault(FieldKit.DOG_TAG_DATA.get(), DogTagData.EMPTY);
    }

    public static ItemStack create(DogTagData data) {
        ItemStack stack = new ItemStack(FieldKit.DOG_TAG.get());
        stack.set(FieldKit.DOG_TAG_DATA.get(), data);
        return stack;
    }

    public static GearQuality qualityOf(ItemStack stack) {
        DogTagData d = data(stack);
        if (d.fallen()) {
            if (d.level() >= 35) return GearQuality.GOLD;
            if (d.level() >= 20) return GearQuality.PURPLE;
        }
        return GearQuality.BLUE;
    }

    @Override
    public Component getName(ItemStack stack) {
        DogTagData d = data(stack);
        GearQuality q = qualityOf(stack);
        if (!d.ownerName().isEmpty()) {
            String key = d.fallen() ? "item.fieldkit.dog_tag.fallen" : "item.fieldkit.dog_tag.owned";
            return Component.translatable(key, d.ownerName()).withColor(q.text);
        }
        return Component.translatable("item.fieldkit.dog_tag").withColor(q.text);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        DogTagData d = data(stack);
        if (d.ownerName().isEmpty()) return;
        AiFaction f = AiFaction.byId(d.factionId());
        tooltip.add(Component.translatable("tooltip.fieldkit.dogtag_owner", d.ownerName()).withColor(0xe6ece6));
        tooltip.add(Component.translatable("tooltip.fieldkit.dogtag_faction_lv", f.zhName, d.level()).withColor(f.badgeColor));
        if (d.fallen()) {
            if (!d.killerName().isEmpty()) {
                tooltip.add(Component.translatable("tooltip.fieldkit.dogtag_killer", d.killerName()).withColor(0xe08070));
            }
            if (!d.weaponName().isEmpty()) {
                tooltip.add(Component.translatable("tooltip.fieldkit.dogtag_weapon", d.weaponName()).withColor(0xd8b878));
            }
            if (d.distanceMeters() > 0.1f) {
                String dist = String.format(Locale.ROOT, "%.1fm", d.distanceMeters());
                tooltip.add(Component.translatable("tooltip.fieldkit.dogtag_distance", dist).withColor(0x9ab8c8));
            }
            if (d.fallenEpochSec() > 0L) {
                tooltip.add(Component.translatable("tooltip.fieldkit.dogtag_time",
                    TIME_FMT.format(Instant.ofEpochSecond(d.fallenEpochSec()))).withColor(0x9a9f98));
            }
        } else {
            tooltip.add(Component.translatable("tooltip.fieldkit.dogtag_active").withColor(0x88c090));
        }
    }
}

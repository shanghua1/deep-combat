package dev.momo.fieldkit.ballistics;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.resource.pojo.data.gun.BulletData;
import com.tacz.guns.resource.pojo.data.gun.ExtraDamage;
import dev.momo.fieldkit.armor.PlateItem;
import dev.momo.fieldkit.armor.TacticalArmor;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Data-driven Lv.1-Lv.6 ballistic armor specs and 100-HP TTK ammo profiles.
 *  - Existing TaCZ bullets automatically scale from vanilla 20-HP values onto Deep Combat's 100-HP TTK curve
 *    (0.8s entry pistol / 0.45s standard AR / 0.20s heavy ASh-12 on unarmored upper chest; ~2.0s armored combat).
 *  - Future native Deep Combat ammo registers exact (fleshDamage, pen, armorDamageRatio) in AMMO_OVERRIDES.
 */
public final class BallisticProfile {
    public static final int MAX_ARMOR_CLASS = 6;
    /** Maps TaCZ 20-HP placeholder gun damage onto Deep Combat 100-HP TTK anchors. */
    public static final float TACZ_PLACEHOLDER_DAMAGE_SCALE = 2.40f;

    public record ArmorSpec(
        int armorClass,            // 0..6
        float destructibility,     // material wear multiplier (UHMWPE 0.45, Ti 0.55, Composite 0.60, Kevlar 0.65, Steel 0.70, Ceramic 0.80)
        boolean coversAbdomen,     // true for full-coverage heavy vests (e.g. AS-IOTV)
        boolean coversArms         // true for heavy shoulder/arm pads
    ) {
        public static final ArmorSpec NONE = new ArmorSpec(0, 1.0f, false, false);
    }

    public record AmmoSpec(
        float fleshDamage,         // native 100-HP flesh damage (<= 0 means scale from TaCZ event baseAmount)
        float pen,                 // 10..65 (10=Lv.1, 20=Lv.2, 30=Lv.3, 40=Lv.4, 50=Lv.5, 60=Lv.6)
        float armorDamageRatio     // 0.25..0.85 fraction of damage applied to armor durability
    ) {}

    private static final Map<ResourceLocation, AmmoSpec> AMMO_OVERRIDES = new ConcurrentHashMap<>();

    public static void registerAmmo(ResourceLocation ammoId, AmmoSpec spec) {
        AMMO_OVERRIDES.put(ammoId, spec);
    }

    /** Resolves ballistic armor profile of a helmet, chest vest soft liner, or SAPI plate. */
    public static ArmorSpec armorSpecOf(ItemStack stack) {
        if (stack.isEmpty() || TacticalArmor.broken(stack)) return ArmorSpec.NONE;
        Item item = stack.getItem();

        // Ballistic SAPI plates (Lv.3-Lv.6)
        if (item instanceof PlateItem) {
            if (stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage()) return ArmorSpec.NONE;
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            if (path.contains("lv6")) return new ArmorSpec(6, 0.45f, false, false); // AS-XSAPI-VI UHMWPE
            if (path.contains("lv5")) return new ArmorSpec(5, 0.55f, false, false); // Ti64-V Titanium
            if (path.contains("lv4")) return new ArmorSpec(4, 0.80f, false, false); // ESAPI-IV Ceramic
            if (path.contains("lv3")) return new ArmorSpec(3, 0.70f, false, false); // AR500-III Steel
            return new ArmorSpec(3, 0.70f, false, false);
        }

        // Deep Combat tactical armor pieces
        if (item instanceof TacticalArmor armor) {
            String path = armor.modelKey();
            if (armor.getEquipmentSlot() == EquipmentSlot.HEAD) {
                if (path.contains("as_exfil")) return new ArmorSpec(5, 0.60f, false, false); // Lv.5 ballistic helmet
                if (path.contains("as_exo5")) return new ArmorSpec(5, 0.78f, false, false);  // Lv.5 enclosed exoskeleton helmet
                if (path.contains("as_rsh4")) return new ArmorSpec(4, 0.72f, false, false);  // Lv.4 heavy urban riot helmet
                if (path.contains("as_pasgt")) return new ArmorSpec(3, 0.68f, false, false); // Lv.3 police ballistic helmet
                return new ArmorSpec(4, 0.65f, false, false);
            }
            if (armor.getEquipmentSlot() == EquipmentSlot.CHEST) {
                if (path.contains("as_iotv")) return new ArmorSpec(3, 0.65f, true, true);    // Lv.3 full soft liner + plate slots up to Lv.6
                if (path.contains("as_exo5")) return new ArmorSpec(5, 0.78f, true, true);    // Lv.5 exoskeleton full soft liner + front/back plates
                if (path.contains("as_rbav")) return new ArmorSpec(4, 0.72f, true, true);    // Lv.4 urban riot chest+abdomen+upper arms + front/back plates
                if (path.contains("as_ar12")) return new ArmorSpec(3, 0.68f, false, false);  // Lv.3 upper chest only armored rig + front/back plates
                return new ArmorSpec(2, 0.65f, false, false);
            }
            if (armor.getEquipmentSlot() == EquipmentSlot.LEGS || armor.getEquipmentSlot() == EquipmentSlot.FEET) {
                if (path.contains("as_exo5")) return new ArmorSpec(3, 0.78f, false, false);
                if (path.contains("as_rg4") || path.contains("as_rbx")) return new ArmorSpec(2, 0.72f, false, false);
                if (path.contains("as_bdu") || path.contains("as_tx")) return new ArmorSpec(1, 0.72f, false, false);
                return new ArmorSpec(2, 0.65f, false, false);
            }
        }

        // Vanilla / third-party armor fallback mapped conservatively to Lv.1-Lv.4 (never exceeds Lv.6)
        if (item instanceof ArmorItem vanilla) {
            int def = vanilla.getDefense();
            int cls = def >= 8 ? 3 : def >= 5 ? 2 : 1;
            return new ArmorSpec(cls, 0.75f, vanilla.getEquipmentSlot() == EquipmentSlot.CHEST, false);
        }
        return ArmorSpec.NONE;
    }

    /** Resolves ammo penetration & damage profile (custom Deep Combat override -> TaCZ placeholder mapping). */
    public static AmmoSpec resolveAmmo(EntityKineticBullet bullet, ResourceLocation gunId, float eventBaseAmount) {
        if (bullet != null) {
            ResourceLocation ammoId = bullet.getAmmoId();
            if (ammoId != null) {
                AmmoSpec custom = AMMO_OVERRIDES.get(ammoId);
                if (custom != null) return custom;
            }
        }

        float armorIgnore = 0.25f;
        if (gunId != null) {
            var opt = TimelessAPI.getCommonGunIndex(gunId);
            if (opt.isPresent()) {
                BulletData bd = opt.get().getBulletData();
                if (bd != null && bd.getExtraDamage() != null) {
                    ExtraDamage ex = bd.getExtraDamage();
                    armorIgnore = Math.clamp(ex.getArmorIgnore(), 0.0f, 1.0f);
                }
            }
        }

        // Map TaCZ armorIgnore [0.0..1.0] -> Tarkov Pen [10..64] (Lv.1..Lv.6)
        float pen = 10.0f + armorIgnore * 54.0f;
        float scaledFlesh = Math.max(4.0f, eventBaseAmount * TACZ_PLACEHOLDER_DAMAGE_SCALE);
        float armorDmgRatio = 0.34f + armorIgnore * 0.38f;
        return new AmmoSpec(scaledFlesh, pen, armorDmgRatio);
    }

    private BallisticProfile() {}
}

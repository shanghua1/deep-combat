package dev.momo.fieldkit.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearStorage;
import dev.momo.fieldkit.armor.TacticalArmor;
import dev.momo.fieldkit.medical.MedicalActions;
import dev.momo.fieldkit.medical.MedicalItem;
import dev.momo.fieldkit.medical.Medicine;
import dev.momo.fieldkit.menu.GearContents;
import dev.momo.fieldkit.menu.GearGrid;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Client-side controller for:
 *  - Tab -> Open Deep Combat loadout (Shift+Tab opens vanilla/creative inventory; Alt+Tab shows player list)
 *  - Short-tap E (< 180 ms) -> Immediately use preferred/auto medical item from Hotbar, Pockets, or Chest Rig
 *  - Hold E (>= 180 ms) -> Open Tactical Medical Radial Wheel (MedicalRadialScreen)
 */
public final class QuickMedicalClient {
    private static final long HOLD_THRESHOLD_MS = 180L;

    private static ItemStack syncedRig = ItemStack.EMPTY;
    private static ItemStack syncedBackpack = ItemStack.EMPTY;
    private static String lastSelectedKey = "";
    private static String lastSelectedCategory = "";
    private static boolean keyWasDown = false;
    private static boolean wheelOpenedForHold = false;
    private static long pressStartMs = 0L;

    public record MedEntry(
        int sourceKind,
        int slotIndex,
        ItemStack stack,
        String sourceLabelKey,
        int totalDoses,
        int stackCount,
        String uniqueKey,
        String categoryKey
    ) {
        public boolean isKit() {
            return stack.getItem() instanceof MedicalItem m && m.kit;
        }
    }

    public static void setSyncedRig(ItemStack rig) {
        syncedRig = rig == null ? ItemStack.EMPTY : rig.copy();
    }

    public static void setSyncedGear(ItemStack rig, ItemStack backpack) {
        syncedRig = rig == null ? ItemStack.EMPTY : rig.copy();
        syncedBackpack = backpack == null ? ItemStack.EMPTY : backpack.copy();
    }

    public static ItemStack syncedRig() { return syncedRig; }
    public static ItemStack syncedBackpack() { return syncedBackpack; }

    public static void reset() {
        syncedRig = ItemStack.EMPTY;
        syncedBackpack = ItemStack.EMPTY;
        keyWasDown = false;
        wheelOpenedForHold = false;
        pressStartMs = 0L;
    }

    public static void notifyWheelClosed() {
        wheelOpenedForHold = true;
        pressStartMs = 0L;
        keyWasDown = isKeyHeld(Minecraft.getInstance(), FieldClient.KEY_QUICK_MED);
    }

    public static String lastSelectedKey() {
        return lastSelectedKey;
    }

    public static boolean isKeyHeld(Minecraft mc, KeyMapping mapping) {
        if (mc == null || mc.getWindow() == null || mapping.isUnbound()) return false;
        InputConstants.Key key = mapping.getKey();
        long window = mc.getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        if (key.getType() == InputConstants.Type.KEYSYM) {
            return InputConstants.isKeyDown(window, key.getValue());
        }
        return mapping.isDown();
    }

    /** Collects usable medical items & IFAK kits across Hotbar (0..9), Pockets (10..15), and Equipped Chest Rig / Storage Vest (NOT Backpack). */
    public static List<MedEntry> collectAvailable(Player player) {
        List<MedEntry> kits = new ArrayList<>();
        Map<String, MedEntry> meds = new LinkedHashMap<>();

        var inv = player.getInventory();
        // 1. Hotbar (0..9)
        for (int i = 0; i < GearGrid.HOTBAR_SIZE; i++) {
            scanSlot(inv.getItem(i), MedicalActions.SOURCE_HOTBAR, i, "medical.fieldkit.src_hotbar", kits, meds);
        }
        // 2. Pockets (10..15)
        for (int i = GearGrid.HOTBAR_SIZE; i < GearGrid.PLAYER_SLOTS; i++) {
            scanSlot(inv.getItem(i), MedicalActions.SOURCE_POCKET, i, "medical.fieldkit.src_pocket", kits, meds);
        }
        // 3. Equipped Chest Rig / Storage Armor Vest
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        ItemStack rigHolder = TacticalArmor.hasStorage(chest) ? chest : syncedRig;
        if (!rigHolder.isEmpty() && rigHolder.getItem() instanceof GearStorage storage && storage.capacity() > 0) {
            GearContents contents = new GearContents(() -> rigHolder, storage);
            for (int i = 0; i < storage.capacity(); i++) {
                scanSlot(contents.getItem(i), MedicalActions.SOURCE_RIG, i, "medical.fieldkit.src_rig", kits, meds);
            }
        }

        List<MedEntry> result = new ArrayList<>(kits.size() + meds.size());
        result.addAll(kits);
        result.addAll(meds.values());
        return result;
    }

    private static void scanSlot(
        ItemStack stack,
        int sourceKind,
        int slotIndex,
        String sourceLabelKey,
        List<MedEntry> kits,
        Map<String, MedEntry> meds
    ) {
        if (!MedicalActions.isUsableMedical(stack)) return;
        MedicalItem item = (MedicalItem) stack.getItem();
        if (item.kit) {
            String key = "ifak:" + sourceKind + ":" + slotIndex;
            kits.add(new MedEntry(
                sourceKind, slotIndex, stack.copy(), sourceLabelKey,
                MedicalActions.total(stack), stack.getCount(), key, "ifak_medkit"
            ));
            return;
        }
        String id = item.medicine.id;
        int doses = MedicalActions.doses(stack);
        int totalDoses = doses + Math.max(0, stack.getCount() - 1) * item.medicine.doses;
        MedEntry existing = meds.get(id);
        if (existing == null) {
            meds.put(id, new MedEntry(
                sourceKind, slotIndex, stack.copy(), sourceLabelKey,
                totalDoses, stack.getCount(), id, id
            ));
        } else {
            // Keep first priority slot (Hotbar -> Pocket -> Rig), unless a partially used stack exists at same/better tier
            boolean preferNew = sourceKind <= existing.sourceKind
                && doses < MedicalActions.doses(existing.stack());
            meds.put(id, new MedEntry(
                preferNew ? sourceKind : existing.sourceKind(),
                preferNew ? slotIndex : existing.slotIndex(),
                preferNew ? stack.copy() : existing.stack(),
                preferNew ? sourceLabelKey : existing.sourceLabelKey(),
                existing.totalDoses() + totalDoses,
                existing.stackCount() + stack.getCount(),
                id, id
            ));
        }
    }

    public static void triggerSelected(MedEntry entry) {
        if (entry == null) return;
        lastSelectedKey = entry.uniqueKey();
        lastSelectedCategory = entry.categoryKey();
        PacketDistributor.sendToServer(new MedicalActions.QuickUse(entry.sourceKind(), entry.slotIndex()));
    }

    private static MedEntry pickDefault(List<MedEntry> entries) {
        if (!lastSelectedKey.isEmpty()) {
            for (MedEntry e : entries) {
                if (lastSelectedKey.equals(e.uniqueKey())) return e;
            }
        }
        if (!lastSelectedCategory.isEmpty()) {
            for (MedEntry e : entries) {
                if (lastSelectedCategory.equals(e.categoryKey())) return e;
            }
        }
        String[] priority = {
            Medicine.BANDAGE.id,
            Medicine.BLOOD.id,
            "ifak_medkit",
            Medicine.PAINKILLERS.id,
            Medicine.ADRENALINE.id,
            Medicine.MORPHINE.id
        };
        for (String cat : priority) {
            for (MedEntry e : entries) {
                if (cat.equals(e.categoryKey())) return e;
            }
        }
        return entries.get(0);
    }

    public static void tickInput(Minecraft mc) {
        if (mc.player == null || mc.player.isSpectator()) {
            keyWasDown = false;
            wheelOpenedForHold = false;
            pressStartMs = 0L;
            return;
        }

        if (mc.screen != null) {
            // While any screen (including MedicalRadialScreen) is open, track physical key state so release doesn't fire a tap
            while (FieldClient.KEY_QUICK_MED.consumeClick()) {}
            keyWasDown = isKeyHeld(mc, FieldClient.KEY_QUICK_MED);
            if (!keyWasDown) {
                wheelOpenedForHold = false;
                pressStartMs = 0L;
            }
            return;
        }

        // 1. Open Loadout (Tab; Shift+Tab opens vanilla/creative; Alt+Tab shows player list)
        while (FieldClient.KEY_OPEN_LOADOUT.consumeClick()) {
            if (Screen.hasAltDown()) continue;
            if (Screen.hasShiftDown()) {
                if (mc.gameMode != null && mc.gameMode.hasInfiniteItems()) {
                    mc.setScreen(new CreativeModeInventoryScreen(
                        mc.player, mc.player.connection.enabledFeatures(), mc.options.operatorItemsTab().get()
                    ));
                } else {
                    mc.setScreen(new InventoryScreen(mc.player));
                }
            } else {
                PacketDistributor.sendToServer(FieldKit.Open.INSTANCE);
            }
        }

        // 2. Quick-Heal (short tap E) / Tactical Medical Radial Wheel (hold E >= 180ms)
        while (FieldClient.KEY_QUICK_MED.consumeClick()) {}
        boolean down = isKeyHeld(mc, FieldClient.KEY_QUICK_MED);
        boolean busyHealing = MedicalActions.tag(mc.player.getMainHandItem()).contains("med_phase");

        if (down && !keyWasDown) {
            pressStartMs = Util.getMillis();
            wheelOpenedForHold = false;
        } else if (down && keyWasDown && !wheelOpenedForHold && pressStartMs > 0L) {
            if (!busyHealing && Util.getMillis() - pressStartMs >= HOLD_THRESHOLD_MS) {
                wheelOpenedForHold = true;
                List<MedEntry> entries = collectAvailable(mc.player);
                if (entries.isEmpty()) {
                    mc.player.displayClientMessage(
                        Component.translatable("medical.fieldkit.no_meds").withColor(0xff9b7a), true
                    );
                } else {
                    mc.setScreen(new MedicalRadialScreen(entries, lastSelectedKey, lastSelectedCategory));
                }
            }
        } else if (!down && keyWasDown) {
            if (!wheelOpenedForHold && pressStartMs > 0L && !busyHealing) {
                List<MedEntry> entries = collectAvailable(mc.player);
                if (entries.isEmpty()) {
                    mc.player.displayClientMessage(
                        Component.translatable("medical.fieldkit.no_meds").withColor(0xff9b7a), true
                    );
                } else {
                    triggerSelected(pickDefault(entries));
                }
            }
            pressStartMs = 0L;
            wheelOpenedForHold = false;
        }

        keyWasDown = down;
    }

    private QuickMedicalClient() {}
}

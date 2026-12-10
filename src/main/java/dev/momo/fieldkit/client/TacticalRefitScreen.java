package dev.momo.fieldkit.client;

import com.mojang.math.Axis;
import com.tacz.guns.client.gui.GunRefitScreen;
import com.tacz.guns.client.gui.components.refit.InventoryAttachmentSlot;
import com.tacz.guns.client.gui.components.refit.RefitTurnPageButton;
import com.tacz.guns.client.gui.components.refit.RefitUnloadButton;
import com.tacz.guns.client.input.RefitKey;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Equipment categories in TaCZ's refit view share its slots, inventory choices and controls. */
public abstract class TacticalRefitScreen extends GunRefitScreen {
    private static final int TOP = 11, INSET = 12;
    private int selected, page;
    private List<dev.momo.fieldkit.armor.RefitInventoryPool.Entry> displayed = List.of();
    private List<Boolean> filled = List.of();
    private float yaw = 162, targetYaw = 162;

    protected abstract ItemStack equipment();
    protected abstract int slotCount();
    protected abstract Component label(int slot);
    protected abstract ItemStack part(int slot);
    protected abstract boolean accepts(int slot, ItemStack candidate);
    protected abstract void change(int slot, int inventoryIndex);
    protected float slotYaw(int slot) { return 162; }

    private int slotX(int slot) { return width - INSET - (slotCount() - slot) * (SLOT_SIZE + 2); }
    private int rowSize() { return Math.max(1, Math.min(8, (height - 75) / SLOT_SIZE)); }
    private int lastPage() { return Math.max(0, (displayed.size() - 1) / rowSize()); }

    private List<dev.momo.fieldkit.armor.RefitInventoryPool.Entry> choices() {
        if (slotCount() == 0 || minecraft.player == null) return List.of();
        return dev.momo.fieldkit.armor.RefitInventoryPool.listCandidates(
            minecraft.player, stack -> accepts(selected, stack), true);
    }
    private boolean sameChoices(List<dev.momo.fieldkit.armor.RefitInventoryPool.Entry> a,
                                List<dev.momo.fieldkit.armor.RefitInventoryPool.Entry> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (a.get(i).token() != b.get(i).token() || !ItemStack.matches(a.get(i).stack(), b.get(i).stack())) return false;
        }
        return true;
    }
    private List<Boolean> occupation() {
        return IntStream.range(0, slotCount()).mapToObj(i -> !part(i).isEmpty()).toList();
    }

    @Override public void init() {
        clearWidgets();
        if (minecraft.player == null) return;
        selected = Math.clamp(selected, 0, Math.max(0, slotCount() - 1));
        displayed = choices();
        filled = occupation();
        page = Math.min(page, lastPage());
        var inv = minecraft.player.getInventory();
        for (int index = 0; index < slotCount(); index++) {
            int target = index;
            addRenderableWidget(new InventoryAttachmentSlot(slotX(index), TOP, -1, inv, button -> {
                selected = target;
                targetYaw = slotYaw(target);
                page = 0;
                init();
            }) {
                @Override public ItemStack getItemStack() { return target < slotCount() ? part(target) : ItemStack.EMPTY; }
                @Override public void renderTooltip(java.util.function.Consumer<ItemStack> consumer) {}
            });
        }
        int x = width - INSET - SLOT_SIZE, start = TOP + 38;
        if (selected < filled.size() && filled.get(selected))
            addRenderableWidget(new RefitUnloadButton(x + 5, TOP + 22, button -> change(selected, -1)));
        int first = page * rowSize();
        int end = Math.min(first + rowSize(), displayed.size());
        for (int i = first; i < end; i++) {
            var entry = displayed.get(i);
            int source = entry.token();
            addRenderableWidget(new InventoryAttachmentSlot(x, start + (i - first) * SLOT_SIZE, entry.stack(), inv,
                button -> change(selected, source)));
        }
        if (page > 0) addRenderableWidget(new RefitTurnPageButton(x - 21, start, true, button -> turn(-1)));
        if (page < lastPage()) addRenderableWidget(new RefitTurnPageButton(x, start + (end - first) * SLOT_SIZE, false, button -> turn(1)));
    }
    @Override public void tick() {
        super.tick();
        if (!filled.equals(occupation()) || !sameChoices(displayed, choices())) init();
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        if (filled.size() != slotCount()) init();
        var gear = equipment();
        String key = EquipmentModels.key(gear);
        if (!gear.isEmpty()) {
            g.drawCenteredString(font, gear.getHoverName(), width / 2, 14, 0xffffffff);
            yaw += net.minecraft.util.Mth.wrapDegrees(targetYaw - yaw) * Math.min(1, delta * .28f);
            renderPreview(g, gear, key);
        }
        super.render(g, mx, my, delta);
        if (slotCount() > 0) {
            int left = slotX(selected);
            g.renderOutline(left, TOP, SLOT_SIZE, SLOT_SIZE, 0xffbdd3ba);
            for (int i = 0; i < slotCount(); i++) if (overSlot(i, mx, my)) {
                var lines = new java.util.ArrayList<Component>();
                lines.add(label(i));
                var installed = part(i);
                if (!installed.isEmpty()) lines.addAll(getTooltipFromItem(minecraft, installed));
                g.renderComponentTooltip(font, lines, mx, my);
            }
        }
    }

    private void renderPreview(GuiGraphics g, ItemStack gear, String key) {
        boolean medical = gear.getItem() instanceof dev.momo.fieldkit.medical.MedicalItem;
        var armor = gear.getItem() instanceof dev.momo.fieldkit.armor.TacticalArmor ta ? ta : null;
        boolean helmet = armor != null && armor.getType() == net.minecraft.world.item.ArmorItem.Type.HELMET;
        String mesh = medical ? "medical/ifak_medkit_exterior" : armor != null ? armor.modelKey() : key;
        var model = EquipmentModels.get(mesh);
        var poses = g.pose();
        float size = Math.min(width * .36f, height * (medical ? .43f : helmet ? .72f : .55f));
        poses.pushPose();
        poses.translate(width * .48, height * .47, 160);
        poses.scale(size, size, size);
        poses.mulPose(Axis.XP.rotationDegrees(12));
        poses.mulPose(Axis.YP.rotationDegrees(yaw));
        if (medical) poses.translate(0, -1.17, 0);
        if (helmet) poses.translate(0, .29, 0);
        if (!helmet && !medical) poses.translate(0, -.34, 0);
        var texture = medical ? net.minecraft.client.renderer.RenderType.entityCutoutNoCull(
            dev.momo.fieldkit.FieldKit.id("textures/medical/ifak_medkit.png"))
            : EquipmentModels.layer(armor != null ? armor.textureKey() : "as_snow_armor", armor != null && armor.translucent());
        var attached = helmet && slotCount() > 0 ? part(0) : ItemStack.EMPTY;
        var defaultHeadset = helmet ? model.getNode("default_headset") : null;
        if (defaultHeadset != null) defaultHeadset.visible = false;
        var vertices = g.bufferSource().getBuffer(texture);
        for (var bone : model.getShouldRender())
            bone.render(poses, ItemDisplayContext.NONE, vertices, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        g.flush();
        if (attached.getItem() instanceof dev.momo.fieldkit.armor.HeadsetItem attachedHeadset) {
            var headset = EquipmentModels.get(attachedHeadset.modelId());
            var band = headset.getNode("headband_bare");
            var rails = headset.getNode("rail_mounts");
            boolean oldBand = band != null && band.visible;
            boolean oldRails = rails != null && rails.visible;
            if (band != null) band.visible = false;
            if (rails != null) rails.visible = true;
            var ears = g.bufferSource().getBuffer(EquipmentModels.layer(EquipmentModels.key(attached)));
            for (var bone : headset.getShouldRender())
                bone.render(poses, ItemDisplayContext.NONE, ears, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            g.flush();
            if (band != null) band.visible = oldBand;
            if (rails != null) rails.visible = oldRails;
        }
        poses.popPose();
    }
    private boolean overSlot(int slot, double x, double y) {
        return x >= slotX(slot) && x < slotX(slot) + SLOT_SIZE && y >= TOP && y < TOP + SLOT_SIZE;
    }
    private void turn(int step) { page = Math.clamp(page + step, 0, lastPage()); init(); }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 1) for (int i = 0; i < slotCount(); i++) {
            if (overSlot(i, x, y)) { change(i, -1); return true; }
        }
        return super.mouseClicked(x, y, button);
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical == 0) return false;
        turn(vertical < 0 ? 1 : -1);
        return true;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button == 0 && x < width - 110 && y > 42) { targetYaw += (float)dx * 1.3f; return true; }
        return super.mouseDragged(x, y, button, dx, dy);
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (RefitKey.REFIT_KEY.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, modifiers);
    }
}

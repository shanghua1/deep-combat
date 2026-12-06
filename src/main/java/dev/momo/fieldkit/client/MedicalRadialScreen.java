package dev.momo.fieldkit.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.momo.fieldkit.GearQuality;
import dev.momo.fieldkit.ItemProfile;
import dev.momo.fieldkit.client.QuickMedicalClient.MedEntry;
import dev.momo.fieldkit.medical.MedicalActions;
import dev.momo.fieldkit.medical.MedicalItem;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

/**
 * Translucent tactical FPS radial wheel opened by holding Quick-Heal (default E).
 * Displays usable medical items & IFAK-4S kits from Hotbar, Pockets, and Equipped Chest Rig / Storage Vest.
 * Move cursor onto a wedge and release E (or left-click) to trigger full first-person medical animation.
 */
public final class MedicalRadialScreen extends Screen {
    private static final float INNER_RADIUS = 36f;
    private static final float OUTER_RADIUS = 104f;
    private static final float HOVER_OUTER_RADIUS = 111f;
    private static final float DEADZONE_RADIUS = 30f;

    private final List<MedEntry> entries;
    private final long openTimeMs;
    private int hoveredIndex = -1;
    private int preselectedIndex = -1;
    private boolean confirmed = false;

    public MedicalRadialScreen(List<MedEntry> entries, String lastKey, String lastCategory) {
        super(Component.translatable("medical.fieldkit.wheel_title"));
        this.entries = entries;
        this.openTimeMs = Util.getMillis();
        for (int i = 0; i < entries.size(); i++) {
            if (!lastKey.isEmpty() && lastKey.equals(entries.get(i).uniqueKey())) {
                this.preselectedIndex = i;
                break;
            }
        }
        if (this.preselectedIndex < 0 && !lastCategory.isEmpty()) {
            for (int i = 0; i < entries.size(); i++) {
                if (lastCategory.equals(entries.get(i).categoryKey())) {
                    this.preselectedIndex = i;
                    break;
                }
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Keep live FPS world visible without heavy blur/dimming
    }

    @Override
    public void tick() {
        super.tick();
        if (minecraft == null || minecraft.player == null || !minecraft.player.isAlive()) {
            onClose();
            return;
        }
        if (!QuickMedicalClient.isKeyHeld(minecraft, FieldClient.KEY_QUICK_MED)) {
            confirmAndClose();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float cx = width * 0.5f;
        float cy = height * 0.5f;
        updateHover(mouseX, mouseY, cx, cy);

        float openAnim = Mth.clamp((Util.getMillis() - openTimeMs) / 110f, 0.25f, 1.0f);
        float scale = 0.88f + 0.12f * (1f - (1f - openAnim) * (1f - openAnim));

        int count = entries.size();
        if (count == 0) {
            onClose();
            return;
        }

        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Matrix4f pose = g.pose().last().pose();
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

        // Soft circular dark tactical backdrop
        addFilledCircle(buf, pose, cx, cy, (HOVER_OUTER_RADIUS + 8f) * scale, 48, 0x620C1014);

        double sectorSpan = (Math.PI * 2.0) / count;
        double gapRad = count > 1 ? Math.toRadians(2.4) : 0.0;

        for (int i = 0; i < count; i++) {
            boolean hovered = (i == hoveredIndex);
            MedEntry entry = entries.get(i);
            GearQuality quality = ItemProfile.quality(entry.stack());
            int accentRgb = (quality != null ? quality.text : 0x95d783) & 0xFFFFFF;

            double centerAngle = -Math.PI * 0.5 + i * sectorSpan;
            double a0 = centerAngle - sectorSpan * 0.5 + gapRad * 0.5;
            double a1 = centerAngle + sectorSpan * 0.5 - gapRad * 0.5;

            float rIn = INNER_RADIUS * scale;
            float rOut = (hovered ? HOVER_OUTER_RADIUS : OUTER_RADIUS) * scale;

            int fillInner = hovered ? (0xD8000000 | blendRgb(0x232B32, accentRgb, 0.26f)) : 0xBC14191E;
            int fillOuter = hovered ? (0xE6000000 | blendRgb(0x2A353E, accentRgb, 0.34f)) : 0xCC1B2228;
            addAnnulusSector(buf, pose, cx, cy, rIn, rOut, a0, a1, fillInner, fillOuter);

            // Crisp quality-colored outer rim arc
            int rimColor = hovered ? (0xFF000000 | accentRgb) : (0xAA000000 | accentRgb);
            float rimThick = hovered ? 3.2f * scale : 2.0f * scale;
            addAnnulusSector(buf, pose, cx, cy, rOut - rimThick, rOut, a0, a1, rimColor, rimColor);

            // Subtle inner edge highlight when hovered or last-selected
            if (hovered) {
                addAnnulusSector(buf, pose, cx, cy, rIn, rIn + 2.0f * scale, a0, a1, 0xE6FFFFFF, 0xE6FFFFFF);
            } else if (i == preselectedIndex) {
                addAnnulusSector(buf, pose, cx, cy, rIn, rIn + 1.6f * scale, a0, a1, 0x99E5C97B, 0x99E5C97B);
            }
        }

        // Center hub disk + border ring
        float hubR = (INNER_RADIUS - 3.5f) * scale;
        addFilledCircle(buf, pose, cx, cy, hubR, 40, 0xE2101418);
        int hubBorder = hoveredIndex >= 0
            ? (0xEE000000 | ((ItemProfile.quality(entries.get(hoveredIndex).stack()).text) & 0xFFFFFF))
            : 0xAA5A6864;
        addAnnulusSector(buf, pose, cx, cy, hubR - 1.5f, hubR, 0, Math.PI * 2.0, hubBorder, hubBorder);

        MeshData mesh = buf.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
        RenderSystem.disableBlend();

        // Render item icons, dose badges, and source tags on each wedge
        for (int i = 0; i < count; i++) {
            boolean hovered = (i == hoveredIndex);
            MedEntry entry = entries.get(i);
            double centerAngle = -Math.PI * 0.5 + i * sectorSpan;
            float iconRadius = (hovered ? 73f : 69f) * scale;
            float ix = cx + (float) Math.cos(centerAngle) * iconRadius;
            float iy = cy + (float) Math.sin(centerAngle) * iconRadius;

            float itemScale = hovered ? 1.18f : 1.0f;
            g.pose().pushPose();
            g.pose().translate(ix, iy - 4f, 100f);
            g.pose().scale(itemScale, itemScale, 1f);
            g.renderItem(entry.stack(), -8, -8);
            g.pose().popPose();

            // Dose / capacity badge right under the icon
            String badge = badgeText(entry);
            int badgeColor = hovered ? 0xFFF7F7F2 : 0xFFD2D8D2;
            g.pose().pushPose();
            g.pose().translate(ix, iy + 8f, 120f);
            g.pose().scale(0.75f, 0.75f, 1f);
            g.drawCenteredString(font, badge, 0, 0, badgeColor);
            g.pose().popPose();

            // Source tag (快捷栏 / 口袋 / 胸挂)
            Component src = Component.translatable(entry.sourceLabelKey());
            int srcColor = sourceColor(entry.sourceKind(), hovered);
            g.pose().pushPose();
            g.pose().translate(ix, iy + 15.5f, 120f);
            g.pose().scale(0.65f, 0.65f, 1f);
            g.drawCenteredString(font, src, 0, 0, srcColor);
            g.pose().popPose();
        }

        // Render center hub info
        renderCenterHub(g, cx, cy);
    }

    private void renderCenterHub(GuiGraphics g, float cx, float cy) {
        if (hoveredIndex >= 0 && hoveredIndex < entries.size()) {
            MedEntry entry = entries.get(hoveredIndex);
            Component name = entry.stack().getHoverName();
            String sub = detailText(entry);
            Component src = Component.translatable(entry.sourceLabelKey());

            // Item name above center (scaled down gently if long)
            int nameW = font.width(name);
            float nameScale = nameW > 58 ? Math.max(0.56f, 58f / nameW) : 0.78f;
            g.pose().pushPose();
            g.pose().translate(cx, cy - 12f, 150f);
            g.pose().scale(nameScale, nameScale, 1f);
            g.drawCenteredString(font, name, 0, 0, 0xFFFFFFFF);
            g.pose().popPose();

            // Dose / slot capacity line
            g.pose().pushPose();
            g.pose().translate(cx, cy + 1f, 150f);
            g.pose().scale(0.74f, 0.74f, 1f);
            g.drawCenteredString(font, sub, 0, 0, 0xFFB8E2B0);
            g.pose().popPose();

            // Source label
            g.pose().pushPose();
            g.pose().translate(cx, cy + 11f, 150f);
            g.pose().scale(0.68f, 0.68f, 1f);
            g.drawCenteredString(font, src, 0, 0, sourceColor(entry.sourceKind(), true));
            g.pose().popPose();
        } else {
            g.pose().pushPose();
            g.pose().translate(cx, cy - 8f, 150f);
            g.pose().scale(0.74f, 0.74f, 1f);
            g.drawCenteredString(font, Component.translatable("medical.fieldkit.wheel_title"), 0, 0, 0xFFD8DDD8);
            g.pose().popPose();

            g.pose().pushPose();
            g.pose().translate(cx, cy + 4f, 150f);
            g.pose().scale(0.66f, 0.66f, 1f);
            g.drawCenteredString(font, Component.translatable("medical.fieldkit.wheel_cancel"), 0, 0, 0xFF8E9792);
            g.pose().popPose();
        }
    }

    private void updateHover(int mouseX, int mouseY, float cx, float cy) {
        double dx = mouseX - cx;
        double dy = mouseY - cy;
        double dist = Math.hypot(dx, dy);
        if (dist < DEADZONE_RADIUS || entries.isEmpty()) {
            hoveredIndex = -1;
            return;
        }
        int count = entries.size();
        if (count == 1) {
            hoveredIndex = 0;
            return;
        }
        // Angle measured clockwise from 12 o'clock (-PI/2)
        double angle = Math.atan2(dy, dx) + Math.PI * 0.5;
        double sectorSpan = (Math.PI * 2.0) / count;
        angle += sectorSpan * 0.5;
        angle = ((angle % (Math.PI * 2.0)) + Math.PI * 2.0) % (Math.PI * 2.0);
        hoveredIndex = Mth.clamp((int) (angle / sectorSpan), 0, count - 1);
    }

    private static String badgeText(MedEntry entry) {
        if (entry.isKit()) {
            return MedicalActions.occupied(entry.stack()) + "/4";
        }
        MedicalItem m = (MedicalItem) entry.stack().getItem();
        if (entry.stackCount() > 1) {
            return entry.totalDoses() + " (" + entry.stackCount() + ")";
        }
        return MedicalActions.doses(entry.stack()) + "/" + m.medicine.doses;
    }

    private static String detailText(MedEntry entry) {
        if (entry.isKit()) {
            int occ = MedicalActions.occupied(entry.stack());
            return occ + "/4 (" + (occ * 25) + "%)";
        }
        return badgeText(entry);
    }

    private static int sourceColor(int sourceKind, boolean hovered) {
        int base = switch (sourceKind) {
            case MedicalActions.SOURCE_HOTBAR -> 0xFFD9A6;
            case MedicalActions.SOURCE_POCKET -> 0xA9C4D8;
            default -> 0x9BD49B;
        };
        return (hovered ? 0xFF000000 : 0xB8000000) | base;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            updateHover((int) mouseX, (int) mouseY, width * 0.5f, height * 0.5f);
            confirmAndClose();
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            hoveredIndex = -1;
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            hoveredIndex = -1;
            onClose();
            return true;
        }
        // Quick number selection 1..9 while wheel is open
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_9) {
            int idx = keyCode - GLFW.GLFW_KEY_1;
            if (idx < entries.size()) {
                hoveredIndex = idx;
                confirmAndClose();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (FieldClient.KEY_QUICK_MED.matches(keyCode, scanCode)) {
            confirmAndClose();
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    private void confirmAndClose() {
        if (confirmed) return;
        confirmed = true;
        MedEntry chosen = (hoveredIndex >= 0 && hoveredIndex < entries.size()) ? entries.get(hoveredIndex) : null;
        onClose();
        if (chosen != null) {
            QuickMedicalClient.triggerSelected(chosen);
        }
    }

    @Override
    public void onClose() {
        confirmed = true;
        QuickMedicalClient.notifyWheelClosed();
        super.onClose();
    }

    // --- Smooth radial geometry helpers ---

    private static void addFilledCircle(BufferBuilder buf, Matrix4f pose, float cx, float cy, float radius, int steps, int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        double step = (Math.PI * 2.0) / steps;
        for (int i = 0; i < steps; i++) {
            double t0 = i * step;
            double t1 = (i + 1) * step;
            float x0 = cx + (float) Math.cos(t0) * radius;
            float y0 = cy + (float) Math.sin(t0) * radius;
            float x1 = cx + (float) Math.cos(t1) * radius;
            float y1 = cy + (float) Math.sin(t1) * radius;
            buf.addVertex(pose, cx, cy, 0f).setColor(r, g, b, a);
            buf.addVertex(pose, x0, y0, 0f).setColor(r, g, b, a);
            buf.addVertex(pose, x1, y1, 0f).setColor(r, g, b, a);
        }
    }

    private static void addAnnulusSector(
        BufferBuilder buf, Matrix4f pose,
        float cx, float cy,
        float rInner, float rOuter,
        double aStart, double aEnd,
        int innerArgb, int outerArgb
    ) {
        int steps = Math.max(8, (int) Math.ceil(Math.abs(aEnd - aStart) / Math.toRadians(6.0)));
        int ai = (innerArgb >>> 24) & 0xFF, ri = (innerArgb >>> 16) & 0xFF, gi = (innerArgb >>> 8) & 0xFF, bi = innerArgb & 0xFF;
        int ao = (outerArgb >>> 24) & 0xFF, ro = (outerArgb >>> 16) & 0xFF, go = (outerArgb >>> 8) & 0xFF, bo = outerArgb & 0xFF;
        for (int i = 0; i < steps; i++) {
            double t0 = aStart + (aEnd - aStart) * i / steps;
            double t1 = aStart + (aEnd - aStart) * (i + 1) / steps;
            float cos0 = (float) Math.cos(t0), sin0 = (float) Math.sin(t0);
            float cos1 = (float) Math.cos(t1), sin1 = (float) Math.sin(t1);
            float ix0 = cx + cos0 * rInner, iy0 = cy + sin0 * rInner;
            float ox0 = cx + cos0 * rOuter, oy0 = cy + sin0 * rOuter;
            float ix1 = cx + cos1 * rInner, iy1 = cy + sin1 * rInner;
            float ox1 = cx + cos1 * rOuter, oy1 = cy + sin1 * rOuter;

            buf.addVertex(pose, ix0, iy0, 0f).setColor(ri, gi, bi, ai);
            buf.addVertex(pose, ox0, oy0, 0f).setColor(ro, go, bo, ao);
            buf.addVertex(pose, ox1, oy1, 0f).setColor(ro, go, bo, ao);

            buf.addVertex(pose, ix0, iy0, 0f).setColor(ri, gi, bi, ai);
            buf.addVertex(pose, ox1, oy1, 0f).setColor(ro, go, bo, ao);
            buf.addVertex(pose, ix1, iy1, 0f).setColor(ri, gi, bi, ai);
        }
    }

    private static int blendRgb(int c1, int c2, float t) {
        int r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int r = (int) (r1 + (r2 - r1) * t);
        int g = (int) (g1 + (g2 - g1) * t);
        int b = (int) (b1 + (b2 - b1) * t);
        return (r << 16) | (g << 8) | b;
    }
}

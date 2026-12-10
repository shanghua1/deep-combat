package dev.momo.fieldkit.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.GearItem;
import dev.momo.fieldkit.CarryRules;
import dev.momo.fieldkit.CarryState;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@Mod(value = FieldKit.ID, dist = Dist.CLIENT)
public final class FieldClient {
    public static final KeyMapping KEY_OPEN_LOADOUT = new KeyMapping(
        "key.fieldkit.open_loadout", GLFW.GLFW_KEY_TAB, "key.categories.fieldkit"
    );
    public static final KeyMapping KEY_QUICK_MED = new KeyMapping(
        "key.fieldkit.quick_heal", GLFW.GLFW_KEY_E, "key.categories.fieldkit"
    );

    private static final ModConfigSpec.Builder OPTIONS = new ModConfigSpec.Builder();
    static final ModConfigSpec.BooleanValue SMOOTH_BARS = OPTIONS.comment("Smooth inventory status-gauge changes.").define("smoothStatusBars", true);
    static final ModConfigSpec.BooleanValue ENABLE_ACOUSTICS = OPTIONS.comment("Enable Deep Combat tactical headset EQ, metric hearing range, blast compressor, and voxel spatial audio.").define("enableTacticalAcoustics", true);
    static final ModConfigSpec.BooleanValue AUTO_HRTF = OPTIONS.comment("Automatically enable OpenAL Soft binaural HRTF when wearing a tactical headset.").define("autoEnableHrtf", true);
    static final ModConfigSpec.BooleanValue PORTAL_DIFFRACTION = OPTIONS.comment("Enable Rainbow Six-style voxel doorway/corridor portal sound diffraction (auto-yields to Sound Physics Remastered if installed).").define("enablePortalDiffraction", true);
    static final ModConfigSpec.BooleanValue MIGRATED_FPS_KEYBINDS = OPTIONS.comment("Internal one-time flag: migrates TaCZ Interact key from legacy default O to F and unbinds disabled vanilla offhand swap (F) once without overriding user rebinds.").define("migratedFpsKeybinds", false);
    private static final ModConfigSpec CLIENT_SPEC = OPTIONS.build();
    private static boolean keybindMigrationChecked = false;
    public FieldClient(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, CLIENT_SPEC);
        bus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Loading e) -> syncAcousticConfig());
        bus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Reloading e) -> syncAcousticConfig());
        bus.addListener(EquipmentItemRenderer::register);
        bus.addListener(this::screens);
        bus.addListener(this::layers);
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
            event.registerBlockEntityRenderer(FieldKit.WORKBENCH_ENTITY.get(), context -> new WorkbenchRenderer()));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
            event.registerBlockEntityRenderer(FieldKit.JUNK_ENTITY.get(), context -> new JunkBoxRenderer()));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
            event.registerBlockEntityRenderer(FieldKit.DISPLAY_PROP_ENTITY.get(), context -> new DisplayPropRenderer()));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
            event.registerEntityRenderer(FieldKit.TACTICAL_NPC.get(), TacticalNpcRenderer::new));
        bus.addListener(this::tooltips);
        bus.addListener((RegisterKeyMappingsEvent event) -> {
            event.register(KEY_OPEN_LOADOUT);
            event.register(KEY_QUICK_MED);
        });
        NeoForge.EVENT_BUS.addListener(this::movement);
        NeoForge.EVENT_BUS.addListener(this::goldHotbar);
        NeoForge.EVENT_BUS.addListener(this::suppressTabList);
        NeoForge.EVENT_BUS.addListener(this::itemWeight);
        NeoForge.EVENT_BUS.addListener(this::openInventory);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
            Minecraft mc = Minecraft.getInstance();
            applyOneTimeFpsKeybindMigration(mc);
            QuickMedicalClient.tickInput(mc);
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> QuickMedicalClient.reset());
        NeoForge.EVENT_BUS.addListener(dev.momo.fieldkit.client.acoustics.AcousticCommands::register);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,
            (net.neoforged.neoforge.client.event.RenderHandEvent event) -> {
                if (Minecraft.getInstance().screen instanceof TacticalRefitScreen) event.setCanceled(true);
            });
    }
    private static void syncAcousticConfig() {
        dev.momo.fieldkit.client.acoustics.DynamicAcousticEngine.configure(
            ENABLE_ACOUSTICS.get(), AUTO_HRTF.get(), PORTAL_DIFFRACTION.get()
        );
    }

    /** One-time upgrade for existing options.txt: moves TaCZ Interact from legacy O -> F and clears removed F offhand conflict. */
    private static void applyOneTimeFpsKeybindMigration(Minecraft mc) {
        if (keybindMigrationChecked || !CLIENT_SPEC.isLoaded() || mc.options == null) return;
        keybindMigrationChecked = true;
        if (MIGRATED_FPS_KEYBINDS.get()) return;
        boolean changed = false;
        var interact = com.tacz.guns.client.input.InteractKey.INTERACT_KEY;
        if (interact.getKey().getType() == InputConstants.Type.KEYSYM && interact.getKey().getValue() == GLFW.GLFW_KEY_O) {
            interact.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_F));
            changed = true;
        }
        var swap = mc.options.keySwapOffhand;
        if (swap.getKey().getType() == InputConstants.Type.KEYSYM && swap.getKey().getValue() == GLFW.GLFW_KEY_F) {
            swap.setKey(InputConstants.UNKNOWN);
            changed = true;
        }
        if (changed) {
            KeyMapping.resetMapping();
            mc.options.save();
        }
        MIGRATED_FPS_KEYBINDS.set(true);
        MIGRATED_FPS_KEYBINDS.save();
    }

    private void screens(RegisterMenuScreensEvent event) {
        event.register(FieldKit.MENU.get(), FieldScreen::new);
        event.register(FieldKit.ARMOR_REFIT.get(), ArmorRefitScreen::new);
        event.register(FieldKit.JUNK_MENU.get(), GroundGearScreen::new);
        event.register(FieldKit.GROUND_RIG.get(), GroundGearScreen::new);
        event.register(FieldKit.GROUND_PACK.get(), GroundGearScreen::new);
        event.register(FieldKit.GROUND_VARIANT.get(), GroundGearScreen::new);
    }
    private void layers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new TacticalArmorLayer<>(renderer));
                renderer.addLayer(new WornGearLayer(renderer));
            }
        }
    }
    private void tooltips(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(GearItem.Details.class, GearTooltip::new);
    }
    private void goldHotbar(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Post event) {
        if (!event.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.HOTBAR)) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator() || mc.options.hideGui || !(mc.getCameraEntity() instanceof net.minecraft.world.entity.player.Player)) return;
        var g = event.getGuiGraphics();
        int[] slots = dev.momo.fieldkit.menu.GearGrid.activeHotbarSlots(mc.player.getInventory());
        int golden = dev.momo.fieldkit.menu.GearGrid.GOLDEN_SLOTS;
        int barLeft = g.guiWidth() / 2 - (slots.length * 20 + 2) / 2 + 1;
        int y = g.guiHeight() - 22;
        for (int v = 0; v < slots.length; v++) {
            if (slots[v] >= golden) continue;
            int left = barLeft + 20 * v;
            g.fill(left+2,y+2,left+6,y+3,0xffffd37a);
            g.fill(left+2,y+3,left+3,y+6,0xffbc904b);
            g.fill(left+14,y+18,left+18,y+19,0xffbc904b);
        }
    }
    private void movement(MovementInputUpdateEvent event) {
        var player = event.getEntity();
        if (!player.isSpectator() && !player.getAbilities().flying && player.getData(FieldKit.CARRY).full()) {
            var input = event.getInput();
            input.leftImpulse = input.forwardImpulse = 0;
            input.up = input.down = input.left = input.right = input.jumping = false;
        }
        if (event.getEntity().onGround() && CarryState.movementTier(event.getEntity()) == CarryState.Tier.RED) event.getInput().jumping = false;
    }
    private void itemWeight(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || stack.getItem() instanceof GearItem) return;
        var item = stack.getItem();
        if (item instanceof dev.momo.fieldkit.armor.TacticalArmor armor && armor.wornSpeed() != 0)
            event.getToolTip().add(Component.translatable("status.fieldkit.gear_speed", CarryState.percent(armor.wornSpeed())).withColor(0xd8a86a));
        if (item instanceof dev.momo.fieldkit.RationItem ration)
            event.getToolTip().add(Component.translatable("tooltip.fieldkit.ration_food", ration.nutrition()).withColor(0xdfbe72));
        var quality = dev.momo.fieldkit.ItemProfile.quality(stack);
        if (quality != null) event.getToolTip().add(quality.label());
        int unit = CarryRules.unitGrams(stack), total = CarryRules.mass(stack);
        var line = stack.getCount() > 1 || total != unit
            ? Component.translatable("tooltip.fieldkit.unit_total", CarryState.kg(unit), CarryState.kg(total))
            : Component.translatable("tooltip.fieldkit.total", CarryState.kg(total));
        event.getToolTip().add(line.withColor(0xb8ac94));
        var size = dev.momo.fieldkit.ItemProfile.size(stack);
        if (size != GearItem.Footprint.SINGLE)
            event.getToolTip().add(Component.translatable("tooltip.fieldkit.footprint", size.columns(), size.rows()).withColor(0x8e9b93));
        if (dev.momo.fieldkit.ground.DisplayPropBlockEntity.isDisplayable(stack)) {
            String hintKey = item instanceof dev.momo.fieldkit.armor.PlateItem
                ? "tooltip.fieldkit.placeable_plate"
                : "tooltip.fieldkit.placeable_prop";
            event.getToolTip().add(Component.translatable(hintKey).withColor(0x88b89b));
        }
        String descKey = descriptionKey(item);
        var font = Minecraft.getInstance().font;
        if (descKey != null && font != null) {
            for (var wrapped : font.getSplitter().splitLines(Component.translatable(descKey), 180, net.minecraft.network.chat.Style.EMPTY))
                event.getToolTip().add(Component.literal(wrapped.getString()).withColor(0x9a9f98));
        }
    }
    private static String descriptionKey(net.minecraft.world.item.Item item) {
        if (item instanceof dev.momo.fieldkit.armor.HeadsetItem headset) return headset.descriptionKey();
        if (item instanceof dev.momo.fieldkit.armor.TacticalArmor armor) return armor.descriptionKey();
        if (item instanceof dev.momo.fieldkit.storage.JunkBox.Item box)
            return ((dev.momo.fieldkit.storage.JunkBox) box.getBlock()).skin.equals("silver_alu")
                ? "description.fieldkit.junk_box_silver_alu" : "description.fieldkit.junk_box_luxury";
        if (item instanceof dev.momo.fieldkit.armor.PlateItem
                || item instanceof dev.momo.fieldkit.medical.MedicalItem
                || item instanceof dev.momo.fieldkit.SupplyItem
                || item instanceof dev.momo.fieldkit.RationItem
                || item instanceof dev.momo.fieldkit.dogtag.DogTagItem
                || item instanceof dev.momo.fieldkit.armor.WorkbenchBlock.Item) {
            var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
            if (key != null && FieldKit.ID.equals(key.getNamespace()))
                return "description.fieldkit." + key.getPath();
        }
        return null;
    }

    private void suppressTabList(RenderGuiLayerEvent.Pre event) {
        if (!event.getName().equals(VanillaGuiLayers.TAB_LIST)) return;
        if (!KEY_OPEN_LOADOUT.isUnbound()
            && KEY_OPEN_LOADOUT.getKey().getType() == InputConstants.Type.KEYSYM
            && KEY_OPEN_LOADOUT.getKey().getValue() == GLFW.GLFW_KEY_TAB
            && !Screen.hasAltDown()) {
            event.setCanceled(true);
        }
    }

    private void openInventory(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof InventoryScreen || event.getNewScreen() instanceof CreativeModeInventoryScreen)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator() || Screen.hasShiftDown() || mc.player.containerMenu != mc.player.inventoryMenu) return;
        event.setCanceled(true);
        PacketDistributor.sendToServer(FieldKit.Open.INSTANCE);
    }
}

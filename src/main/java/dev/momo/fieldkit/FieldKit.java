package dev.momo.fieldkit;

import dev.momo.fieldkit.layout.LoadoutLayout;
import dev.momo.fieldkit.armor.*;
import dev.momo.fieldkit.storage.JunkBox;
import dev.momo.fieldkit.medical.MedicalItem;
import dev.momo.fieldkit.medical.MedicalActions;
import net.neoforged.neoforge.registries.DeferredItem;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.EventPriority;
import dev.momo.fieldkit.menu.FieldMenu;
import dev.momo.fieldkit.ground.DisplayPropBlock;
import dev.momo.fieldkit.ground.DisplayPropBlockEntity;
import dev.momo.fieldkit.ground.DisplayPropPlacement;
import dev.momo.fieldkit.ground.GearBlock;
import dev.momo.fieldkit.ground.GearBlockEntity;
import dev.momo.fieldkit.ground.GroundGearMenu;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@Mod(FieldKit.ID)
public final class FieldKit {
    public static final String ID = "fieldkit";
    public static ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath(ID, name); }
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    public static final DeferredItem<MedicalItem> IFAK = ITEMS.register("ifak_medkit", () -> new MedicalItem(null));
    public static final DeferredItem<MedicalItem> PILLS = ITEMS.register("painkillers", () -> new MedicalItem(dev.momo.fieldkit.medical.Medicine.PAINKILLERS));
    public static final java.util.List<DeferredItem<MedicalItem>> MEDICINES = java.util.Arrays.stream(dev.momo.fieldkit.medical.Medicine.values())
        .map(m -> m == dev.momo.fieldkit.medical.Medicine.PAINKILLERS ? PILLS : ITEMS.register(m.id, () -> new MedicalItem(m))).toList();
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister<AttachmentType<?>> DATA = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ID);
    public static final Supplier<AttachmentType<Integer>> MEDICAL_XP = DATA.register("medical_experience",
        () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).copyOnDeath().sync((holder, recipient) -> holder == recipient, ByteBufCodecs.VAR_INT).build());
    public static final Supplier<AttachmentType<net.minecraft.nbt.CompoundTag>> SKILLS = DATA.register("skills",
        () -> AttachmentType.builder(() -> new net.minecraft.nbt.CompoundTag()).serialize(net.minecraft.nbt.CompoundTag.CODEC)
            .copyOnDeath().sync((holder, recipient) -> holder == recipient, ByteBufCodecs.COMPOUND_TAG).build());
    public static final Supplier<AttachmentType<net.minecraft.nbt.CompoundTag>> TRAINING_REMAINDERS = DATA.register("training_remainders",
        () -> AttachmentType.builder(() -> new net.minecraft.nbt.CompoundTag()).serialize(net.minecraft.nbt.CompoundTag.CODEC).copyOnDeath().build());
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<net.minecraft.world.entity.EntityType<?>> MOB_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    public static final Supplier<net.minecraft.world.entity.EntityType<dev.momo.fieldkit.ai.TacticalNpcEntity>> TACTICAL_NPC =
        MOB_TYPES.register("tactical_npc", () -> net.minecraft.world.entity.EntityType.Builder
            .of(dev.momo.fieldkit.ai.TacticalNpcEntity::new, net.minecraft.world.entity.MobCategory.MISC)
            .sized(0.6f, 1.8f)
            .clientTrackingRange(10)
            .build("tactical_npc"));
    private static final java.util.List<net.neoforged.neoforge.registries.DeferredBlock<JunkBox>> JUNK_BOXES =
        java.util.List.of("silver_alu", "luxury_quilted_black", "luxury_monogram_cognac", "luxury_ivory_gold").stream()
            .map(skin -> BLOCKS.register("junk_box_" + skin, () -> new JunkBox(skin))).toList();
    private static final java.util.List<DeferredItem<JunkBox.Item>> JUNK_ITEMS = JUNK_BOXES.stream()
        .map(block -> ITEMS.register(block.getId().getPath(), () -> new JunkBox.Item(block.get()))).toList();
    public static final Supplier<BlockEntityType<JunkBox.Entity>> JUNK_ENTITY = ENTITIES.register("junk_box",
        () -> BlockEntityType.Builder.of(JunkBox.Entity::new, JUNK_BOXES.stream().map(Supplier::get)
            .toArray(net.minecraft.world.level.block.Block[]::new)).build(null));
    public static final ArmorCatalog ARMORY = ArmorCatalog.register(BLOCKS, ITEMS);
    public static final Supplier<BlockEntityType<WorkbenchBlock.Entity>> WORKBENCH_ENTITY = ENTITIES.register("deep_combat_workbench",
        () -> BlockEntityType.Builder.of(WorkbenchBlock.Entity::new, ARMORY.bench().get()).build(null));
    public static final Supplier<BlockEntityType<PlateBlock.Entity>> PLATE_ENTITY = ENTITIES.register("sapi_plate",
        () -> BlockEntityType.Builder.of(PlateBlock.Entity::new, ARMORY.plates().stream().map(Supplier::get)
            .toArray(net.minecraft.world.level.block.Block[]::new)).build(null));
    public static final Supplier<GearBlock> RIG_BLOCK = BLOCKS.register("basic_rig", () -> new GearBlock(GearItem.Mount.RIG));
    public static final Supplier<GearBlock> PACK_BLOCK = BLOCKS.register("field_pack", () -> new GearBlock(GearItem.Mount.BACKPACK));
    public static final java.util.List<GearCatalog.Variant> VARIANTS = GearCatalog.register(BLOCKS,ITEMS);
    public static final Supplier<BlockEntityType<GearBlockEntity>> GEAR_ENTITY = ENTITIES.register("ground_gear",
        () -> BlockEntityType.Builder.of(GearBlockEntity::new, java.util.stream.Stream.concat(
            java.util.stream.Stream.of(RIG_BLOCK.get(), PACK_BLOCK.get()),VARIANTS.stream().map(v->v.block().get()))
            .toArray(net.minecraft.world.level.block.Block[]::new)).build(null));
    public static final Supplier<DisplayPropBlock> DISPLAY_PROP_BLOCK = BLOCKS.register("display_prop", () -> new DisplayPropBlock());
    public static final Supplier<BlockEntityType<DisplayPropBlockEntity>> DISPLAY_PROP_ENTITY = ENTITIES.register("display_prop",
        () -> BlockEntityType.Builder.of(DisplayPropBlockEntity::new, DISPLAY_PROP_BLOCK.get()).build(null));
    public static final Supplier<GearItem> RIG = ITEMS.register("basic_rig", () ->
        new GearItem(RIG_BLOCK.get(), GearItem.Mount.RIG, LoadoutLayout.BASIC_RIG, new GearItem.Footprint(2, 3), GearQuality.GREEN, 600, -2));
    public static final Supplier<GearItem> BAG = ITEMS.register("field_pack", () ->
        new GearItem(PACK_BLOCK.get(), GearItem.Mount.BACKPACK, LoadoutLayout.FIELD_PACK, new GearItem.Footprint(3, 3), GearQuality.BLUE, 1100, -3));
    public static final DeferredItem<SupplyItem> FX_SUPPLY = ITEMS.register("fx_supply_pack", () -> new SupplyItem(GearQuality.BLUE, 850));
    public static final DeferredItem<SupplyItem> AS_SUPPLY = ITEMS.register("as_supply_pack", () -> new SupplyItem(GearQuality.PURPLE, 1350));
    public static final DeferredItem<RationItem> CANNED_BEEF = ITEMS.register("canned_beef", () -> new RationItem("canned_beef", 50, 0.0f, GearQuality.GREEN, 340));
    public static final DeferredItem<dev.momo.fieldkit.dogtag.DogTagItem> DOG_TAG = ITEMS.register("dog_tag", dev.momo.fieldkit.dogtag.DogTagItem::new);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
    public static final Supplier<DataComponentType<dev.momo.fieldkit.dogtag.DogTagData>> DOG_TAG_DATA = COMPONENTS.registerComponentType("dog_tag_data",
        builder -> builder.persistent(dev.momo.fieldkit.dogtag.DogTagData.CODEC)
            .networkSynchronized(dev.momo.fieldkit.dogtag.DogTagData.STREAM_CODEC));
    public static final Supplier<DataComponentType<Integer>> WEIGHT_GRAMS = COMPONENTS.registerComponentType("weight_grams",
        builder -> builder.persistent(Codec.intRange(0, Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<DataComponentType<Boolean>> ROTATED = COMPONENTS.registerComponentType("rotated",
        builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final Supplier<DataComponentType<net.minecraft.world.item.component.ItemContainerContents>> ARMOR_ATTACHMENTS =
        COMPONENTS.registerComponentType("armor_attachments", builder -> builder
            .persistent(net.minecraft.world.item.component.ItemContainerContents.CODEC)
            .networkSynchronized(net.minecraft.world.item.component.ItemContainerContents.STREAM_CODEC));
    public static final Supplier<MenuType<ArmorRefitMenu>> ARMOR_REFIT = MENUS.register("armor_refit",
        () -> new MenuType<>((id, inv) -> new ArmorRefitMenu(id, inv, null), FeatureFlags.DEFAULT_FLAGS));
    public static final Supplier<MenuType<FieldMenu>> MENU = MENUS.register("loadout", () -> new MenuType<>(FieldMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final Supplier<AttachmentType<ItemStackHandler>> EQUIPMENT = DATA.register("equipment",
        () -> AttachmentType.serializable(() -> new ItemStackHandler(2)).copyOnDeath().build());
    public static final Supplier<AttachmentType<ItemStackHandler>> DOGTAG = DATA.register("dogtag",
        () -> AttachmentType.serializable(() -> new ItemStackHandler(1)).copyOnDeath().build());
    public static final Supplier<AttachmentType<String>> PLAYER_FACTION = DATA.register("player_faction",
        () -> AttachmentType.builder(() -> dev.momo.fieldkit.ai.AiFaction.AS_DEFENSE.id)
            .serialize(Codec.STRING).copyOnDeath()
            .sync((holder, recipient) -> holder == recipient, ByteBufCodecs.STRING_UTF8).build());

    public static final Supplier<MenuType<GroundGearMenu>> JUNK_MENU = MENUS.register("junk_box",
        () -> new MenuType<>(GroundGearMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final Supplier<MenuType<GroundGearMenu>> GROUND_RIG = MENUS.register("ground_rig",
        () -> new MenuType<>((id, inv) -> new GroundGearMenu(id, inv, RIG.get()), FeatureFlags.DEFAULT_FLAGS));
    public static final Supplier<MenuType<GroundGearMenu>> GROUND_PACK = MENUS.register("ground_pack",
        () -> new MenuType<>((id, inv) -> new GroundGearMenu(id, inv, BAG.get()), FeatureFlags.DEFAULT_FLAGS));
    public static final Supplier<MenuType<GroundGearMenu>> GROUND_VARIANT = MENUS.register("ground_variant",
        () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create((id,inv,buf)->new GroundGearMenu(id,inv,
            (GearItem)net.minecraft.core.registries.BuiltInRegistries.ITEM.get(buf.readResourceLocation()))));
    public static final Supplier<AttachmentType<CarryState>> CARRY = DATA.register("carry",
        () -> AttachmentType.builder(() -> CarryState.EMPTY).sync(CarryState.CODEC).build());

    public static final Supplier<CreativeModeTab> CREATIVE_TAB = TABS.register("deep_combat", () ->
        CreativeModeTab.builder().title(Component.translatable("itemGroup.fieldkit.deep_combat"))
            .icon(() -> BAG.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                var entries = new java.util.LinkedHashSet<net.minecraft.world.item.Item>();
                entries.add(RIG.get());
                entries.add(BAG.get());
                VARIANTS.forEach(v -> entries.add(v.item().get()));
                ARMORY.items().forEach(item -> entries.add(item.get()));
                JUNK_ITEMS.forEach(item -> entries.add(item.get()));
                ITEMS.getEntries().forEach(item -> entries.add(item.get()));
                entries.forEach(output::accept);
            }).build());

    public FieldKit(IEventBus bus, ModContainer container) {
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            com.tacz.guns.api.item.gun.GunItemManager.registerGunItem("fieldkit_ifak_medkit", IFAK);
            MEDICINES.forEach(item -> com.tacz.guns.api.item.gun.GunItemManager.registerGunItem("fieldkit_"+item.getId().getPath(),item));
            com.tacz.guns.api.item.gun.GunItemManager.registerGunItem("fieldkit_canned_beef", CANNED_BEEF);
        }));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                MedicalActions.tick(p);
                RationActions.tick(p);
                dev.momo.fieldkit.skill.Training.tick(p);
                dev.momo.fieldkit.ai.AcousticStimulusBus.tickPlayerNoise(p);
            }
        });
        NeoForge.EVENT_BUS.addListener(dev.momo.fieldkit.ai.AcousticStimulusBus::onGunFire);
        NeoForge.EVENT_BUS.addListener(dev.momo.fieldkit.ai.AiCommands::register);
        NeoForge.EVENT_BUS.addListener(dev.momo.fieldkit.dogtag.DogTagEvents::registerCommands);
        NeoForge.EVENT_BUS.addListener(dev.momo.fieldkit.dogtag.DogTagEvents::onLivingDeath);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppingEvent e) ->
            dev.momo.fieldkit.ai.SquadBlackboard.clearAll());
        bus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e) ->
            e.put(TACTICAL_NPC.get(), dev.momo.fieldkit.ai.TacticalNpcEntity.createAttributes().build()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player) {
                dev.momo.fieldkit.skill.Training.applyAttributes(player);
                dev.momo.fieldkit.dogtag.DogTagEvents.ensurePersonalTag(player);
                var tag = player.getPersistentData();
                if (!tag.getBoolean("fieldkit_food_100")) {
                    int oldFood = player.getFoodData().getFoodLevel();
                    if (oldFood <= 20) {
                        player.getFoodData().setFoodLevel(Math.min(PlayerVitals.MAX_FOOD, Math.max(0, oldFood * 5)));
                    }
                    player.getFoodData().setSaturation(0.0F);
                    tag.putBoolean("fieldkit_food_100", true);
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) { MedicalActions.logout(p); RationActions.logout(p); }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, DisplayPropPlacement::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(MedicalActions::atBench);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, TaczPlateProtection::recordHit);
        NeoForge.EVENT_BUS.addListener(dev.momo.fieldkit.skill.Training::medicalItemFinished);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player) {
                dev.momo.fieldkit.skill.Training.applyAttributes(player);
                dev.momo.fieldkit.dogtag.DogTagEvents.ensurePersonalTag(player);
                if (!e.isEndConquered()) {
                    player.setHealth(player.getMaxHealth());
                    player.getFoodData().setFoodLevel(PlayerVitals.MAX_FOOD);
                    player.getFoodData().setSaturation(0.0F);
                }
                player.getPersistentData().putBoolean("fieldkit_food_100", true);
            }
        });
        BLOCKS.register(bus);
        COMPONENTS.register(bus);
        bus.addListener(EventPriority.LOWEST, CarryRules::defaultWeights);
        bus.addListener((net.neoforged.neoforge.event.ModifyDefaultComponentsEvent event) -> {
            // TaCZ only creates its Lua NBT accessor for stacks with CUSTOM_DATA.
            var key=net.minecraft.core.component.DataComponents.CUSTOM_DATA;
            event.modify(IFAK.get(),components->components.set(key,net.minecraft.world.item.component.CustomData.EMPTY));
            MEDICINES.forEach(item -> event.modify(item.get(),components->components.set(key,net.minecraft.world.item.component.CustomData.EMPTY)));
            event.modify(CANNED_BEEF.get(),components->components.set(key,net.minecraft.world.item.component.CustomData.EMPTY));
        });
        ENTITIES.register(bus);
        MOB_TYPES.register(bus);
        container.registerConfig(ModConfig.Type.SERVER, CarryRules.CONFIG);
        NeoForge.EVENT_BUS.addListener(CarryRules::tick);
        NeoForge.EVENT_BUS.addListener(SupplyLoot::onLootTableLoad);
        NeoForge.EVENT_BUS.addListener(TacticalArmor::anvilRepair);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, dev.momo.fieldkit.skill.Training::stat);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, FieldKit::swapHands);
        ITEMS.register(bus);
        MENUS.register(bus);
        DATA.register(bus);
        TABS.register(bus);
        bus.addListener(this::network);
        NeoForge.EVENT_BUS.addListener(this::dropGear);
    }
    private static void swapHands(net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent.Hands event) {
        // Offhand slot removed for pure FPS workflow
        if (event.getEntity() instanceof ServerPlayer) event.setCanceled(true);
    }
    public record SyncRig(ItemStack rig, ItemStack backpack) implements CustomPacketPayload {
        public static final Type<SyncRig> TYPE = new Type<>(id("sync_rig"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncRig> CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, SyncRig::rig,
            ItemStack.OPTIONAL_STREAM_CODEC, SyncRig::backpack,
            SyncRig::new);
        @Override public Type<SyncRig> type() { return TYPE; }
    }
    public record Open() implements CustomPacketPayload {
        public static final Open INSTANCE = new Open();
        public static final Type<Open> TYPE = new Type<>(id("open"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.unit(INSTANCE);
        @Override public Type<Open> type() { return TYPE; }
    }
    public record OpenArmorRefit() implements CustomPacketPayload {
        public static final OpenArmorRefit INSTANCE = new OpenArmorRefit();
        public static final Type<OpenArmorRefit> TYPE = new Type<>(id("open_armor_refit"));
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenArmorRefit> CODEC = StreamCodec.unit(INSTANCE);
        @Override public Type<OpenArmorRefit> type() { return TYPE; }
    }
    private void network(RegisterPayloadHandlersEvent event) {
        event.registrar("3").playToServer(OpenArmorRefit.TYPE, OpenArmorRefit.CODEC, (packet, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) ArmorRefit.open(player, null);
        });
        event.registrar("3").playToServer(dev.momo.fieldkit.menu.CreativeCursor.TYPE,dev.momo.fieldkit.menu.CreativeCursor.CODEC,(packet,ctx)->{
            if(ctx.player() instanceof ServerPlayer player) packet.apply(player);
        });
        event.registrar("3").playToServer(MedicalActions.Command.TYPE,MedicalActions.Command.CODEC,(message,ctx)->{
            if(ctx.player() instanceof ServerPlayer player) MedicalActions.command(player,message);
        });
        event.registrar("3").playToServer(MedicalActions.QuickUse.TYPE, MedicalActions.QuickUse.CODEC, (message, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) MedicalActions.quickUse(player, message);
        });
        event.registrar("3").playToServer(RationActions.Start.TYPE, RationActions.Start.CODEC, (message, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) RationActions.start(player);
        });
        event.registrar("3").playToServer(DisplayPropPlacement.PlacePacket.TYPE, DisplayPropPlacement.PlacePacket.CODEC, (message, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) DisplayPropPlacement.handlePacket(player, message);
        });
        event.registrar("3").playToServer(RefitInventoryPool.RefitGunPacket.TYPE, RefitInventoryPool.RefitGunPacket.CODEC, (message, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) RefitInventoryPool.handleRefitGun(player, message);
        });
        event.registrar("3").playToClient(SyncRig.TYPE, SyncRig.CODEC, (msg, ctx) -> {
            dev.momo.fieldkit.client.QuickMedicalClient.setSyncedGear(msg.rig(), msg.backpack());
        });
        event.registrar("3").playToClient(dev.momo.fieldkit.menu.GearWindows.Update.TYPE, dev.momo.fieldkit.menu.GearWindows.Update.CODEC, (msg, ctx) -> {
            if (ctx.player().containerMenu instanceof dev.momo.fieldkit.menu.GearMenu menu && menu.containerId == msg.menu())
                menu.windows().receive(msg);
        });
        event.registrar("3").playToServer(Open.TYPE, Open.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()
                    && player.containerMenu == player.inventoryMenu) {
                openFieldMenu(player);
            }
        });
    }
    public static boolean openFieldMenu(ServerPlayer player) {
        return player.openMenu(new SimpleMenuProvider((id, inv, owner) -> new FieldMenu(id, inv),
            Component.translatable("screen.fieldkit.loadout"))).isPresent();
    }
    private void dropGear(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MedicalActions.logout(player); // Restore any stashed weapon before drops are gathered
        RationActions.logout(player);
        if (player.getServer().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        ItemStackHandler equipment = player.getData(EQUIPMENT);
        for (int i = 0; i < equipment.getSlots(); i++) {
            ItemStack stack = equipment.extractItem(i, 1, false);
            if (stack.isEmpty()) continue;
            ItemEntity drop = new ItemEntity(player.level(), player.getX(), player.getY() + 0.4, player.getZ(), stack);
            drop.setDefaultPickUpDelay();
            event.getDrops().add(drop);
        }
    }
}

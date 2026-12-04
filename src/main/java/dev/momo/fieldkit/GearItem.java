package dev.momo.fieldkit;

import dev.momo.fieldkit.layout.SlotGroup;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

public final class GearItem extends BlockItem implements GearStorage {
    public record Details(GearItem gear, int shellGrams, int totalGrams, Footprint outerSize) implements TooltipComponent {
        public Details(GearItem gear,int shellGrams,int totalGrams) { this(gear,shellGrams,totalGrams,gear.footprint()); }
    }
    public enum Mount { RIG, BACKPACK }
    public record Footprint(int columns, int rows) {
        public static final Footprint SINGLE = new Footprint(1, 1);
        public Footprint {
            if (rows < 1 || columns < 1) throw new IllegalArgumentException("Empty footprint");
        }
    }
    private final Mount mount;
    private final GearCatalog.Family family;
    private final GearQuality quality;
    private final Footprint footprint;
    private final Footprint turned;
    private final int emptyGrams, speedPercent;
    private final List<SlotGroup> compartments;
    private final int height, width, capacity;

    /** Compatibility for equipment registered before outer footprints were supported. */
    public GearItem(Block block, Mount mount, List<SlotGroup> compartments, GearQuality quality, int emptyGrams, int speedPercent) {
        this(block, mount, compartments, Footprint.SINGLE, quality, emptyGrams, speedPercent);
    }
    public GearItem(Block block, Mount mount, List<SlotGroup> compartments, Footprint footprint, GearQuality quality, int emptyGrams, int speedPercent) {
        this(block,mount,compartments,footprint,quality,emptyGrams,speedPercent,null);
    }
    public GearItem(Block block,GearCatalog.Family family) {
        this(block,family.mount(),family.groups(),family.footprint(),family.quality(),family.emptyGrams(),family.speedPercent(),family);
    }
    private GearItem(Block block, Mount mount,List<SlotGroup> compartments,Footprint footprint,GearQuality quality,int emptyGrams,int speedPercent,GearCatalog.Family family) {
        super(block, new Item.Properties().stacksTo(1));
        this.family=family;
        this.mount = mount;
        this.quality = quality;
        this.footprint = footprint;
        this.turned = footprint.rows() == footprint.columns() ? footprint : new Footprint(footprint.rows(), footprint.columns());
        this.emptyGrams = emptyGrams;
        this.speedPercent = speedPercent;
        this.compartments = List.copyOf(compartments);
        this.capacity = compartments.stream().mapToInt(group -> group.shape().cells().size()).sum();
        this.width = compartments.stream().flatMapToInt(group -> group.shape().cells().stream()
            .mapToInt(cell -> group.left(cell) + group.pitch())).max().orElse(0);
        this.height = compartments.stream().flatMapToInt(group -> group.shape().cells().stream()
            .mapToInt(cell -> group.top(cell) + group.pitch())).max().orElse(0);
    }
    public float wornModelScale() {
        return family!=null && family.key().equals("as_medical_rig") ? 1.08F : 1F;
    }
    public int capacity() { return capacity; }
    public Footprint footprint() { return footprint; }
    public static boolean rotated(ItemStack stack) { return stack.getOrDefault(FieldKit.ROTATED.get(), false); }
    public Footprint footprint(ItemStack stack) { return rotated(stack) ? turned : footprint; }
    public static void turn(ItemStack stack) {
        if (rotated(stack)) stack.remove(FieldKit.ROTATED.get()); else stack.set(FieldKit.ROTATED.get(), true);
    }
    @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        return dev.momo.fieldkit.GearStorage.openHeld(level,player,hand);
    }
    @Override public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        var player=context.getPlayer();
        if (player!=null && !player.isSecondaryUseActive()) return use(context.getLevel(),player,context.getHand()).getResult();
        return super.useOn(context);
    }
    @Override public net.minecraft.world.InteractionResult place(net.minecraft.world.item.context.BlockPlaceContext context) {
        var player = context.getPlayer();
        if (player != null && context.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) {
            var inventory = player.getInventory();
            if (!dev.momo.fieldkit.menu.GearGrid.canUseMainHand(inventory, context.getItemInHand())) {
                if (!player.level().isClientSide) player.displayClientMessage(Component.translatable("gear.fieldkit.use_offhand"), true);
                return net.minecraft.world.InteractionResult.PASS;
            }
        }
        return super.place(context);
    }
    public int gridWidth() { return width; }
    public int defaultGrams() { return emptyGrams; }
    public int speedPercent() { return speedPercent; }
    public GearQuality quality() { return quality; }
    public boolean pendingWeight() { return emptyGrams == 0; }
    public String descriptionKey() {
        return family==null ? (mount==Mount.RIG ? "tooltip.fieldkit.rig_desc":"tooltip.fieldkit.pack_desc") : "description.fieldkit."+family.key();
    }
    public int layoutX() { return gridWidth()>90 ? 149 : 207; }
    public int layoutY() { return mount==Mount.RIG ? 18 : gridWidth()>90 ? 239 : 167; }
    @Override public Component getName(ItemStack stack) {
        if (family!=null) return Component.empty().append(Component.literal(family.prefix()).withStyle(ChatFormatting.WHITE))
            .append(Component.translatable("gear.fieldkit."+family.key()).withColor(quality.text));
        return Component.empty().append(Component.literal("FX").withStyle(ChatFormatting.WHITE))
            .append(Component.translatable(mount == Mount.RIG ? "gear.fieldkit.rig" : "gear.fieldkit.pack").withColor(quality.text));
    }
    @Override public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.of(new Details(this, CarryRules.unitGrams(stack), CarryRules.mass(stack), footprint(stack)));
    }
    public Mount mount() { return mount; }
    public List<SlotGroup> compartments() { return compartments; }
    public int gridHeight() { return height; }
}

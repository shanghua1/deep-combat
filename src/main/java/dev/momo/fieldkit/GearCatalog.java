package dev.momo.fieldkit;

import dev.momo.fieldkit.ground.GearBlock;
import dev.momo.fieldkit.layout.GridShape;
import dev.momo.fieldkit.layout.LoadoutLayout;
import dev.momo.fieldkit.layout.SlotFrame;
import dev.momo.fieldkit.layout.SlotGroup;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Each finish is a registry item and block; members of a family share their compartment layout. */
public final class GearCatalog {
    public record Family(String key, String prefix, GearItem.Mount mount, GearQuality quality,
                         int emptyGrams, int speedPercent, GearItem.Footprint footprint, List<SlotGroup> groups) {}
    public record Variant(Supplier<GearBlock> block, Supplier<GearItem> item) {}
    private static SlotGroup rect(int x,int y,int columns,int rows) {
        return LoadoutLayout.group(x,y,new GridShape(Collections.nCopies(rows,"#".repeat(columns)).toArray(String[]::new)),SlotFrame.VANILLA);
    }
    private static Family family(String key,String prefix,GearItem.Mount mount,GearQuality quality,int emptyGrams,int speedPercent,int width,int height,SlotGroup... groups) {
        return new Family(key,prefix,mount,quality,emptyGrams,speedPercent,new GearItem.Footprint(width,height),List.of(groups));
    }
    static List<Variant> register(DeferredRegister.Blocks blocks,DeferredRegister.Items items) {
        var result=new ArrayList<Variant>();
        String[] as={"","urban_gray","night_black","police_blue","snow_camo","desert_camo"};
        String[] riot={"","night_crimson","desert_sand","arctic_cobalt"};
        String[] exo={"","obsidian_gold","crimson_titan","cobalt_aegis"};
        String[] cloth={"","forest","snow","night"};
        add(result,blocks,items,family("as_medical_rig","AS",GearItem.Mount.RIG,GearQuality.GOLD,1450,-4,3,3,
            rect(0,0,1,3),rect(24,18,2,3),rect(66,0,1,3),rect(0,72,1,2),rect(24,84,2,2),rect(66,72,1,2)),as);
        add(result,blocks,items,family("as_elite_backpack","AS",GearItem.Mount.BACKPACK,GearQuality.GOLD,2400,-5,4,4,
            rect(20,0,6,7),rect(0,18,1,5),rect(130,18,1,5),rect(0,132,2,2),rect(38,132,4,2),rect(112,132,2,2)),as);
        // AS Police Tactical 3-tier rigs & backpacks
        add(result,blocks,items,family("as_bp24_backpack","AS",GearItem.Mount.BACKPACK,GearQuality.BLUE,1050,-2,3,3,
            rect(0,9,1,3),rect(22,0,4,4),rect(98,9,1,3),rect(40,78,2,1)),"");
        add(result,blocks,items,family("as_cr16_riot_rig","AS",GearItem.Mount.RIG,GearQuality.PURPLE,1150,-3,3,3,
            rect(0,0,1,2),rect(24,0,1,2),rect(48,0,1,2),rect(72,0,1,2),
            rect(0,42,1,2),rect(27,42,2,2),rect(72,42,1,2)),riot);
        add(result,blocks,items,family("as_bp36_riot_pack","AS",GearItem.Mount.BACKPACK,GearQuality.PURPLE,1650,-3,3,4,
            rect(22,0,4,1),rect(0,24,1,4),rect(22,24,4,5),rect(98,24,1,4),rect(40,120,2,2)),riot);
        add(result,blocks,items,family("as_cr22_exo_rig","AS",GearItem.Mount.RIG,GearQuality.GOLD,1350,-3,3,3,
            rect(0,0,1,2),rect(24,0,1,2),rect(48,0,1,2),rect(72,0,1,2),
            rect(0,42,1,2),rect(27,42,2,2),rect(72,42,1,2),
            rect(0,84,1,1),rect(27,84,2,2),rect(72,84,1,1)),exo);
        add(result,blocks,items,family("as_bp48_exo_pack","AS",GearItem.Mount.BACKPACK,GearQuality.GOLD,2050,-4,4,4,
            rect(31,0,4,1),rect(0,24,1,5),rect(22,24,5,6),rect(116,24,1,5),rect(49,138,2,2)),exo);
        add(result,blocks,items,family("sport_sling","",GearItem.Mount.RIG,GearQuality.GREEN,350,0,2,2,
            rect(0,0,2,2),rect(0,41,2,1)),"","flame_red","volt_grape");
        add(result,blocks,items,family("sport_backpack","",GearItem.Mount.BACKPACK,GearQuality.GREEN,650,0,3,3,
            rect(0,0,3,4)),"","crimson_street","cyber_mint");
        add(result,blocks,items,family("simple_satchel","",GearItem.Mount.RIG,GearQuality.WHITE,250,0,2,1,
            rect(0,0,2,1),rect(0,22,2,1)),cloth);
        add(result,blocks,items,family("canvas_sack","",GearItem.Mount.BACKPACK,GearQuality.WHITE,400,0,2,2,
            rect(0,0,2,3)),cloth);
        return List.copyOf(result);
    }
    private static void add(List<Variant> variants,DeferredRegister.Blocks blocks,DeferredRegister.Items items,Family family,String... colors) {
        for(String color:colors) {
            String key=family.key()+(color.isEmpty()?"":"_"+color);
            var block=blocks.register(key,()->new GearBlock(family.mount()));
            var item=items.register(key,()->new GearItem(block.get(),family));
            variants.add(new Variant(block,item));
        }
    }
    private GearCatalog(){}
}

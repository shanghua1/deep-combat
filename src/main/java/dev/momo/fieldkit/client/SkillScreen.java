package dev.momo.fieldkit.client;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import dev.momo.fieldkit.skill.Skill;
import dev.momo.fieldkit.skill.Training;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

public final class SkillScreen extends Screen {
    private static final Skill[] SKILLS = Skill.values();
    private static final int GAP = 7;
    private static final ResourceLocation BUTTON = vanilla("widget/button"), SELECTED = vanilla("widget/button_highlighted"),
        SLOT = vanilla("container/slot"), XP_TRACK = vanilla("hud/experience_bar_background"),
        XP_FILL = vanilla("hud/experience_bar_progress");
    private final ItemStack[] icons = new ItemStack[SKILLS.length];
    private int selected, firstRow, left, top, w, columns, cardWidth, visibleRows, rowHeight;
    private static ResourceLocation vanilla(String path) { return ResourceLocation.withDefaultNamespace(path); }
    public SkillScreen() {
        super(text("title"));
        for (Skill skill : SKILLS) icons[skill.ordinal()] = switch(skill) {
            case LOAD -> Items.ANVIL.getDefaultInstance();
            case SPEED -> Items.LEATHER_BOOTS.getDefaultInstance();
            case HEALTH -> Items.GLISTERING_MELON_SLICE.getDefaultInstance();
            case TENACITY -> Items.SHIELD.getDefaultInstance();
            case STRENGTH -> Items.IRON_CHESTPLATE.getDefaultInstance();
            case METABOLISM -> Items.HONEY_BOTTLE.getDefaultInstance();
            case PACK_MASTER -> Items.BUNDLE.getDefaultInstance();
            case CARE -> PotionContents.createItemStack(Items.POTION, Potions.HEALING);
        };
    }
    private static Component text(String key, Object... args) { return Component.translatable("skill.fieldkit."+key, args); }
    @Override protected void init() {
        w = Math.min(720, width-20);
        columns = w >= 336 ? 2 : 1;
        cardWidth = (w-(columns-1)*GAP)/columns;
        left = (width-w)/2;
        int totalRows = (SKILLS.length+columns-1)/columns;
        rowHeight = height < 270 ? 39 : 46;
        visibleRows = Mth.clamp((height-36)/rowHeight,1,totalRows);
        top = Math.max(6,(height-(visibleRows*rowHeight+32))/2);
        select(selected);
    }
    private void select(int i) {
        selected = Mth.clamp(i,0,SKILLS.length-1);
        int row = selected/columns;
        firstRow = Mth.clamp(firstRow,Math.max(0,row-visibleRows+1),Math.min(row,(SKILLS.length+columns-1)/columns-visibleRows));
    }
    private int hit(double x,double y) {
        int dx=(int)Math.floor(x-left), dy=(int)Math.floor(y-top-24);
        if(dx<0 || dy<0 || dx>=w || dy>=visibleRows*rowHeight || dy%rowHeight>=rowHeight-4) return -1;
        int col=dx/(cardWidth+GAP);
        int index=(dy/rowHeight+firstRow)*columns+col;
        return col<columns && dx%(cardWidth+GAP)<cardWidth && index<SKILLS.length ? index : -1;
    }
    private Component technique(int level) { return text(level>=Training.PRACTICED_LEVEL?"practiced":"novice"); }
    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        if(minecraft.player==null) return;
        renderTransparentBackground(g);
        GridPainter.panel(g,left-5,top-4,w+10,32+visibleRows*rowHeight);
        int end=left+w;

        g.drawString(font,title,left+8,top+5,0xff343434,false);
        g.drawString(font,"×",end-11,top+4,mx>=end-18 && my>=top && my<top+18?0xff926a25:0xff464646,false);
        g.fill(left,top+18,end,top+19,0xff999999);
        int hover=hit(mx,my);
        for(int i=firstRow*columns;i<Math.min(SKILLS.length,(firstRow+visibleRows)*columns);i++) {
            int x=left+(i%columns)*(cardWidth+GAP), y=top+24+(i/columns-firstRow)*rowHeight;
            card(g,SKILLS[i],x,y,i==selected,i==hover);
        }
        int totalRows=(SKILLS.length+columns-1)/columns;
        if(totalRows>visibleRows){
            int h=visibleRows*rowHeight-4, t=top+24;
            g.fill(end+2,t,end+4,t+h,0xff333731);
            g.fill(end+2,t+h*firstRow/totalRows,end+4,t+h*(firstRow+visibleRows)/totalRows,0xffb29a6c);
        }
        if(hover>=0) g.renderTooltip(font,text(SKILLS[hover].key()+".hint"),mx,my);
    }
    private void card(GuiGraphics g,Skill skill,int x,int y,boolean selected,boolean hovered) {
        int right=x+cardWidth, height=rowHeight-4;
        g.blitSprite(selected || hovered ? SELECTED : BUTTON,x,y,cardWidth,height);
        int iconBox=height-6;
        g.blitSprite(SLOT,x+3,y+3,iconBox,iconBox);
        g.pose().pushPose();
        g.pose().translate(x+5,y+5,0);
        float scale=(iconBox-4)/16f;
        g.pose().scale(scale,scale,1);
        g.renderItem(icons[skill.ordinal()],0,0);
        g.pose().popPose();
        int tx=x+iconBox+9, edge=right-6;
        int level=Training.level(minecraft.player,skill), total=Training.xp(minecraft.player,skill);
        int current=total-skill.threshold(level), goal=skill.nextCost(level);
        boolean capped=level>=skill.maxLevel();
        g.drawString(font,text(skill.key()),tx,y+4,0xffffffff,true);
        int barY=y+height/2-2, length=edge-tx;
        g.blitSprite(XP_TRACK,tx,barY,length,5);
        int filled=capped?length:(int)((long)length*current/goal);
        if(filled>0){
            g.enableScissor(tx,barY,tx+filled,barY+5);
            g.blitSprite(XP_FILL,tx,barY,length,5);
            g.disableScissor();
        }
        String label="Lv."+level+"/"+skill.maxLevel();
        Component progress=capped?text("max"):text("xp",current,goal);
        if(skill==Skill.CARE){
            String withTechnique=label+" · "+technique(level).getString();
            if(font.width(withTechnique)+font.width(progress)+4<=length)label=withTechnique;
        }
        g.drawString(font,label,tx,y+height-11,0xffffe9a8,true);
        if(edge-font.width(progress)>tx+font.width(label)+2)
            g.drawString(font,progress,edge-font.width(progress),y+height-11,0xfff2f2f2,true);
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        if(button!=0)return false;
        if(x>=left+w-20 && x<left+w+1 && y>=top-2 && y<top+19){onClose();return true;}
        int i=hit(x,y);if(i>=0){select(i);return true;}
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double h,double v) {
        if(v==0)return false;
        select(selected+(v<0?columns:-columns));return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        int step=switch(key){case GLFW.GLFW_KEY_DOWN -> columns; case GLFW.GLFW_KEY_UP -> -columns;
            case GLFW.GLFW_KEY_RIGHT -> 1; case GLFW.GLFW_KEY_LEFT -> -1; default -> 0;};
        if(step!=0){select(selected+step);return true;}
        if(minecraft.options.keyInventory.matches(key,scan)){onClose();return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public void onClose() { minecraft.popGuiLayer(); }
    @Override public boolean isPauseScreen() { return false; }
}

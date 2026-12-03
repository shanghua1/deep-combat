package dev.momo.fieldkit.client;

import dev.momo.fieldkit.FieldKit;
import dev.momo.fieldkit.skill.Skill;
import dev.momo.fieldkit.skill.Training;
import java.math.BigDecimal;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

public final class SkillScreen extends Screen {
    private static final Skill[] SKILLS = Skill.values();
    private static final int ROW = 46, GAP = 7, GOLD = 0xffd2ae71, SILVER = 0xffb5b8ae;
    private final ResourceLocation[] badges = new ResourceLocation[SKILLS.length];
    private int selected, firstRow, left, top, w, columns, cardWidth, visibleRows, footerY;

    public SkillScreen() {
        super(text("title"));
        for (Skill skill : SKILLS) badges[skill.ordinal()] = FieldKit.id("textures/gui/skills/"+skill.key()+".png");
    }
    private static Component text(String key, Object... args) { return Component.translatable("skill.fieldkit."+key, args); }
    @Override protected void init() {
        w = Math.min(720, width-20);
        columns = w >= 336 ? 2 : 1;
        cardWidth = (w-(columns-1)*GAP)/columns;
        left = (width-w)/2;
        int totalRows = (SKILLS.length+columns-1)/columns;
        visibleRows = Mth.clamp((height-96)/ROW,1,totalRows);
        top = Math.max(6,(height-(visibleRows*ROW+92))/2);
        footerY = top+27+visibleRows*ROW;
        select(selected);
    }
    private void select(int i) {
        selected = Mth.clamp(i,0,SKILLS.length-1);
        int row = selected/columns;
        firstRow = Mth.clamp(firstRow,Math.max(0,row-visibleRows+1),Math.min(row,(SKILLS.length+columns-1)/columns-visibleRows));
    }
    private int hit(double x,double y) {
        int dx=(int)Math.floor(x-left), dy=(int)Math.floor(y-top-24);
        if(dx<0 || dy<0 || dx>=w || dy>=visibleRows*ROW || dy%ROW>=ROW-4) return -1;
        int col=dx/(cardWidth+GAP);
        int index=(dy/ROW+firstRow)*columns+col;
        return col<columns && dx%(cardWidth+GAP)<cardWidth && index<SKILLS.length ? index : -1;
    }
    private Component technique(int level) { return text(level>=Training.PRACTICED_LEVEL?"practiced":"novice"); }
    private Component effect(Skill skill,int level) {
        if(skill==Skill.CARE) return text("care.effect",technique(level));
        double n=switch(skill){
            case LOAD -> level*2; case STRENGTH, METABOLISM -> level*.5;
            case TENACITY -> level*.1; default -> level;
        };
        return text(skill.key()+".effect",BigDecimal.valueOf(n).stripTrailingZeros().toPlainString());
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        if(minecraft.player==null) return;
        g.fillGradient(0,0,width,height,0xfa161b1b,0xfd090d0e);
        int end=left+w;
        g.fill(left,top+4,left+3,top+14,GOLD);
        g.drawString(font,title,left+8,top+5,0xffe4e0d1,false);
        g.drawString(font,"×",end-11,top+4,mx>=end-18 && my>=top && my<top+18?0xffffffff:SILVER,false);
        g.fill(left,top+18,end,top+19,0xff515247);
        int hover=hit(mx,my);
        for(int i=firstRow*columns;i<Math.min(SKILLS.length,(firstRow+visibleRows)*columns);i++) {
            int x=left+(i%columns)*(cardWidth+GAP), y=top+24+(i/columns-firstRow)*ROW;
            card(g,SKILLS[i],x,y,i==selected,i==hover);
        }
        int totalRows=(SKILLS.length+columns-1)/columns;
        if(totalRows>visibleRows){
            int h=visibleRows*ROW-4, t=top+24;
            g.fill(end+2,t,end+4,t+h,0xff333731);
            g.fill(end+2,t+h*firstRow/totalRows,end+4,t+h*(firstRow+visibleRows)/totalRows,0xffb29a6c);
        }
        Skill skill=SKILLS[selected];
        g.fill(left,footerY,end,footerY+1,0xff595745);
        int y=footerY+7;
        for(var line:font.split(effect(skill,Training.level(minecraft.player,skill)),w-8)){
            g.drawString(font,line,left+3,y,0xffe4ce9e,false);y+=10;
        }
        for(var line:font.split(text(skill.key()+".train"),w-8)){
            g.drawString(font,line,left+3,y+3,SILVER,false);y+=10;
        }
    }
    private void card(GuiGraphics g,Skill skill,int x,int y,boolean selected,boolean hovered) {
        boolean special=skill==Skill.PACK_MASTER || skill==Skill.CARE;
        int accent=special?0xffc2a275:0xff739a9c;
        int right=x+cardWidth, h=ROW-4;
        g.fill(x,y,right,y+h,selected?0xff897955:hovered?0xff586160:0xff393c37);
        g.fillGradient(x+1,y+1,right-1,y+h-1,selected?0xff303329:0xff242929,0xff171b1a);
        g.blit(badges[skill.ordinal()],x+2,y+2,38,38,0,0,40,40,40,40);
        g.fill(x+41,y+2,x+42,y+h-2,0xff44483f);
        int tx=x+48, edge=right-6;
        int level=Training.level(minecraft.player,skill), total=Training.xp(minecraft.player,skill);
        int current=total-skill.threshold(level), goal=skill.nextCost(level);
        boolean capped=level>=skill.maxLevel();
        Component category=text(special?"mastery":"core");
        int tagWidth=font.width(category)+4;
        g.fill(tx,y+5,tx+tagWidth,y+15,accent);
        g.drawString(font,category,tx+2,y+6,0xff171e1c,false);
        g.drawString(font,text(skill.key()),tx+tagWidth+4,y+6,0xffede9db,false);
        int barY=y+19;
        g.fill(tx,barY,edge,barY+6,0xff514b3e);
        g.fill(tx+1,barY+1,edge-1,barY+5,0xff302a24);
        int length=edge-tx-2;
        int filled=capped?length:(int)((long)length*current/goal);
        if(filled>0)g.fillGradient(tx+1,barY+1,tx+1+filled,barY+5,0xffbe9d68,0xff85613d);
        String label="Lv."+level;
        if(skill==Skill.CARE)label+=" · "+technique(level).getString();
        g.drawString(font,label,tx,y+29,GOLD,false);
        Component progress=capped?text("max"):text("xp",current,goal);
        if(edge-font.width(progress)>tx+font.width(label)+2)
            g.drawString(font,progress,edge-font.width(progress),y+29,SILVER,false);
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

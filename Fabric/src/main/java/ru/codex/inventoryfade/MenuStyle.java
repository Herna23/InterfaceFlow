package ru.codex.inventoryfade;

import java.util.*;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.Component;
import static ru.codex.inventoryfade.InventoryFade.Client.*;

public final class MenuStyle extends Screen {
    static int mask;
    static final int ALL=(1<<11)-1;
    private static final Map<AbstractWidget,Integer> slots=new WeakHashMap<>();
    private static final String[] ids={"menu.returnToGame","gui.advancements","gui.stats","menu.reportBugs","menu.sendFeedback","menu.socialInteractions","menu.playerReporting","flow.cape.upload","menu.options","options.worldOptions.button","menu.returnToMenu"};
    final Screen parent;
    private static final int TOOLBAR=-1;
    MenuStyle(Screen parent){super(Component.translatable("flow.style.title"));this.parent=parent;}
    static void open(Screen parent){Minecraft.getInstance().gui.setScreen(new MenuStyle(parent));}

    static void attach(Screen screen,int w,int h){
        var list=Screens.getWidgets(screen);
        if(screen instanceof TitleScreen){
            for(int x=6;x+20<w;x+=24){
                int left=x,y=h-36;
                if(list.stream().noneMatch(a->a.visible&&a.getX()<left+20&&a.getRight()>left&&a.getBottom()>y&&a.getY()<y+20)){
                    list.add(Button.builder(Component.literal("IF"),b->open(screen)).bounds(x,y,20,20)
                        .tooltip(Tooltip.create(Component.translatable("flow.style.title"))).build());
                    break;
                }
            }
        }else if(screen instanceof PauseScreen p&&p.showsPauseMenu()){
            int icon=3;
            for(var a:list.stream().sorted(Comparator.comparingInt(AbstractWidget::getX)).toList()){
                if(!(a instanceof Button))continue;
                if(a instanceof WardrobeButton){slots.put(a,7);continue;}
                if(a.getWidth()==20&&a.getHeight()==20&&Math.abs(a.getX()+10-w/2)<65&&Math.abs(a.getY()-h/2)<38&&icon<=6){
                    slots.put(a,icon++);continue;
                }
                String text=a.getMessage().getString();
                for(int i:new int[]{0,1,2,8,9,10})if(text.equals(Component.translatable(ids[i]).getString()))slots.put(a,i);
                if(a.getWidth()==200||a.getWidth()==204)slots.put(a,a.getY()<h/2?0:10);
                if(a.getWidth()==98&&a.getY()>h/2)slots.put(a,a.getX()<w/2?8:9);
            }
        }
    }
    static boolean styled(AbstractWidget a){
        Integer n=slots.get(a);
        return n!=null&&(n==TOOLBAR?mask!=0:(mask&(1<<n))!=0);
    }
    static int ink(AbstractWidget a){
        int c=Themes.accent(),bg=Themes.shade(a.isHoveredOrFocused()?33:14);
        return Math.abs(light(c)-light(bg))>=850?c:light(bg)>1350?0xff151924:0xfff3f6ff;
    }
    private static int light(int c){return ((c>>>16)&255)*3+((c>>>8)&255)*6+(c&255);}
    public static boolean paint(AbstractWidget a,GuiGraphicsExtractor g){
        if(!styled(a))return false;
        int x=a.getX(),y=a.getY(),r=a.getRight(),b=a.getBottom();
        boolean hot=a.isHoveredOrFocused();
        g.fill(x,y,r,b,0xff101117);
        g.fill(x+1,y+1,r-1,b-1,hot?ink(a):Themes.accent());
        int bg=Themes.shade(hot?33:14);
        if(!(a instanceof WardrobeButton)&&light(bg)>1300)bg=0xff000000|((bg&0xfefefe)>>>1);
        g.fill(x+2,y+2,r-2,b-2,bg);
        if(!a.active)g.fill(x,y,r,b,0x77000000);
        return true;
    }
    private Button add(int x,int y,int w,Component label,Button.OnPress action){
        Button button=addRenderableWidget(Button.builder(label,action).bounds(x,y,w,20).build());
        slots.put(button,TOOLBAR);
        return button;
    }
    private void sample(int i,int x,int y,int w){
        var name=Component.translatable(ids[i]);
        if(i==5)name=Component.translatable("flow.style.friends");
        Button b=add(x,y,w,i>=3&&i<=6?Component.literal(new String[]{"!","?","☺","⚠"}[i-3]):name,
            button->{mask^=1<<i;});
        slots.put(b,i);
        if(i>=3&&i<=6)b.setTooltip(Tooltip.create(name));
    }
    @Override protected void init(){
        int x=width/2-102,y=height/2-68;
        sample(0,x,y,204);
        sample(1,x,y+23,100);sample(2,x+104,y+23,100);
        for(int i=3;i<7;i++)sample(i,x+15+(i-3)*24,y+46,20);
        sample(7,x+111,y+46,78);
        sample(8,x,y+69,100);sample(9,x+104,y+69,100);
        sample(10,x,y+92,204);
        add(x,y+120,100,Component.literal("Minecraft"),b->{mask=0;});
        add(x+104,y+120,100,Component.literal("InterfaceFlow"),b->{mask=ALL;});
        add(x,y+143,100,Component.literal(tr("theme.style"+Themes.preset)),b->{
            Themes.preset=(Themes.preset+1)%6;
            b.setMessage(Component.literal(tr("theme.style"+Themes.preset)));
        });
        add(x+104,y+143,100,Component.translatable("gui.done"),b->onClose());
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        super.extractRenderState(g,mx,my,delta);
        g.centeredText(font,title,width/2,height/2-101,0xffffffff);
        g.centeredText(font,font.plainSubstrByWidth(tr("style.tip"),width-10),
            width/2,height/2-85,0xffcccccc);
    }
    @Override public void onClose(){minecraft.gui.setScreen(parent);}
    @Override public void removed(){saveConfig();}
}

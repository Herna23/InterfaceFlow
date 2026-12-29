package ru.codex.inventoryfade;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import java.util.*;
import static ru.codex.inventoryfade.InventoryFade.Client.*;

final class Designer {
    static final List<Card> cards=new ArrayList<>();
    static boolean open,typing;
    static Card selected,drag;
    static int dx,dy,startX,startY;
    static String draft="";
    static net.minecraft.client.gui.components.EditBox field;
    static void sync(net.minecraft.client.gui.screens.Screen screen){
        if(!typing){
            if(field!=null&&screen.getFocused()==field)screen.setFocused(null);
            field=null;return;
        }
        if(field==null){
            field=new net.minecraft.client.gui.components.EditBox(Minecraft.getInstance().font,net.minecraft.network.chat.Component.literal(tr("design.text")));
            field.setBordered(false);
            field.setMaxLength(180);
            field.setHeight(10);
            field.setTextColor(0xffffffff);
            field.setValue(draft);
            field.setResponder(value->draft=value);
        }
        int w=Math.min(screen.width-8,420);
        field.setWidth(w-10);
        field.setX((screen.width-w)/2+5);
        field.setY((bottom?screen.height-122:3)+5);
        if(screen.getFocused()!=field)screen.setFocused(field);
        if(!field.isFocused())field.setFocused(true);
    }
    static void insertToken(int i){
        token=i;
        if(draft.length()-field.getHighlighted().length()+tokens[i].length()<=180)field.insertText(tokens[i]);
    }
    static final String[] tokens={"{xyz}","{hp}","{max}","{food}","{xp}","{item}","{count}","{armor}","{fps}","{time}","{mined}","{name}","|"};
    static int token;
    static final int[] rows={14,15,16,17,32,33,34};
    static final Card[] builtIns={new Card(),new Card(),new Card(),new Card()};
    static {
        for(int i=0;i<4;i++)builtIns[i].builtIn=i;
    }
    static class Card {
        int builtIn=-1;
        int[] data(){return builtIn==0?Extras.v:Extras.custom[builtIn-1];}
        boolean enabled(){
            if(builtIn<0)return true;
            for(int key:rows)if(data()[key]!=0)return true;
            return builtIn==0&&Extras.on(9);
        }
        String text="♥ {hp}/{max}  |XYZ {xyz}";
        int x=5000,y=5000,scale=100,theme,rule;
        int left,top,w,h;
        float fade;
        long last;
        boolean hit(double a,double b){return a>=left&&b>=top&&a<left+w&&b<top+h;}
        String format(String input){
            var mc=Minecraft.getInstance();var player=mc.player;
            if(player==null)return input;
            var hand=player.getMainHandItem();
            long time=(mc.level.getDefaultClockTime()+6000)%24000;
            String result=input.replace("{hp}",""+(int)Math.ceil(player.getHealth()))
                .replace("{max}",""+(int)player.getMaxHealth()).replace("{xyz}",player.blockPosition().toShortString())
                .replace("{food}",""+player.getFoodData().getFoodLevel()).replace("{xp}",""+player.experienceLevel)
                .replace("{armor}",""+player.getArmorValue()).replace("{mined}",""+Extras.mined)
                .replace("{count}",""+hand.getCount()).replace("{name}",player.getName().getString());
            if(result.contains("{time}"))result=result.replace("{time}",String.format(Locale.ROOT,"%02d:%02d",time/1000,time%1000*60/1000));
            if(result.contains("{fps}"))result=result.replace("{fps}",""+mc.getFps());
            return result.replace("{item}",hand.isEmpty()?"—":hand.getHoverName().getString());
        }
        void draw(GuiGraphicsExtractor g,boolean editor){
            var mc=Minecraft.getInstance();var player=mc.player;
            if(player==null)return;
            boolean show=editor||switch(rule){
                case 1->Extras.combat>0;
                case 2->player.getHealth()<player.getMaxHealth();
                case 3->player.isShiftKeyDown();
                case 4->!player.getMainHandItem().isEmpty();
                default->true;
            };
            long now=System.nanoTime();
            float step=editor||!Extras.on(29)||!timing.enabled?1:Math.min(1,(now-last)/180000000f);
            last=now;fade=Math.clamp(fade+(show?step:-step),0f,1f);
            if(fade<=0)return;
            var font=mc.font;
            String[] lines=(editor&&selected==this&&typing?draft+"_":text).split("[|]",8);
            int width=30;
            for(int i=0;i<lines.length;i++){
                lines[i]=format(lines[i]);width=Math.max(width,font.width(lines[i])+12);
            }
            int height=lines.length*12+8;
            float k=Math.min(scale/100f,Math.min((g.guiHeight()-2f)/height,(g.guiWidth()-2f)/width));
            w=Math.round(width*k);h=Math.round(height*k);
            left=Math.round((g.guiWidth()-w)*x/10000f);top=Math.round((g.guiHeight()-h)*y/10000f);
            var style=theme==0?Extras.v:Extras.custom[theme-1];
            float old=activeHudOpacity.get();
            activeHudOpacity.set(old*fade);
            if(style[38]!=0&&!editor&&fade==1)Glass.draw(g,left,top,w,h,Math.min(h/2,Math.round(style[26]*k)));
            g.pose().pushMatrix();
            try{
                g.pose().translate(left,top+6*(1-fade));g.pose().scale(k,k);
                Extras.panel(g,0,0,width,height,style);
                for(int j=0;j<lines.length;j++)g.text(font,lines[j],6,5+j*12,0xff000000|style[40]);
                if(editor&&this==selected)g.outline(0,0,width,height,Themes.accent());
            }finally{g.pose().popMatrix();activeHudOpacity.set(old);}
        }
    }
    static void draw(GuiGraphicsExtractor g,boolean editor){
        if(editor)for(Card box:builtIns)if(box.enabled()){
            Extras.dashboard(g,box.data(),box);
            if(selected==box)g.outline(box.left-1,box.top-1,box.w+2,box.h+2,Themes.accent());
        }
        for(Card card:cards)card.draw(g,editor);
    }
    static List<Card> available(){
        var all=new ArrayList<Card>(cards);
        for(var box:builtIns)if(box.enabled())all.add(box);
        return all;
    }
    static void removeSelected(){
        if(selected.builtIn>=0){
            for(int key:rows)selected.data()[key]=0;
            if(selected.builtIn==0)Extras.v[9]=0;
        }else cards.remove(selected);
        var all=available();
        selected=all.isEmpty()?null:all.getFirst();
        deleting=false;saveConfig();
    }
    static boolean deleting,bottom;
    static void start(){
        finish();open=true;bottom=false;
        if(!cards.isEmpty())selected=cards.getLast();else if(!available().isEmpty())selected=available().getFirst();
    }
    private static void create(){
        if(cards.size()>=16)return;
        selected=new Card();cards.add(selected);deleting=false;drag=null;
        selected.y=5000+(cards.size()-1)%3*950;
        saveConfig();
    }
    private static void edit(){
        if(selected==null||selected.builtIn>=0)return;
        draft=selected.text;typing=true;deleting=false;drag=null;
    }
    private static void accept(){
        if(!draft.isBlank()&&selected!=null){selected.text=draft;typing=false;saveConfig();}
    }
    private static boolean button(GuiGraphicsExtractor g,double mx,double my,int x,int y,int w,String label,boolean accent){
        boolean hit=mx>=x&&mx<x+w&&my>=y&&my<y+16;
        if(g==null)return hit;
        var font=Minecraft.getInstance().font;
        int color=accent?Themes.accent():0xffedf3ff;
        g.fill(x,y,x+w,y+16,hit?0xff394859:0xff222c39);
        if(hit||accent)g.fill(x,y+15,x+w,y+16,hit?Themes.accent():color);
        String text=font.plainSubstrByWidth(label,w-4);
        g.text(font,text,x+(w-font.width(text))/2,y+4,color);
        return false;
    }
    static boolean controls(GuiGraphicsExtractor g,double mx,double my,int width,int height){
        if(drag!=null)return false;
        int w=Math.min(width-8,420),x=(width-w)/2;
        int size=typing?119:selected==null?40:59;
        int y=bottom?height-size-3:3;
        var font=Minecraft.getInstance().font;
        if(g!=null){
            g.nextStratum();
            g.fill(x-2,y-2,x+w+2,y+size,0xf8101620);
            g.outline(x-2,y-2,w+4,size+2,0xff394757);
        }
        if(typing){
            if(g!=null){
                g.fill(x,y,x+w,y+18,0xff263044);
                field.extractWidgetRenderState(g,(int)mx,(int)my,0);
                g.fill(x,y+17,x+w,y+18,Themes.accent());
            }
            int step=w/5;
            for(int i=0;i<tokens.length;i++){
                if(button(g,mx,my,x+i%5*step,y+20+i/5*18,step-2,tr("design.field"+i),false)){
                    insertToken(i);return true;
                }
            }
            if(button(g,mx,my,x+3*step,y+56,step-2,"⌫",false)){
                field.deleteChars(-1);return true;
            }
            if(button(g,mx,my,x+4*step,y+56,step-2,tr("design.clear"),false)){field.setValue("");return true;}
            if(g!=null)g.text(font,font.plainSubstrByWidth(selected.format(draft).replace('|',' '),w-10),x+4,y+79,Themes.accent());
            if(button(g,mx,my,x,y+98,w/2-1,tr("cancel"),false))typing=false;
            if(button(g,mx,my,x+w/2,y+98,w/2,tr("apply"),!draft.isBlank()))accept();
            return true;
        }
        if(deleting){
            if(g!=null)g.text(font,tr(selected.builtIn>=0?"design.hideAll":"design.confirm"),x+6,y+7,0xffffc08d);
            if(button(g,mx,my,x,y+24,w/2-1,tr("cancel"),false))deleting=false;
            if(button(g,mx,my,x+w/2,y+24,w/2,tr("design.delete"),true)){
                removeSelected();
            }
            return true;
        }
        int half=w/2,third=w/3;
        if(button(g,mx,my,x,y,half-2,cards.size()==16?"16 / 16":tr("design.new"),true)){create();return true;}
        if(button(g,mx,my,x+half,y,w-half-86,tr("design.flip"),false)){bottom=!bottom;return true;}
        if(button(g,mx,my,x+w-84,y,84,"← HUD",false)){finish();saveConfig();return true;}
        if(selected==null){
            if(g!=null)g.text(font,font.plainSubstrByWidth(tr("design.pick"),w-8),x+4,y+23,0xffbccde1);
        }else{
            int line=y+19;
            var all=available();int index=all.indexOf(selected);
            for(int i=0;i<2;i++)if(button(g,mx,my,x+i*(third-20),line,20,i==0?"<":">",false)){
                selected=all.get(Math.floorMod(index+(i==0?-1:1),all.size()));return true;
            }
            if(g!=null){
                String number=(index+1)+" / "+all.size();
                g.text(font,number,x+(third-font.width(number))/2,line+4,0xffffffff);
            }
            if(selected.builtIn>=0){
                if(g!=null)g.text(font,tr("design.builtin")+" "+(selected.builtIn+1),x+third+4,line+4,Themes.accent());
                if(button(g,mx,my,x+2*third,line,third, tr("design.delete"),true)){deleting=true;return true;}
                int n=0;
                for(int key:rows)if(selected.data()[key]!=0)n++;
                if(g!=null)g.text(font,font.plainSubstrByWidth(tr("design.legacyHint")+" "+n,w-8),x+4,y+42,0xffbccde1);
                return mx>=x-2&&mx<x+w+2&&my>=y-2&&my<y+size;
            }
            if(button(g,mx,my,x+third+2,line,third-4,tr("design.text"),true)){edit();return true;}
            for(int i=0;i<2;i++)if(button(g,mx,my,x+2*third+i*(third-20),line,20,i==0?"−":"+",false)){
                selected.scale=Math.clamp(selected.scale+(i==0?-5:5),50,250);saveConfig();return true;
            }
            if(g!=null){
                String percent=selected.scale+"%";
                g.text(font,percent,x+2*third+(third-font.width(percent))/2,line+4,0xffffffff);
            }
            int b=y+38;
            if(button(g,mx,my,x,b,w/5-2,tr("design.style")+" "+(selected.theme+1),false)){
                selected.theme=(selected.theme+1)%4;saveConfig();return true;
            }
            if(button(g,mx,my,x+w/5,b,2*w/5-2,tr(selected.rule==1?"battle":"rule"+selected.rule),false)){
                selected.rule=(selected.rule+1)%5;saveConfig();return true;
            }
            if(button(g,mx,my,x+3*w/5,b,w/5-2,tr("design.front"),false)){
                cards.remove(selected);cards.add(selected);saveConfig();return true;
            }
            if(button(g,mx,my,x+4*w/5,b,w/5,tr("design.delete"),false)){deleting=true;return true;}
        }
        return mx>=x-2&&mx<x+w+2&&my>=y-2&&my<y+size;
    }
    static void finish(){open=typing=deleting=false;selected=drag=null;}
    static void click(double x,double y,int button){
        if(typing||deleting||drag!=null)return;
        selected=null;
        for(var c:cards.reversed())if(c.hit(x,y)){selected=c;break;}
        if(selected==null)for(int i=builtIns.length-1;i>=0;i--){var c=builtIns[i];if(c.enabled()&&c.hit(x,y)){selected=c;break;}}
        if(selected==null)return;
        if(button==InputConstants.MOUSE_BUTTON_RIGHT){edit();return;}
        if(button!=InputConstants.MOUSE_BUTTON_LEFT)return;
        drag=selected;dx=(int)x-drag.left;dy=(int)y-drag.top;
        startX=drag.builtIn<0?drag.x:drag.data()[18];
        startY=drag.builtIn<0?drag.y:drag.data()[19];
    }
    private static int coordinate(int pixel,int span,int units,int original){
        if(span<=0||pixel==Math.round(span*original/(float)units))return original;
        return Math.clamp(Math.round(pixel*(float)units/span),0,units);
    }
    static void move(double x,double y,int w,int h){
        if(drag==null)return;
        int left=(int)x-dx,top=(int)y-dy;
        if(drag.builtIn>=0){
            drag.data()[18]=coordinate(left-2,w-4-drag.w,100,startX);
            drag.data()[19]=coordinate(top-2,h-4-drag.h,100,startY);
        }else{
            drag.x=coordinate(left,w-drag.w,10000,startX);
            drag.y=coordinate(top,h-drag.h,10000,startY);
        }
    }
    static void release(boolean cancel){
        if(drag==null)return;
        boolean builtin=drag.builtIn>=0;
        boolean changed=builtin?drag.data()[18]!=startX||drag.data()[19]!=startY:drag.x!=startX||drag.y!=startY;
        if(cancel){
            if(builtin){drag.data()[18]=startX;drag.data()[19]=startY;}
            else{drag.x=startX;drag.y=startY;}
        }
        drag=null;
        if(changed&&!cancel)saveConfig();
    }
    static boolean key(KeyEvent e){
        int k=e.key();
        if(drag!=null){if(k==InputConstants.KEY_ESCAPE)release(true);return true;}
        if(deleting){if(k==InputConstants.KEY_ESCAPE)deleting=false;return true;}
        if(typing){
            if(k==InputConstants.KEY_ESCAPE)typing=false;
            else if(k==InputConstants.KEY_RETURN||k==InputConstants.KEY_NUMPADENTER)accept();
            else if(k==InputConstants.KEY_TAB)insertToken(token);
            else if(k==InputConstants.KEY_BACKSPACE&&e.hasControlDown())field.setValue("");
            else field.keyPressed(e);
            return true;
        }
        if(k==InputConstants.KEY_ESCAPE||k==InputConstants.KEY_D){finish();saveConfig();return true;}
        if(k==InputConstants.KEY_N){create();return true;}
        if(selected==null)return true;
        if(selected.builtIn>=0){if(k==InputConstants.KEY_DELETE)deleting=true;return true;}
        if(k==InputConstants.KEY_T)selected.theme=(selected.theme+1)%4;
        if(k==InputConstants.KEY_R)selected.rule=(selected.rule+1)%5;
        if(k==InputConstants.KEY_F){cards.remove(selected);cards.add(selected);}
        if(k==InputConstants.KEY_DELETE)deleting=true;
        saveConfig();return true;
    }
    static int num(Properties p,String key,int def,int max){
        try{return Math.clamp(Integer.parseInt(p.getProperty(key)),0,max);}catch(NumberFormatException e){return def;}
    }
    static void read(Properties p){
        finish();cards.clear();
        for(int i=0;i<num(p,"cards",0,16);i++){
            Card c=new Card();String prefix="card."+i+".";
            String raw=p.getProperty(prefix+"text",c.text);
            c.text=raw.substring(0,Math.min(180,raw.length()));
            c.x=num(p,prefix+"x",5000,10000);c.y=num(p,prefix+"y",5000,10000);
            c.scale=Math.max(50,num(p,prefix+"scale",100,250));
            c.theme=num(p,prefix+"theme",0,3);c.rule=num(p,prefix+"rule",0,4);cards.add(c);
        }
    }
    static void write(Properties p){
        p.setProperty("cards",""+cards.size());
        for(int i=0;i<cards.size();i++){
            Card c=cards.get(i);String prefix="card."+i+".";
            p.setProperty(prefix+"text",c.text);p.setProperty(prefix+"x",""+c.x);p.setProperty(prefix+"y",""+c.y);
            p.setProperty(prefix+"scale",""+c.scale);p.setProperty(prefix+"theme",""+c.theme);p.setProperty(prefix+"rule",""+c.rule);
        }
    }
}

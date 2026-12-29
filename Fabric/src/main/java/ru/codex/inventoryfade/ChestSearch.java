package ru.codex.inventoryfade;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import ru.codex.inventoryfade.mixin.ContainerAccess;
import java.util.Locale;
import static ru.codex.inventoryfade.InventoryFade.Client.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

final class ChestSearch {
    static EditBox field;
    static int x,y,w,h;
    private static final int[] LENS={30,33,33,33,33,62,96,192};
    static boolean layout(Screen screen){
        if(!InventoryTools.search||!(screen instanceof AbstractContainerScreen<?> s)
            ||!(s.getMenu() instanceof net.minecraft.world.inventory.ChestMenu||s instanceof ShulkerBoxScreen))return false;
        var a=(ContainerAccess)s;
        int l=a.flow$getLeftPos(),r=l+a.flow$getImageWidth()-5;
        y=a.flow$getTopPos()+4;
        if(CompactButtons.active(s))r=CompactButtons.x(s,0)-2;
        else r=searchRight(s,r,y);
        if(r<l+48){r=l+a.flow$getImageWidth()-5;y+=a.flow$getImageHeight()-97;}
        h=CompactButtons.active(s)?10:14;
        w=Extras.searchScreen==s&&(Extras.typing||!Extras.query.isEmpty())?r-l-5:h;
        x=r-w;
        if(field==null||Extras.searchScreen!=s){
            Extras.resetSearch();Extras.searchScreen=s;
            field=new EditBox(Minecraft.getInstance().font,Component.literal(tr("search")));
            field.setBordered(false);field.setMaxLength(48);
            field.setResponder(v->Extras.query=v.strip().toLowerCase(Locale.ROOT));
        }
        field.setX(x+4);field.setY(y+(CompactButtons.active(s)?2:3));field.setWidth(w-8);field.setHeight(10);
        return true;
    }
    static boolean click(Screen s,MouseButtonEvent m){
        if(Extras.history||!layout(s))return false;
        boolean hit=m.x()>=x&&m.x()<x+w&&m.y()>=y&&m.y()<y+h;
        field.setFocused(hit);Extras.typing=hit;
        if(hit){
            if(m.button()==MOUSE_BUTTON_RIGHT){
                field.setValue("");field.setFocused(false);Extras.typing=false;
            }
            else {
                layout(s);
                field.onClick(m,false);
            }
        }
        return hit;
    }
    static boolean key(AbstractContainerScreen<?> s,KeyEvent e){
        if(field==null||Extras.searchScreen!=s||!Extras.typing)return false;
        if(e.key()==KEY_ESCAPE||e.key()==KEY_RETURN){
            if(e.key()==KEY_ESCAPE)field.setValue("");
            Extras.typing=false;field.setFocused(false);
        }else field.keyPressed(e);
        return true;
    }
    static void draw(AbstractContainerScreen<?> s,GuiGraphicsExtractor g){
        if(InventoryTools.custom()&&(s instanceof ContainerScreen||s instanceof ShulkerBoxScreen)){
            var a=(ContainerAccess)s;
            var mc=Minecraft.getInstance();
            int l=a.flow$getLeftPos()+8,t=a.flow$getTopPos();
            g.text(mc.font,s.getTitle(),l,t+6,InventoryTools.accent(),false);
            g.text(mc.font,mc.player.getInventory().getDisplayName(),l,t+a.flow$getImageHeight()-94,InventoryTools.accent(),false);
        }
        if(!layout(s))return;
        int ink=InventoryTools.control(g,x,y,w,h,false);
        if(Extras.typing||!field.getValue().isEmpty()){
            if(!InventoryTools.custom())g.fill(x+1,y+1,x+w-1,y+h-1,0xff585858);
            field.setTextColor(InventoryTools.style==5?0xff382d40:0xffffffff);
        }
        if(Extras.typing&&InventoryTools.custom())g.outline(x,y,w,h,InventoryTools.accent());
        if(!Extras.typing&&field.getValue().isEmpty()){
            int a=x+(w-8)/2,b=y+(h-8)/2;
            for(int row=0;row<8;row++)for(int col=0;col<8;col++){
                if((LENS[row]&(1<<col))!=0)g.fill(a+col,b+row,a+col+1,b+row+1,ink);
            }
        }else field.extractWidgetRenderState(g,0,0,0);
    }
}

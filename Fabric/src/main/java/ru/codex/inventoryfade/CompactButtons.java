package ru.codex.inventoryfade;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;
import ru.codex.inventoryfade.mixin.ContainerAccess;
import static ru.codex.inventoryfade.InventoryFade.Client.*;

final class CompactButtons {
    private static final int SIZE=10, STEP=12;
    private static final String[] LABELS={"sort","columns","rows","down","up"};
    private static final int[][] GLYPHS={
        {63,2,4,8,16,63}, {18,18,18,18,18,18}, {0,63,0,0,63,0},
        {4,4,4,21,14,4}, {4,14,21,4,4,4}
    };
    private static AbstractContainerScreen<?> owner;
    private static int pressed=-1;

    static boolean active(AbstractContainerScreen<?> screen){
        return compactButtons && isSupportedContainer(screen);
    }
    static int x(AbstractContainerScreen<?> screen,int i){
        var a=(ContainerAccess)screen;
        return a.flow$getLeftPos()+a.flow$getImageWidth()-16-(i<4?3-i:0)*STEP;
    }
    static int y(AbstractContainerScreen<?> screen,int i){
        var a=(ContainerAccess)screen;
        if(i!=4)return a.flow$getTopPos()+4;
        // Align with the player inventory label, including short containers.
        for(var slot:screen.getMenu().slots)
            if(slot.container==Minecraft.getInstance().player.getInventory())
                return a.flow$getTopPos()+slot.y-13;
        return a.flow$getTopPos()+a.flow$getImageHeight()-97;
    }
    static int hit(AbstractContainerScreen<?> screen,double mx,double my){
        for(int i=0;i<5;i++){
            double dx=mx-x(screen,i),dy=my-y(screen,i);
            if(dx>=0&&dy>=0&&dx<SIZE&&dy<SIZE)return i;
        }
        return -1;
    }
    static void press(AbstractContainerScreen<?> screen,int button){
        owner=screen;
        pressed=button;
    }
    static boolean tracking(Screen screen,int button){return owner==screen&&owner!=null&&button==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;}
    static void close(Screen screen){
        if(owner==screen){owner=null;pressed=-1;}
    }
    static void release(double mx,double my){
        var screen=owner;
        int i=pressed;
        close(screen);
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.gui.screen()!=screen||mc.player.containerMenu!=screen.getMenu()
                ||!active(screen)||hit(screen,mx,my)!=i)return;
        if(i<3)sortContainerContents(screen,i);
        else transferMatches(screen,i==4,ItemStack.EMPTY);
    }
    static void draw(AbstractContainerScreen<?> screen,GuiGraphicsExtractor g,double mx,double my){
        int hover=hit(screen,mx,my);
        for(int i=0;i<5;i++){
            int x=x(screen,i),y=y(screen,i);
            boolean down=owner==screen&&pressed==i;
            int ink=InventoryTools.control(g,x,y,10,10,down||hover==i);
            
            
            for(int row=0;row<6;row++)for(int col=0;col<6;col++){
                if((GLYPHS[i][row]&(32>>col))==0)continue;
                int px=x+2+col,py=y+2+row;
                g.fill(px,py,px+1,py+1,ink);
            }
        }
        if(hover>=0&&owner==null){
            var mc=Minecraft.getInstance();
            String label=tr(LABELS[hover])+(hover<3?" • "+tr("order"+order):"");
            int w=mc.font.width(label)+8;
            int left=Math.clamp(x(screen,hover)+5-w/2,0,Math.max(0,g.guiWidth()-w));
            int top=y(screen,hover);
            top=top>=16?top-16:top+12;
            g.fill(left,top,left+w,top+14,0xf51c1725);
            g.text(mc.font,label,left+4,top+3,0xffffffff);
        }
    }
}







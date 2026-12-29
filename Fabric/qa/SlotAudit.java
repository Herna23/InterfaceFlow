package ru.codex.inventoryfade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.*;
import java.nio.file.*;
import static ru.codex.inventoryfade.InventoryFade.Client.*;
import static ru.codex.inventoryfade.BarStyle.*;

final class SlotAudit {
    static HudEditorScreen editor;
    static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
    static void click(int x,int y){
        var m=new MouseButtonEvent(x,y,new MouseButtonInfo(1,0));
        editor.mouseClicked(m,false);editor.mouseReleased(m);
    }
    static void tick(Minecraft mc,int t)throws Exception{
        if(t==10){
            check(styles[0][5].values[5]==20&&styles[1][5].values[4]==77,"saved controls");
            check(styles[0][5].image.file.equals("slot.gif")&&styles[1][5].image.file.equals("border.gif"),"files");
            for(int layer=0;layer<2;layer++)for(int i=0;i<9;i++)
                check(resolved(layer,i).slot==i+1,"restart inheritance");
            System.out.println("IFLOW SLOTS RESTART PASS");
        }
        if(t==15){
            mode=0;dock.enabled=false;
            Files.createDirectories(InventoryArt.DIR);
            ArtAudit.gif(InventoryArt.DIR.resolve("slot.gif"),24,24,false);
            ArtAudit.gif(InventoryArt.DIR.resolve("border.gif"),24,24,true);
            for(int i=0;i<2;i++)for(int j=0;j<=9;j++){
                var s=styles[i][j];s.mode(1);s.color(0x204070+j*0x121004+i*0x244808);
                s.values=DEFAULT.clone();s.values[4]=90+j;
            }
            var snap=currentLayout();
            for(var group:styles)for(var s:group)s.mode(0);
            restoreProfile(snap);
            for(int i=0;i<2;i++)for(int j=1;j<=9;j++){
                var s=resolved(i,j-1);
                check(s.slot==j&&s.color()==0x204070+j*0x121004+i*0x244808&&s.values[4]==90+j,"persistence");
            }
            System.out.println("IFLOW 18 STYLES PASS");
        }
        if(t==32){
            editor=new HudEditorScreen();mc.setScreenAndShow(editor);editor.page=1;editor.offset=0;
        }
        if(t==40)click(206,62);
        if(t==45){
            click(247,33);
            editor.onFilesDrop(java.util.List.of(InventoryArt.DIR.resolve("slot.gif")));
            check(styles[0][5].mode==2,"slot selection");
            editor.scrollMenu(218,84,1);
            check(styles[0][5].values[2]==105,"zoom");
            editor.mouseClicked(new MouseButtonEvent(213,86,new MouseButtonInfo(1,0)),false);
            editor.dragMenu(216,87);editor.releaseMenu();
            check(styles[0][5].values[0]!=0,"drag");
            click(209,159);click(50,176);
            check(styles[0][5].values[5]>0,"crop");
        }
        if(t==58)MeterAudit.shot(mc,"slot");
        if(t==62){
            click(300,12);
            editor.onFilesDrop(java.util.List.of(InventoryArt.DIR.resolve("border.gif")));
            check(styles[1][5].mode==2,"frame");
            click(324,159);click(370,193);
            check(styles[1][5].values[4]<95,"opacity");
        }
        if(t==75)MeterAudit.shot(mc,"frame");
        if(t==80){
            click(350,227);
            check(styles[1][5].mode==2,"apply");
            click(206,62);click(247,33);click(40,144);
            check(styles[0][5].mode==0,"inherit");
            click(55,227);
            check(styles[0][5].mode==2,"undo");
            mc.gui.setScreen(null);
            mc.player.getInventory().setSelectedSlot(4);
        }
        if(t==97)MeterAudit.shot(mc,"selected");
        if(t==105)mc.player.getInventory().setSelectedSlot(7);
        if(t==117)MeterAudit.shot(mc,"other");
        if(t==125){System.out.println("IFLOW SLOT EDITOR PASS");mc.stop();}
    }
}


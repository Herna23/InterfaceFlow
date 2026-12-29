package ru.codex.inventoryfade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.*;
import java.nio.file.*;
import static ru.codex.inventoryfade.InventoryFade.Client.*;
import static ru.codex.inventoryfade.BarStyle.*;
import static ru.codex.inventoryfade.SlotAudit.*;
class GridAudit {
    static void tick(Minecraft mc,int t)throws Exception{
        if(t==15){
            mode=0;grid=true;
            Files.createDirectories(InventoryArt.DIR);
            ArtAudit.gif(InventoryArt.DIR.resolve("test.gif"),182,22,false);
            bar.file="test.gif";
            for(var group:styles)for(var s:group)s.mode(0);
            base=1;baseRgb=0x23485e;
            styles[0][0].values=new int[]{-16,0,151,100,100,0,0,0,0};
            mc.player.getInventory().setSelectedSlot(1);
        }
        if(t==32){editor=new HudEditorScreen();mc.setScreenAndShow(editor);editor.page=1;editor.offset=0;}
        if(t==40)click(206,62);
        if(t==48){MeterAudit.shot(mc,"grid");click(138,146);}
        if(t==54){click(133,90);editor.dragMenu(160,94);editor.releaseMenu();}
        if(t==62)MeterAudit.shot(mc,"palette");
        if(t==68){
            click(322,34);
            for(char c:"15639A".toCharArray())editor.charTyped(new CharacterEvent(c));
            click(343,224);
            check(baseRgb==0x15639a,"hex "+Integer.toHexString(baseRgb));
            click(258,149);
        }
        if(t==82){
            check(base==2&&bar.loaded.equals("test.gif"),"file");
            MeterAudit.shot(mc,"image");
            click(372,215);
            check(!grid,"grid toggle");
        }
        if(t==91){MeterAudit.shot(mc,"off");click(375,213);click(350,227);check(grid,"on");}
        if(t==96){
            editor.page=11;editor.offset=0;
            InventoryArt.INSTANCE.file="";
        }
        if(t==100)click(209,138);
        if(t==110){MeterAudit.shot(mc,"canvas");editor.onFilesDrop(java.util.List.of(InventoryArt.DIR.resolve("test.gif")));}
        if(t==125){MeterAudit.shot(mc,"canvasFile");click(22,10);}
        if(t==132){editor.page=7;editor.offset=0;}
        if(t==138)click(366,62);
        if(t==143){
            MeterAudit.shot(mc,"shared");
            for(char c:"CC8877".toCharArray())editor.charTyped(new CharacterEvent(c));
            click(343,224);
            check(MeterColors.outline==0xcc8877,"shared picker");
        }
        if(t==155){System.out.println("IFLOW GRID PALETTE PASS");mc.stop();}
    }
}


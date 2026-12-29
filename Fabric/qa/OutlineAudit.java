package ru.codex.inventoryfade;
import net.minecraft.client.Minecraft;
import java.nio.file.*;
import static ru.codex.inventoryfade.InventoryFade.Client.*;
import static ru.codex.inventoryfade.BarStyle.*;
class OutlineAudit {
 static void tick(Minecraft mc,int t)throws Exception{
    if(t==20){
        grid=true;mode=0;hotbarVertical=false;
        Files.createDirectories(InventoryArt.DIR);
        ArtAudit.gif(InventoryArt.DIR.resolve("pattern.gif"),182,22,false);
        bar.file="pattern.gif";
        for(var group:styles)for(var s:group)s.mode(0);
        base=1;baseRgb=0x23485e;
        mc.player.getInventory().setSelectedSlot(1);
    }
    if(t==45)MeterAudit.shot(mc,"color");
    if(t==50){base=2;focus=1;focusRgb=0x72ffdb;mc.player.getInventory().setSelectedSlot(4);}
    if(t==75)MeterAudit.shot(mc,"art");
    if(t==80){styles[0][3].mode(1);styles[0][3].color(0xffffff);styles[0][6].mode(1);styles[0][6].color(0);}
    if(t==95)MeterAudit.shot(mc,"mixed");
    if(t==100){hotbarVertical=true;}
    if(t==120)MeterAudit.shot(mc,"vertical");
    if(t==125){hotbarVertical=false;grid=false;}
    if(t==145)MeterAudit.shot(mc,"noGrid");
    if(t==155){System.out.println("IFLOW OUTLINE PASS");mc.stop();}
 }
}

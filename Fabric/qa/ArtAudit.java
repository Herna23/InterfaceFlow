package ru.codex.inventoryfade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.*;
import java.nio.file.*;
import java.awt.image.BufferedImage;
import javax.imageio.*;
import static ru.codex.inventoryfade.InventoryFade.Client.*;

class ArtAudit {
    static void gif(Path path,int w,int h,boolean frame)throws Exception{
        var writer=ImageIO.getImageWritersByFormatName("gif").next();
        try(var stream=ImageIO.createImageOutputStream(path.toFile())){
            writer.setOutput(stream);writer.prepareWriteSequence(null);
            for(int k=0;k<2;k++){
                var img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
                for(int y=0;y<h;y++)for(int x=0;x<w;x++)
                    if(!frame||x<2||y<2||x>=w-2||y>=h-2)
                        img.setRGB(x,y,frame?(k==0?0xfffada56:0xff85ffd4):
                        ((x+y)%20<10?0xff3458a5:0xff54378e)+k*0x00221100);
                var md=writer.getDefaultImageMetadata(new ImageTypeSpecifier(img),null);
                var name=md.getNativeMetadataFormatName();
                var tree=(javax.imageio.metadata.IIOMetadataNode)md.getAsTree(name);
                ((javax.imageio.metadata.IIOMetadataNode)tree.getElementsByTagName("GraphicControlExtension").item(0)).setAttribute("delayTime","15");
                md.setFromTree(name,tree);
                writer.writeToSequence(new IIOImage(img,null,md),null);
            }
            writer.endWriteSequence();
        }finally{writer.dispose();}
    }
    static HudEditorScreen editor;
    static int seen;
    static void click(int x,int y){
        editor.mouseClicked(new MouseButtonEvent(x,y,new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0)),false);
    }
    static void tick(Minecraft mc,int t)throws Exception{
        var a=InventoryArt.INSTANCE;
        if(t==12){
            Files.createDirectories(InventoryArt.DIR);
            String[] names={"bg.gif","hotbar.gif","selection.gif"};
            editor=new HudEditorScreen();editor.init(427,240);editor.page=11;
            for(int i=0;i<3;i++){
                var path=InventoryArt.DIR.resolve(names[i]);
                gif(path,i==0?160:i==1?182:24,i==0?100:i==1?22:24,i==2);
                editor.artTarget=i;
                editor.onFilesDrop(java.util.List.of(path));
            }
            a.mode=0;a.x=a.y=50;a.zoom=100;
            mode=0;MeterColors.customFood=true;MeterColors.food=0xfe75b1;
            var p=currentLayout();p.setProperty("hud.chat.visible","false");restoreProfile(p);
            if(BarStyle.base!=2||BarStyle.focus!=2)throw new AssertionError("style restore");
        }
        if(t>=13){mc.player.getFoodData().setSaturation(7);mc.player.getFoodData().setFoodLevel(17);}
        if(t>=30&&t<60){
            var field=InventoryArt.class.getDeclaredField("index");field.setAccessible(true);
            seen|=1<<field.getInt(BarStyle.selection);
        }
        if(t==55)MeterAudit.shot(mc,"bar");
        if(t==60){
            if(seen!=3||BarStyle.bar.loaded.isEmpty()||BarStyle.selection.loaded.isEmpty())throw new AssertionError("animation "+seen);
            BarStyle.base=1;BarStyle.focus=1;
        }
        if(t==73)MeterAudit.shot(mc,"color");
        if(t==80){mc.setScreenAndShow(editor);editor.page=11;editor.artTarget=0;editor.offset=0;}
        if(t==95){MeterAudit.shot(mc,"files");click(205,139);}
        if(t==100){
            if(a.mode!=3||a.loaded.isEmpty())throw new AssertionError("canvas "+a.mode+" "+a.error);
            click(211,113);editor.dragMenu(222,119);editor.releaseMenu();
            editor.scrollMenu(220,122,1);
            if(a.x<=50||a.y<=50||a.zoom!=105)throw new AssertionError("drag");
        }
        if(t==106){
            int before=a.wide;
            click(310,187);editor.dragMenu(296,180);editor.releaseMenu();
            if(a.wide>=before)throw new AssertionError("resize "+a.wide);
        }
        if(t==110)MeterAudit.shot(mc,"canvas");
        if(t==118){click(22,10);mc.setScreenAndShow(new InventoryScreen(mc.player));}
        if(t==139)MeterAudit.shot(mc,"inventory");
        if(t==150){System.out.println("IFLOW ARTWORK PASS");mc.stop();}
    }
}



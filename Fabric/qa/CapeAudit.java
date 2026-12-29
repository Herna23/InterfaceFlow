package ru.codex.inventoryfade;
import net.minecraft.client.*;
class CapeAudit {
 static Wardrobe w;
 static int intro;
 static void press(Minecraft mc,int x,int y){
   mc.gui.screen().mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x,y,new net.minecraft.client.input.MouseButtonInfo(1,0)),false);
 }
 static boolean title(Minecraft mc){
    if(mc.gui.screen()==null||intro>=135)return false;
    var screen=mc.gui.screen();
    if(intro==0&&!(screen instanceof net.minecraft.client.gui.screens.TitleScreen)){mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());intro++;return true;}
    intro++;
    if(intro==100)MeterAudit.shot(mc,"styleTitle");
    if(intro==105){
        System.out.println("SAVED STYLE "+MenuStyle.mask);
        MenuStyle.mask=MenuStyle.ALL;
        var button=net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen).stream().filter(b->b.getMessage().getString().equals("IF")).findFirst().orElseThrow();
        press(mc,button.getX()+4,button.getY()+5);
    }
    if(intro==110){
        check(screen instanceof MenuStyle);
        press(mc,screen.width/2-5,screen.height/2-58);
        check(MenuStyle.mask==MenuStyle.ALL-1);
        press(mc,screen.width/2+40,screen.height/2+62);
        check(MenuStyle.mask==MenuStyle.ALL);
        press(mc,screen.width/2-40,screen.height/2+83);
    }
    if(intro==117)MeterAudit.shot(mc,"styleUnified");
    if(intro==119){
        press(mc,screen.width/2-40,screen.height/2+62);
        check(MenuStyle.mask==0);
    }
    if(intro==121)MeterAudit.shot(mc,"stylePlain");
    if(intro==123){
        screen.onClose();
        var keys=new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(mc.gui.screen(),mc.options);
        mc.gui.setScreen(keys);
        check(java.util.Arrays.asList(mc.options.keyMappings).contains(InventoryFade.Client.toggleEditor));
        keys.selectedKey=InventoryFade.Client.toggleEditor;
        keys.keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_Y,0,0));
        check(keys.selectedKey==null);
    }
    if(intro==126)screen.onClose();
    return true;
 }
 static void check(boolean ok){if(!ok)throw new AssertionError(Wardrobe.message);}
 static void click(int x,int y){
    w.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x,y,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0)),false);
 }
 static void tick(Minecraft mc,int t)throws Exception{
    t-=45;
    if(t<1)return;
    if(t==1){
        if(mc.gui.screen()!=null)throw new AssertionError("Unexpected screen: "+mc.gui.screen());
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        mc.player.setXRot(5);
        KeyMapping.click(InventoryFade.Client.wardrobeKey.getDefaultKey());
    }
    if(t<6)return;
    if(t==6){
        check(mc.gui.screen() instanceof Wardrobe);
        w=(Wardrobe)mc.gui.screen();
        check(w.parent==null);
    }
    if(t==35){
        check(Wardrobe.catalog.items().size()==15);
        check(Wardrobe.catalog.items().get(1).available()&&!Wardrobe.catalog.items().get(2).available());
        Wardrobe.sync(Wardrobe.catalog.items().get(0).id());
    }
    int W=Math.min(920,w.width-2*Math.clamp((w.width-360)/12,4,70));
    int H=Math.min(485,w.height-2*Math.clamp((w.height-200)/5,5,60));
    int x=(w.width-W)/2,y=(w.height-H)/2,left=x+Math.clamp(W/6,70,118);
    if(t==41)click(x+10,y+123);
    if(t==44){check(w.selected==2);click(x+10,y+37);}
    if(t==46){click(left+12,y+12);w.charTyped(new net.minecraft.client.input.CharacterEvent('N'));w.charTyped(new net.minecraft.client.input.CharacterEvent('o'));}
    if(t==49){check(w.current().title().equals("Nord"));click(left+Math.clamp(W-Math.clamp(W*35/100,108,330)-(left-x)-55,1,W),y+10);}
    if(t==52)click(left+14,y+53);
    if(t==55){
        check(Wardrobe.equipped("Tester")!=null&&Wardrobe.equipped("Other")==null);
        MeterAudit.shot(mc,"public");
    }
    if(t==57)Themes.preset=3;
    if(t==60)MeterAudit.shot(mc,"wardrobe");
    if(t==63)Themes.preset=2;
    if(t==65){w.selected=1;w.angle=28;Wardrobe.sync(w.current().id());}
    if(t==85){check(w.current().id().equals(w.wearing()));MeterAudit.shot(mc,"personal");}
    if(t==95){w.selected=2;Wardrobe.sync(w.current().id());}
    if(t==115){check(!w.current().id().equals(w.wearing())&&Wardrobe.message.contains("Нет доступа"));mc.gui.setScreen(null);}
    if(t==125)MeterAudit.shot(mc,"equipped");
    if(t==135)Wardrobe.sync("");
    if(t==155){check(Wardrobe.equipped("Tester")==null);MeterAudit.shot(mc,"removed");}
    if(t==163){Themes.preset=5;Themes.customAccent=0x7541ac;Themes.customPanel=0xf2edff;}
    if(t==165){mc.gui.setScreen(w);w.entering=true;w.input=java.nio.file.Files.readString(java.nio.file.Path.of("mock-code.txt")).replace("-","");}
    if(t==180)MeterAudit.shot(mc,"voucher");
    if(t==190)w.activate();
    if(t==220){check(!w.entering&&w.selected==2&&w.current().available()&&w.current().id().equals(w.wearing()));MeterAudit.shot(mc,"activated");}
    if(t==221)Themes.preset=4;
    if(t==222){w.wings=true;w.angle=0;}
    if(t==235)MeterAudit.shot(mc,"elytra");
    if(t==240){mc.gui.setScreen(null);mc.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA));}
    if(t==246)MeterAudit.shot(mc,"flight");
    if(t==225){Wardrobe.sync(null,java.nio.file.Files.readString(java.nio.file.Path.of("mock-code.txt")));}
    if(t==250){check(Wardrobe.message.contains("использован"));mc.gui.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true));}
    if(t==264)MeterAudit.shot(mc,"pause");
    if(t==265){MenuStyle.open(mc.gui.screen());}
    if(t==266){Themes.preset=3;MenuStyle.mask=MenuStyle.ALL;}
    if(t==268)MeterAudit.shot(mc,"styleEditor");
    if(t==270)mc.gui.screen().onClose();
    if(t>=271)t-=5;else if(t>=265)return;
    if(t==268)MeterAudit.shot(mc,"pauseViolet");
    if(t==270){
        Themes.preset=0;
        var pause=mc.gui.screen();
        var buttons=net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(pause).stream()
            .filter(a->a.getMessage().getString().equals(net.minecraft.network.chat.Component.translatable("flow.cape.upload").getString())).toList();
        check(buttons.size()==1);
        var btn=buttons.getFirst();
        check(btn.getWidth()>20);
        var clickEvent=new net.minecraft.client.input.MouseButtonEvent(btn.getRight()-5,btn.getY()+4,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));
        System.out.println("WARDROBE BUTTON "+pause.mouseClicked(clickEvent,false)+" screen="+mc.gui.screen());
    }
    if(t==274){
        check(mc.gui.screen() instanceof Wardrobe opened&&opened.parent instanceof net.minecraft.client.gui.screens.PauseScreen&&opened.isPauseScreen());
    }
    if(t==277)mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE,0,0));
    if(t==285){
        check(mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen);
        mc.gui.setScreen(null);
        KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_Y,0,0)));
    }
    if(t==290){
        check(mc.gui.screen() instanceof SettingsMenu);
        mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_Y,0,0));
        check(mc.gui.screen()==null);
        System.out.println("IFLOW WARDROBE SHORTCUT PASS");mc.stop();
    }
 }
}












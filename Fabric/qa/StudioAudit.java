package ru.codex.inventoryfade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.*;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.*;
import java.util.*;
import net.fabricmc.fabric.api.client.screen.v1.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static ru.codex.inventoryfade.InventoryTools.*;
class StudioAudit {
 static void input(Object invoker,Object... args)throws Exception{
    for(var method:invoker.getClass().getInterfaces()[0].getMethods())if(method.getParameterCount()==args.length){
        check(Boolean.FALSE.equals(method.invoke(invoker,args)),method.getName());return;
    }
    throw new AssertionError("no input");
 }
 static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 static MouseButtonEvent mouse(InventoryStudio s,int x,int y){return new MouseButtonEvent(s.x()+x,s.y()+27+y,new MouseButtonInfo(MOUSE_BUTTON_LEFT,0));}
 static void tick(Minecraft mc,int t)throws Exception{
    var diamond=new ItemStack(Items.DIAMOND,5);
    if(t==20){
        load(new Properties());
        var s=new InventoryStudio(null);mc.gui.setScreen(s);
        s.mouseClicked(mouse(s,30,92),false);s.mouseReleased(mouse(s,30,150));
        s.mouseClicked(mouse(s,30,30),false);s.mouseReleased(mouse(s,65,30));
        check(flip&&rows.equals("3120"),"drag");
        style=3;same=true;
        var p=new Properties();save(p);load(new Properties());load(p);
        check(flip&&style==3&&same&&search,"prefs");
        mc.gui.setScreen(new InventoryStudio(null));var file=java.nio.file.Path.of("example.gif");ArtAudit.gif(file,160,100,false);
        var art=InventoryArt.INSTANCE;art.choose(77,file);check(art.file.startsWith("inventory/"),"gif "+art.error);art.ready();
        mc.player.getInventory().setItem(0,diamond);
        mc.player.getInventory().setItem(9,new ItemStack(Items.APPLE));
    }
    if(t==35)MeterAudit.shot(mc,"studio");
    if(t==45){
        check(InventoryArt.INSTANCE.ready(),"gif decode");InventoryArt.INSTANCE.enabled=false;var screen=new InventoryScreen(mc.player);mc.gui.setScreen(screen);
        var menu=screen.getMenu();check(menu.getSlot(36).y==84&&menu.getSlot(5).x==59,"layout "+menu.getSlot(36).y);
        
        check(!Extras.key(screen,new KeyEvent(KEY_F,0,MOD_CONTROL)),"old shortcut");
    }
    if(t==60)MeterAudit.shot(mc,"layout");
    if(t==70){
        var field=ChestPreview.class.getDeclaredField("cache");field.setAccessible(true);
        var map=(Map)field.get(null);
        map.put(new ChestPreview.Target(mc.player.blockPosition(),net.minecraft.world.level.block.Blocks.CHEST,27),new ChestPreview.Snapshot(List.of(diamond,new ItemStack(Items.APPLE))));
        Extras.key((InventoryScreen)mc.gui.screen(),new KeyEvent(KEY_H,0,MOD_CONTROL));
        Extras.query="diamond";check(Extras.history&&matches(diamond)&&!matches(new ItemStack(Items.APPLE)),"history");
    }
    if(t==85)MeterAudit.shot(mc,"history");
    if(t==95){
        mc.gui.setScreen(null);check(mc.player.inventoryMenu.getSlot(36).y==142,"restore");
        style=0;
        var storage=new net.minecraft.world.SimpleContainer(54);
        storage.setItem(0,diamond);storage.setItem(1,new ItemStack(Items.APPLE));
        var menu=net.minecraft.world.inventory.ChestMenu.sixRows(12,mc.player.getInventory(),storage);
        mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.ContainerScreen(menu,mc.player.getInventory(),net.minecraft.network.chat.Component.literal("Большой сундук")));
    }
    if(t==110){check(ChestSearch.w==14,"lens");MeterAudit.shot(mc,"chest");}
    if(t==115){
        var screen=mc.gui.screen();
        input(ScreenMouseEvents.allowMouseClick(screen).invoker(),screen,new MouseButtonEvent(ChestSearch.x+4,ChestSearch.y+4,new MouseButtonInfo(MOUSE_BUTTON_LEFT,0)));
        check(ChestSearch.w>14&&ChestSearch.field.isFocused(),"expand");for(char c:"diamond".toCharArray()){
            var ev=new FlowFabric.FlowEvent(screen,null);ev.character=new CharacterEvent(c);InventoryFade.Client.typed(ev);
        }
        check(Extras.query.equals("diamond")&&matches(diamond)&&!matches(new ItemStack(Items.APPLE)),"search");
    }
    if(t==127)MeterAudit.shot(mc,"find");
    if(t==134){
        check(ChestSearch.click(mc.gui.screen(),new MouseButtonEvent(ChestSearch.x+4,ChestSearch.y+4,new MouseButtonInfo(MOUSE_BUTTON_RIGHT,0)))&&Extras.query.isEmpty(),"clear");
        InventoryFade.Client.compactButtons=true;
    }
    if(t==143){check(ChestSearch.w==10,"compact lens");MeterAudit.shot(mc,"compact");}
    if(t==145){style=3;InventoryFade.Client.compactButtons=false;}
    if(t==153)MeterAudit.shot(mc,"lagoon");
    if(t==156){
        var ev=new FlowFabric.FlowEvent(mc.gui.screen(),null);ev.lines=new ArrayList<>();ev.stack=diamond;
        InventoryFade.ModBusEvents.itemTooltip(ev);
        check(ev.lines.size()==1&&ev.lines.getFirst().getString().endsWith(" 5"),"tooltip "+ev.lines);
        Themes.preset=3;var editor=new InventoryFade.Client.HudEditorScreen();mc.gui.setScreen(editor);editor.page=2;
        int original=Extras.editing;
        var field=SettingsMenu.class.getDeclaredField("registry");
        field.setAccessible(true);
        var registered=((Map<?,?>)field.get(editor)).keySet();
        for(int panel=0;panel<4;panel++){
            Extras.editing=panel;
            for(int tab=0;tab<15;tab++){
                editor.page=tab;
                var ids=editor.visible();
                for(int id:ids)check(registered.contains(id),"missing setting "+id+" tab "+tab);
                if(tab==14)check(ids.contains(2040)&&ids.contains(panel==0?2000:201+(panel-1)*41+40),"theme controls "+panel);
            }
        }
        Extras.editing=original;editor.page=2;
        System.out.println("IFLOW SETTINGS PASS");
    }
    if(t==165)MeterAudit.shot(mc,"menu");
    if(t==170){
        for(String axis:List.of("xpos","ypos")){
            var field=net.minecraft.client.MouseHandler.class.getDeclaredField(axis);
            field.setAccessible(true);field.setDouble(mc.mouseHandler,1.0);
        }
    }
    if(t==170)((InventoryFade.Client.HudEditorScreen)mc.gui.screen()).page=0;
    if(t>=170&&t<220){
        Themes.preset=(t-170)/10;
        if(t%10==8)MeterAudit.shot(mc,"skin"+Themes.preset);
    }
    if(t==220)Themes.preset=3;
    if(t==222){
        var e=(InventoryFade.Client.HudEditorScreen)mc.gui.screen();
        double scale=Math.min(1.35,Math.min((e.width-10.0)/550,(e.height-10.0)/300));
        e.panel(null,e.width/2-10*scale,e.height/2+10*scale);
        check(e.page==1,"scaled tile");
        e.panel(null,e.width/2-235*scale,e.height/2-102*scale);
        check(e.page==2,"scaled sidebar");
        var reg=SettingsMenu.class.getDeclaredField("registry");reg.setAccessible(true);
        var setting=(SettingsMenu.Setting)((Map)reg.get(e)).get(39);
        int before=setting.get().getAsInt();
        e.panel(null,e.width/2+40*scale,e.height/2+35*scale);
        e.dragMenu(e.width/2+100*scale,e.height/2+35*scale);e.releaseMenu();
        check(setting.get().getAsInt()!=before,"slider");
        setting.set().accept(before);
        e.panel(null,e.width/2-232*scale,e.height/2-137*scale);
        var toggle=(SettingsMenu.Setting)((Map)reg.get(e)).get(0);
        int initial=toggle.get().getAsInt();
        for(int k=0;k<2;k++){
            e.panel(null,e.width/2+175*scale,e.height/2-115*scale);
            check(toggle.get().getAsInt()==(k==0?1-initial:initial),"toggle");
        }
        check(e.searchClick(new MouseButtonEvent(e.width/2+55*scale,e.height/2-137*scale,new MouseButtonInfo(MOUSE_BUTTON_LEFT,0)),false),"search focus");
        for(char c:"инвентарь".toCharArray())e.charTyped(new CharacterEvent(c));
        var query=SettingsMenu.class.getDeclaredField("query");query.setAccessible(true);
        check("инвентарь".equals(query.get(e)),"search query");
    }
    if(t==230)MeterAudit.shot(mc,"crimson-search");
    if(t==235){
        System.out.println("IFLOW STUDIO PASS");mc.stop();
    }
 }
}









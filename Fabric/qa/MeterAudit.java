package ru.codex.inventoryfade;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import static ru.codex.inventoryfade.InventoryFade.Client.*;

class MeterAudit {
    static void shot(Minecraft mc,String name){
        Screenshot.grab(mc.gameDirectory,name+".png",mc.gameRenderer.mainRenderTarget(),1,c->System.out.println(c.getString()));
    }
    static void vertical(boolean enabled){
        for(String field:new String[]{"foodVertical","armorVertical","healthVertical"}){
            try{
                var f=InventoryFade.Client.class.getDeclaredField(field);
                f.setAccessible(true);f.setBoolean(null,enabled);
            }catch(Exception e){throw new AssertionError(e);}
        }
    }
    static void tick(Minecraft mc,int t){
        if(t==15){
            vertical(false);
            var p=mc.player.connection;
            p.sendCommand("gamerule send_command_feedback false");
            p.sendCommand("item replace entity @s armor.head with minecraft:diamond_helmet");
            p.sendCommand("item replace entity @s armor.chest with minecraft:netherite_chestplate");
            p.sendCommand("item replace entity @s armor.legs with minecraft:diamond_leggings");
            p.sendCommand("item replace entity @s armor.feet with minecraft:netherite_boots");
            MeterColors.saturation=MeterColors.customHealth=MeterColors.customFood=true;
            MeterColors.armorMode=2;MeterColors.outline=0xffe040;
            MeterColors.health=0xff459d;MeterColors.food=0x54b9ff;
            MeterColors.armor=0x5ddb75;
            var snapshot=currentLayout();
            MeterColors.armorMode=0;MeterColors.food=0;
            snapshot.setProperty("hud.chat.visible","false");
            restoreProfile(snapshot);
            if(MeterColors.armorMode!=2||MeterColors.food!=0x54b9ff||!MeterColors.saturation)throw new AssertionError("meter restore");
        }
        if(t>16){
            mc.player.getFoodData().setSaturation(7);
            mc.player.getFoodData().setFoodLevel(17);
        }
        if(t==60){
            if(mc.player.getArmorValue()!=20||MeterColors.points[2]!=0x34e8dc||MeterColors.points[3]!=0x846a87||
                MeterColors.points[10]!=0x846a87||MeterColors.points[11]!=0x34e8dc||MeterColors.points[17]!=0x846a87)
                throw new AssertionError("mixed armor "+java.util.Arrays.toString(MeterColors.points));
            if(MeterColors.rimWidth(7,3)!=5||MeterColors.rimWidth(7,4)!=0)throw new AssertionError("rim");
            shot(mc,"equipment");
        }
        if(t==70){vertical(true);MeterColors.armorMode=1;}
        if(t==90)shot(mc,"vertical");
        if(t==100){vertical(false);MeterColors.armorMode=0;MeterColors.customHealth=MeterColors.customFood=false;}
        if(t==115)shot(mc,"default");
        if(t==125){
            var editor=new HudEditorScreen();mc.setScreenAndShow(editor);editor.page=7;editor.offset=6;
        }
        if(t==135||t==144){
            var e=mc.gui.screen();
            int x=t==135?e.width-58:e.width/2;
            int y=t==135?39:(e.height-82)/2+64;
            e.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x,y,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0)),false);
        }
        if(t==140)shot(mc,"settings");
        if(t==150&&MeterColors.armorMode!=2)throw new AssertionError("armor dropdown");
        if(t==155){System.out.println("IFLOW METERS COLOR PASS");mc.stop();}
    }
}


package ru.codex.inventoryfade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.*;
import static ru.codex.inventoryfade.InventoryFade.Client.*;

class ButtonAudit {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void click(ContainerScreen s,int i){
        int x=CompactButtons.x(s,i)+5,y=CompactButtons.y(s,i)+5;
        var m=new MouseButtonEvent(x,y,new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));
        var e=new FlowFabric.FlowEvent(s,m);
        InventoryFade.ModBusEvents.containerPressed(e);
        check(e.canceled&&CompactButtons.tracking(s,m.button()),"press "+i);
        var up=new FlowFabric.FlowEvent(s,m);
        InventoryFade.ModBusEvents.containerReleased(up);
        check(up.canceled&&!CompactButtons.tracking(s,m.button()),"release "+i);
    }
    static void tick(Minecraft mc,int t){
        if(t==15){
            compactButtons=true;
            var server=mc.getSingleplayerServer();
            var uuid=mc.player.getUUID();
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(uuid);
                p.getInventory().setItem(1,new ItemStack(Items.APPLE,3));
                var chest=new SimpleContainer(54);
                chest.setItem(5,new ItemStack(Items.APPLE,4));
                chest.setItem(10,new ItemStack(Items.STONE,9));
                chest.setItem(26,new ItemStack(Items.DIRT,2));
                p.openMenu(new SimpleMenuProvider((id,inv,player)->ChestMenu.sixRows(id,inv,chest),Component.literal("Large Chest")));
            });
        }
        if(t<45)return;
        if(!(mc.gui.screen() instanceof ContainerScreen s))throw new AssertionError("no chest");
        var menu=s.getMenu();
        if(t==45){
            for(int i=0;i<5;i++){
                int x=CompactButtons.x(s,i),y=CompactButtons.y(s,i);
                check(CompactButtons.hit(s,x+9,y+9)==i,"hit");
                for(var slot:menu.slots){
                    var a=(ru.codex.inventoryfade.mixin.ContainerAccess)s;
                    int sx=a.flow$getLeftPos()+slot.x,sy=a.flow$getTopPos()+slot.y;
                    check(x+10<=sx||x>=sx+16||y+10<=sy||y>=sy+16,"overlap");
                }
            }
            click(s,0);
        }
        if(t==55){check(menu.getSlot(1).hasItem(),"sort");click(s,1);}
        if(t==65){check(menu.getSlot(9).hasItem()&&!menu.getSlot(1).hasItem(),"columns");click(s,2);}
        if(t==75){check(menu.getSlot(1).hasItem()&&!menu.getSlot(9).hasItem(),"rows");click(s,4);}
        if(t==85){check(menu.getContainer().countItem(Items.APPLE)==7,"up");mc.player.connection.sendCommand("give @s minecraft:apple 1");}
        if(t==90){click(s,3);}
        if(t==95){
            check(menu.getCarried().isEmpty(),"cursor");
            check(menu.getContainer().countItem(Items.APPLE)==0,"down");
            var p=currentLayout();
            compactButtons=false;
            check(!CompactButtons.active(s),"legacy");
            restoreProfile(p);
            check(CompactButtons.active(s),"restore");
            compactButtons=false;
        }
        if(t==105){System.out.println("IFLOW COMPACT PASS");mc.player.closeContainer();mc.stop();}
    }
}


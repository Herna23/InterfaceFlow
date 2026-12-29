package ru.codex.inventoryfade;

import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import static ru.codex.inventoryfade.InventoryFade.Client.*;

final class ContainerAudit {
    private static final List<WeakReference<Object>> screens=new ArrayList<>();
    private static final List<WeakReference<Object>> menus=new ArrayList<>();
    private static int shown,correct;
    private static volatile int balanced,special;
    private static volatile int fuelSlot,inputSlot;
    private static long sortTime;
    private static final int CYCLES=16, INTERVAL=25;

    // Deliberately not a ContainerScreen. Uses the standard menu behind a different screen.
    private static final class AlternateScreen extends AbstractContainerScreen<ChestMenu> {
        AlternateScreen(ChestMenu menu,Inventory inventory){
            super(menu,inventory,Component.literal("Storage QA"),176,222);
        }
    }

    private static AbstractContainerMenu create(int type,int id,Inventory inv){
        return switch(type){
            case 1 -> new HopperMenu(id,inv);
            case 2 -> new DispenserMenu(id,inv);
            case 3 -> new ShulkerBoxMenu(id,inv);
            case 4 -> new CraftingMenu(id,inv);
            case 5 -> new FurnaceMenu(id,inv);
            case 6 -> new BlastFurnaceMenu(id,inv);
            case 7 -> new SmokerMenu(id,inv);
            default -> {
                var storage=new SimpleContainer(54);
                for(int i=0;i<54;i++){
                    var stack=new ItemStack(Items.STONE,64);
                    stack.set(DataComponents.CUSTOM_NAME,Component.literal("QA"+(153-i)));
                    storage.setItem(i,stack);
                }
                yield ChestMenu.sixRows(id,inv,storage);
            }
        };
    }

    static void tick(Minecraft mc,int tick){
        if(tick>=CYCLES*INTERVAL){
            if(tick==CYCLES*INTERVAL+5)System.gc();
            if(tick==CYCLES*INTERVAL+25){
                System.out.println("IFLOW SPECIAL "+special);
                System.out.println("IFLOW MENUS "+shown+" "+correct+" "+balanced);
                System.out.println("IFLOW RELEASED "+screens.stream().filter(r->r.get()==null).count()+" "+menus.stream().filter(r->r.get()==null).count());
                System.out.println("IFLOW SORT_NS "+sortTime);
                mc.stop();
            }
            return;
        }
        int cycle=tick/INTERVAL,stage=tick%INTERVAL;
        var server=mc.getSingleplayerServer();
        var uuid=mc.player.getUUID();
        if(stage==0){
            server.execute(()->{
                var player=server.getPlayerList().getPlayer(uuid);
                if(player!=null&&cycle>=1&&cycle<=7){
                    var inv=player.getInventory();
                    fuelSlot=inv.getFreeSlot();
                    if(fuelSlot>=0)inv.setItem(fuelSlot,new ItemStack(Items.COAL,2));
                    if(cycle>=5){
                        inputSlot=inv.getFreeSlot();
                        if(inputSlot>=0)inv.setItem(inputSlot,new ItemStack(cycle==7?Items.BEEF:Items.RAW_IRON,3));
                    }
                }
                if(player!=null)player.openMenu(new SimpleMenuProvider((id,inv,p)->create(cycle,id,inv),Component.literal("QA "+cycle)));
            });
        }
        if(stage==8&&mc.gui.screen() instanceof AbstractContainerScreen<?> screen){
            shown++;
            screens.add(new WeakReference<>(screen));
            menus.add(new WeakReference<>(screen.getMenu()));
            if(isSupportedContainer(screen)==(cycle<4||cycle>7))correct++;
            if(cycle==0&&screen.getMenu() instanceof ChestMenu menu){
                var other=new AlternateScreen(menu,mc.player.getInventory());
                if(!isSupportedContainer(other))throw new IllegalStateException("Alternate storage not recognized");
                order=0;reverse=false;pins.clear();
                long start=System.nanoTime();
                sortScreen(other);
                sortTime=System.nanoTime()-start;
                var anim=new InventoryMotion();
                for(int i=0;i<200;i++)anim.update(menu,i,0,0,0);
                long[] costs=new long[2000];
                for(int i=0;i<costs.length;i++){
                    long t=System.nanoTime();
                    anim.update(menu,i,0,0,0);
                    costs[i]=System.nanoTime()-t;
                }
                Arrays.sort(costs);
                System.out.println("IFLOW UPDATE_NS "+costs[1000]+" "+costs[1900]);
            }
            if(cycle>=1&&cycle<=7){
                draggedSlots.clear();
                for(Slot slot:screen.getMenu().slots){
                    if(slot.container!=mc.player.getInventory())continue;
                    int pos=slot.getContainerSlot();
                    if(pos!=fuelSlot&&!(cycle>=5&&pos==inputSlot))continue;
                    int x=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getLeftPos()+slot.x+7,y=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getTopPos()+slot.y+7;
                    moveAlongDragPath(screen,x,y,x+1,y);
                }
                draggedSlots.clear();
            }
            if(cycle==8&&screen.getMenu() instanceof ChestMenu menu){
                Slot start=menu.slots.get(0);
                int x=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getLeftPos()+start.x+2,y=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getTopPos()+start.y+8;
                draggedSlots.clear();
                moveAlongDragPath(screen,x,y,x+18*5,y);
                moveAlongDragPath(screen,x+18*5,y,x,y);
                draggedSlots.clear();
            }
        }
        if(stage==17&&cycle>=1&&cycle<=7){
            server.execute(()->{
                var player=server.getPlayerList().getPlayer(uuid);
                if(player==null)return;
                var menu=player.containerMenu;
                var fuel=menu.slots.get(cycle>=4?1:0).getItem();
                boolean ok=menu.getCarried().isEmpty()&&fuel.is(Items.COAL)&&fuel.getCount()==2;
                if(cycle>=5){
                    var input=menu.slots.get(0).getItem();
                    ok&=input.is(cycle==7?Items.BEEF:Items.RAW_IRON)&&input.getCount()==3&&menu.slots.get(2).getItem().isEmpty();
                }
                if(!ok)System.out.println("Route mismatch "+cycle+" "+menu.slots.get(0).getItem()+" / "+menu.slots.get(1).getItem()+" / "+menu.slots.get(2).getItem());
                if(ok)special++;
                System.out.println("IFLOW ROUTE "+cycle+" "+ok);
            });
        }
        if(stage==17&&(cycle==0||cycle==8)){
            server.execute(()->{
                var player=server.getPlayerList().getPlayer(uuid);
                if(player==null||!(player.containerMenu instanceof ChestMenu menu))return;
                var storage=menu.getContainer();
                boolean ok=menu.getCarried().isEmpty();
                for(int i=0;i<54;i++){
                    ItemStack stack=storage.getItem(i);
                    if(cycle==8&&i<6){ok&=stack.isEmpty();continue;}
                    ok&=stack.is(Items.STONE)&&stack.getCount()==64&&stack.getHoverName().getString().equals("QA"+(cycle==0?100+i:153-i));
                }
                if(cycle==8)ok&=player.getInventory().countItem(Items.STONE)==384;
                if(ok)balanced++;
                System.out.println("IFLOW BALANCE "+cycle+" "+ok);
            });
        }
        if(stage==21&&mc.gui.screen() instanceof AbstractContainerScreen<?>)mc.player.closeContainer();
    }
}


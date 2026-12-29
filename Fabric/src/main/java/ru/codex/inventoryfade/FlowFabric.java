package ru.codex.inventoryfade;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import ru.codex.inventoryfade.InventoryFade.*;

public final class FlowFabric implements ClientModInitializer {
    public static final class FlowEvent {
        Screen screen;
        MouseButtonEvent mouse;
        CharacterEvent character;
        KeyEvent key;
        double x,y,dx,dy;
        Identifier id;
        GuiGraphicsExtractor graphics;
        ItemStack stack;
        List<Component> lines;
        InteractionHand hand;
        boolean canceled;
        FlowEvent(Screen s, MouseButtonEvent m) {
            screen=s; mouse=m;
            if(m!=null){x=m.x();y=m.y();}
        }
        FlowEvent(Identifier name,GuiGraphicsExtractor g){id=name;graphics=g;}
        Screen getScreen(){return screen;}
        int getButton(){return mouse.button();}
        int getMouseButton(){return mouse.button();}
        MouseButtonEvent getMouseButtonEvent(){return mouse;}
        double getMouseX(){return x;}
        double getMouseY(){return y;}
        double getDragX(){return dx;}
        double getDragY(){return dy;}
        double getScrollDeltaY(){return dy;}
        KeyEvent getKeyEvent(){return key;}
        CharacterEvent getCharacterEvent(){return character;}
        Identifier getName(){return id;}
        GuiGraphicsExtractor getGuiGraphics(){return graphics;}
        void setCanceled(boolean value){canceled=value;}
        ItemStack getItemStack(){return stack;}
        List<Component> getToolTip(){return lines;}
        boolean isAttack(){return hand==null;}
        boolean isUseItem(){return hand!=null;}
        InteractionHand getHand(){return hand;}
    }
    public static boolean prevent(InteractionHand hand){
        var e=new FlowEvent((Screen)null,null);
        e.hand=hand;
        Client.armUse(e);
        return e.canceled;
    }
    @Override public void onInitializeClient(){
        ModBusEvents.registerKeys();
        AppleSkinCompat.register();
        ModBusEvents.registerHudLayers();
        ChestPreview.register();
        UseBlockCallback.EVENT.register((player,level,hand,hit)->{
            if(player==Minecraft.getInstance().player) ChestPreview.clicked(hit.getBlockPos());
            return InteractionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(OwnerCape::tick); ClientTickEvents.END_CLIENT_TICK.register(mc->Client.clientTick());
        ItemTooltipCallback.EVENT.register((stack,context,flag,lines)->{
            var e=new FlowEvent((Screen)null,null);
            e.stack=stack;e.lines=lines;ModBusEvents.itemTooltip(e);
        });
        ScreenEvents.AFTER_INIT.register((mc,screen,w,h)->{
            if(screen instanceof net.minecraft.client.gui.screens.PauseScreen pause && pause.showsPauseMenu()){
                WardrobeButton.add(pause,w,h);
            }
            MenuStyle.attach(screen,w,h);
            if(screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen inventory){
                InventoryTools.layout(inventory);
                ScreenEvents.remove(screen).register(s->InventoryTools.restore());
            }
            ScreenMouseEvents.allowMouseClick(screen).register((s,m)->{
                if(Extras.history&&s==Extras.searchScreen)return false;
                if(ChestSearch.click(s,m))return false;
                var e=new FlowEvent(s,m); ModBusEvents.containerPressed(e);
                if(!e.canceled)ModBusEvents.hudEditorPressed(e);return !e.canceled;
            });
            ScreenMouseEvents.allowMouseRelease(screen).register((s,m)->{
                if(Extras.history&&s==Extras.searchScreen)return false;
                var e=new FlowEvent(s,m); ModBusEvents.containerReleased(e);
                if(!e.canceled)ModBusEvents.hudEditorReleased(e);return !e.canceled;
            });
            ScreenMouseEvents.allowMouseDrag(screen).register((s,m,x,y)->{
                var e=new FlowEvent(s,m);e.dx=x;e.dy=y; ModBusEvents.containerDragged(e);
                if(!e.canceled)ModBusEvents.hudEditorDragged(e);return !e.canceled;
            });
            ScreenMouseEvents.allowMouseScroll(screen).register((s,x,y,horizontal,vertical)->{
                var e=new FlowEvent(s,null);e.x=x;e.y=y;e.dy=vertical;
                ModBusEvents.containerScrolled(e);return !e.canceled;
            });
            ScreenKeyboardEvents.allowKeyPress(screen).register((s,k)->{
                var e=new FlowEvent(s,null);e.key=k;ModBusEvents.sortKeyPressed(e);return !e.canceled;
            });
            ScreenKeyboardEvents.allowCharType(screen).register((s,c)->{
                var e=new FlowEvent(s,null);e.character=c;Client.typed(e);return !e.canceled;
            });
            ScreenEvents.remove(screen).register(s->Client.closing(new FlowEvent(s,null)));
            ScreenEvents.afterForeground(screen).register((s,g,x,y,t)->{
                var e=new FlowEvent(s,null);e.graphics=g;e.x=x;e.y=y;ModBusEvents.renderContainerExtras(e);
            });
        });
        var order=new HudOrder();
        HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath("inventoryfade","begin"),order::clear);
        for(var id:List.of(VanillaHudElements.HOTBAR,VanillaHudElements.HEALTH_BAR,
            VanillaHudElements.FOOD_BAR,VanillaHudElements.ARMOR_BAR,VanillaHudElements.INFO_BAR,
            VanillaHudElements.EXPERIENCE_LEVEL,VanillaHudElements.INFO_BAR_FOREGROUND,
            VanillaHudElements.CHAT,VanillaHudElements.MOB_EFFECTS,
            Identifier.fromNamespaceAndPath("inventoryfade","durability"),
            Identifier.fromNamespaceAndPath("inventoryfade","held_item"))){
            HudElementRegistry.replaceElement(id,layer->order.wrap(id,layer));
        }
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("inventoryfade","ordered"),order::draw);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("inventoryfade","pickup"),(g,t)->Client.notice(g,false));
        
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("inventoryfade","side"),(g,t)->Client.renderSideInventory(new FlowEvent(null,g)));
    }
}














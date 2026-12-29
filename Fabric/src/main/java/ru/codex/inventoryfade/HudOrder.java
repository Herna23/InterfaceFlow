package ru.codex.inventoryfade;

import java.util.ArrayList;
import java.util.EnumMap;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import ru.codex.inventoryfade.InventoryFade.Client;
import ru.codex.inventoryfade.InventoryFade.Client.Part;
import ru.codex.inventoryfade.FlowFabric.FlowEvent;

// Only collect callbacks that Fabric selected for this frame. Keep all three
// experience callbacks in their original relative order within the XP group.
final class HudOrder {
    private final EnumMap<Part,ArrayList<HudElement>> pending=new EnumMap<>(Part.class);
    HudOrder(){
        for(Part part:Part.values()) pending.put(part,new ArrayList<>(3));
    }
    void clear(GuiGraphicsExtractor g,DeltaTracker t){
        for(var entries:pending.values()) entries.clear();
    }
    HudElement wrap(Identifier id,HudElement layer){
        var bucket=pending.get(Client.mapped(id));
        return (graphics,delta)->bucket.add((g,t)->{
            var e=new FlowEvent(id,g);
            Client.framePart(e);
            Client.onHotbarLayerPre(e);
            if(!e.canceled)try{layer.extractRenderState(g,t);}
            finally{Client.onHotbarLayerPost(e);}
        });
    }
    void draw(GuiGraphicsExtractor g,DeltaTracker t){
        try{
            for(var part:Client.layers){
                for(var callback:pending.get(part)) callback.extractRenderState(g,t);
            }
        }finally{clear(g,t);}
    }
}

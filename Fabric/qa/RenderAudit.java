package ru.codex.inventoryfade;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import static ru.codex.inventoryfade.InventoryFade.Client.*;

public class RenderAudit {
    static int frames,shown,suppressed,seen,passed;
    static final List<Part> order=new ArrayList<>();
    public static void layer(FlowFabric.FlowEvent e){order.add(mapped(e.getName()));}
    public static void finish(){
        if(order.contains(Part.HEALTH)&&order.contains(Part.HOTBAR)){
            int last=-1;
            for(Part p:order){
                int rank=layers.indexOf(p);
                if(rank<last)throw new AssertionError("HUD "+order+" vs "+layers);
                last=rank;
            }
            if(frames++==0)System.out.println("IFLOW DRAW "+order);
        }
        order.clear();
    }
    public static void armor(Object state,boolean before){
        if(state instanceof AvatarRenderState a && Minecraft.getInstance().player!=null &&
            a.id==Minecraft.getInstance().player.getId()){
            if(before)seen++;else passed++;
        }
    }
    static void tick(Minecraft mc,int tick){
        if(tick==15){
            mc.player.connection.sendCommand("item replace entity @s armor.chest with minecraft:diamond_chestplate");
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            hideOwnArmor=false;
            layers.remove(Part.HEALTH);layers.add(Part.HEALTH);
            frames=seen=passed=0;
        }
        if(tick==50){
            System.out.println("IFLOW VISIBLE "+seen+" "+passed+" "+frames);
            if(seen<1||passed!=seen||frames<1||mc.player.getArmorValue()<1)throw new AssertionError("visible");
            shown=mc.player.getArmorValue();
            layers.remove(Part.HOTBAR);layers.add(Part.HOTBAR);
            hideOwnArmor=true;
            frames=seen=passed=0;
        }
        if(tick==85){
            System.out.println("IFLOW HIDDEN "+seen+" "+passed+" "+frames);
            if(seen<1||passed!=0||frames<1||mc.player.getArmorValue()!=shown)throw new AssertionError("hidden");
            System.out.println("IFLOW RENDER PASS armor="+shown);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            hideOwnArmor=false;mc.stop();
        }
    }
}

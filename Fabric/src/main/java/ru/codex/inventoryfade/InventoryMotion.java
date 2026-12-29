package ru.codex.inventoryfade;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import static ru.codex.inventoryfade.InventoryFade.Client.timing;

/** Render-only, owned by one screen. Inventory transactions and hit testing stay vanilla. */
public final class InventoryMotion {
    private static final class State {
        ItemStack previous = ItemStack.EMPTY;
        float dx, dy;
        int lost, duration;
        long started;
        float remainder(long now) {
            if (started == 0 || duration <= 0) return 0;
            float t = Math.clamp((now-started)/1e6f/duration,0f,1f);
            return 1-timing.ease(t);
        }
    }

    private State[] states = new State[0];
    private ItemStack held = ItemStack.EMPTY;
    private long now, last;
    private float handX, handY;
    private int duration;
    private boolean active;
    private long pickupStart;
    private float pickupX,pickupY;

    private static boolean same(ItemStack a,ItemStack b) {
        return !a.isEmpty() && !b.isEmpty() && ItemStack.isSameItemSameComponents(a,b);
    }

    public void update(AbstractContainerMenu menu, int mouseX,int mouseY,int left,int top) {
        duration=InventoryFade.Client.motionMillis();
        active=InventoryFade.Client.motion && timing.enabled;
        if(!active){last=pickupStart=0;held=ItemStack.EMPTY;return;}
        now=System.nanoTime();
        List<Slot> slots=menu.slots;
        boolean reset=last==0||now-last>500_000_000L||states.length!=slots.size();
        if(reset){
            states=new State[slots.size()];
            for(int i=0;i<states.length;i++)states[i]=new State();
        }
        // Match decreases to increases by item and components, never by display name.
        boolean lostAny=false;
        for(int i=0;i<states.length;i++){
            State st=states[i];
            ItemStack next=slots.get(i).getItem();
            st.lost=st.previous.getCount()-(same(st.previous,next)?next.getCount():0);
            if(st.lost>0)lostAny=true;
        }
        ItemStack carried=menu.getCarried();
        boolean changedHand=reset||!same(held,carried);
        if(changedHand){
            pickupStart=0;
            if(!reset && !carried.isEmpty() && timing.pickup>0){
                double nearest=Double.POSITIVE_INFINITY;
                for(int i=0;i<states.length;i++){
                    Slot src=slots.get(i);
                    if(states[i].lost<=0||!src.isActive()||!same(states[i].previous,carried))continue;
                    float x=src.x+left+8-mouseX,y=src.y+top+8-mouseY;
                    double distance=x*x+y*y;
                    if(distance>=nearest||distance>18*18)continue;
                    nearest=distance;
                    pickupX=x;pickupY=y;pickupStart=now;
                }
            }
        }
        int dropped=held.getCount()-(same(held,carried)?carried.getCount():0);
        for(int i=0;i<states.length;i++){
            Slot dst=slots.get(i);
            State st=states[i];
            ItemStack next=dst.getItem();
            if(ItemStack.matches(st.previous,next))continue;
            int gain=next.getCount()-(same(st.previous,next)?st.previous.getCount():0);
            st.started=0;
            st.duration=duration;
            if(!reset&&dst.isActive()&&gain>0){
                if(dropped>0&&same(held,next)){
                    st.duration=timing.ms(timing.place);
                    st.dx=handX-8-left-dst.x;
                    st.dy=handY-8-top-dst.y;
                    st.started=now;
                    dropped-=gain;
                }else if(lostAny){
                    for(int j=0;j<states.length;j++){
                        State src=states[j];
                        Slot origin=slots.get(j);
                        if(src.lost<=0||!origin.isActive()||!same(src.previous,next))continue;
                        st.dx=origin.x-dst.x;
                        st.dy=origin.y-dst.y;
                        src.lost-=gain;
                        st.started=now;
                        break;
                    }
                }
            }
        }
        for(int i=0;i<states.length;i++){
            ItemStack current=slots.get(i).getItem();
            if(!ItemStack.matches(current,states[i].previous))states[i].previous=current.copy();
        }
        if(changedHand){
            handX=mouseX;handY=mouseY;
        }else{
            // Frame-rate independent easing, bounded to less than half a slot.
            int lag=InventoryFade.Client.dragSmoothing();
            float tail=lag==0?0:(float)Math.exp(-(now-last)/1e6/lag);
            float dx=(handX-mouseX)*tail,dy=(handY-mouseY)*tail;
            float limit=(float)(7/Math.max(7,Math.hypot(dx,dy)));
            handX=mouseX+dx*limit;
            handY=mouseY+dy*limit;
        }
        if(!ItemStack.matches(held,carried))held=carried.copy();
        last=now;
    }

    public boolean moveSlot(GuiGraphicsExtractor g,Slot slot){
        if(!active||slot.index<0||slot.index>=states.length)return false;
        State st=states[slot.index];
        float weight=st.remainder(now);
        if(weight<=0)return false;
        g.pose().pushMatrix();
        g.pose().translate(Math.round(st.dx*weight),Math.round(st.dy*weight));
        return true;
    }

    public boolean moveHand(GuiGraphicsExtractor g,int x,int y){
        if(!active||held.isEmpty())return false;
        float weight=pickupStart==0?0:1-timing.elapsed((now-pickupStart)/1e6f,timing.pickup);
        if(weight==0)pickupStart=0;
        float dx=handX-x+pickupX*weight,dy=handY-y+pickupY*weight;
        float limit=(float)(7/Math.max(7,Math.hypot(dx,dy)));
        if(dx==0&&dy==0)return false;
        g.pose().pushMatrix();
        g.pose().translate(dx*limit,dy*limit);
        return true;
    }
}


package ru.codex.inventoryfade;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.tags.ItemTags;
import java.util.*;
import static ru.codex.inventoryfade.InventoryFade.Client.*;

public final class Extras {
    static final int[] initial={0,0,0,0,1,0,0,2,0,0,1,1,0,0,0,0,0,0,2,32,0,5,2,7856077,0,20,3,80,1,1,0,0,0,0,0,1449772,1,0,0,7856077,15660543};
    static final int[] max={1,1,1,1,1,1,1,50,1,1,1,1,1,1,1,1,1,1,100,100,1,16,10,16777215,1,100,8,100,1,1,1,1,1,1,1,16777215,1,12,1,16777215,16777215};
    static final int[] v=initial.clone();
    static final Set<String> tracked=new LinkedHashSet<>(),stars=new LinkedHashSet<>();
    static boolean on(int n){return v[n]!=0;}
    static final int[] panelFields={14,15,16,17,18,19,32,33,34,24,25,26,27,28,35,38,39,40};
    static final int[][] custom={initial.clone(),initial.clone(),initial.clone()};
    static int editing;
    static void register(SettingsMenu m){
        m.add(200,"designer",1,4,1,()->editing+1,a->editing=a-1);
        for(int j=0;j<custom.length;j++){
            int[] data=custom[j];
            for(int key:panelFields){
                m.add(201+j*41+key,"extra"+key,0,max[key],initial[key],()->data[key],value->data[key]=value);
            }
        }
        for(int i=0;i<v.length;i++){
            int n=i;
            m.add(i==40?2000:160+i,"extra"+i,0,max[i],initial[i],()->v[n],a->v[n]=a);
        }
    }
    static void read(Properties props){
        Designer.read(props);
        for(int i=0;i<v.length;i++){
            try{v[i]=Math.clamp(Integer.parseInt(props.getProperty("extra."+i,""+initial[i])),0,max[i]);}
            catch(NumberFormatException bad){v[i]=initial[i];}
        }
        for(int j=0;j<custom.length;j++)for(int key:panelFields){
            try{custom[j][key]=Math.clamp(Integer.parseInt(props.getProperty("panel."+j+"."+key,""+initial[key])),0,max[key]);}
            catch(NumberFormatException bad){custom[j][key]=initial[key];}
        }
        tracked.clear();stars.clear();
        for(String id:props.getProperty("tracked","").split(","))if(!id.isBlank())tracked.add(id);
        for(String id:props.getProperty("stars","").split(","))if(!id.isBlank())stars.add(id);
    }
    static void write(Properties props){
        Designer.write(props);
        for(int i=0;i<v.length;i++)props.setProperty("extra."+i,""+v[i]);
        for(int j=0;j<custom.length;j++)for(int key:panelFields)
            props.setProperty("panel."+j+"."+key,""+custom[j][key]);
        props.setProperty("tracked",String.join(",",tracked));
        props.setProperty("stars",String.join(",",stars));
    }
    static String id(ItemStack stack){return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();}
    public static boolean favorite(ItemStack stack){return !stars.isEmpty()&&!stack.isEmpty()&&stars.contains(id(stack));}
    static Object owner;
    static int combat,mined;
    public static boolean protect(){
        var player=Minecraft.getInstance().player;
        return player!=null&&!player.isCreative()&&worn(player.getMainHandItem());
    }
    public static void minedBlock(){
        var player=Minecraft.getInstance().player;
        if(player!=null&&player.getMainHandItem().is(ItemTags.PICKAXES))mined++;
    }
    public static boolean blockInput(int id,int slot,int button,net.minecraft.world.inventory.ContainerInput action,net.minecraft.world.entity.player.Player player){
        var menu=player.containerMenu;
        if(menu.containerId!=id)return false;
        if(slot==-999&&(favorite(menu.getCarried())))return true;
        if(slot<0||slot>=menu.slots.size())return false;
        var target=menu.slots.get(slot);
        if(locked(target))return true;
        return switch(action){
            case THROW->favorite(target.getItem());
            case SWAP->on(13)&&pins.contains("p"+button);
            default->false;
        };
    }
    static Properties peaceful;
    static int combatProfile;
    static boolean combat(){return (peaceful!=null||on(8))&&combat>0;}
    static void battle(boolean allowed){
        if(peaceful!=null){
            if(allowed&&combat>0)return;
            Properties old=peaceful;peaceful=null;
            restoreProfile(old);combatProfile=0;
        }else if(allowed&&combat>0&&on(8)&&v[37]>0&&activeProfile!=v[37]&&layoutProfiles[v[37]-1]!=null){
            peaceful=currentLayout();combatProfile=v[37];
            restoreProfile(layoutProfiles[combatProfile-1]);
        }
    }
    static boolean worn(ItemStack stack){
        return on(6)&&stack.isDamageableItem()&&stack.getMaxDamage()-stack.getDamageValue()<=v[7];
    }
    static final float[] alpha=new float[9];
    static final long[] clock=new long[9];
    static boolean visible(Part p,boolean show){
        int i=p.ordinal();
        long now=System.nanoTime();
        float step=on(29)&&partMotion[i]!=2&&timing.enabled&&clock[i]!=0?Math.min(1,(now-clock[i])/170000000f):1;
        alpha[i]=Math.clamp(alpha[i]+(show?step:-step),0f,1f);
        clock[i]=now;
        return alpha[i]>0;
    }
    static void tick(Minecraft mc){
        if(owner!=mc.level){
            owner=mc.level;combat=mined=0;resetSearch();Arrays.fill(clock,0L);
        }
        if(searchScreen!=null&&mc.gui.screen()!=searchScreen)resetSearch();
        var player=mc.player;
        if(player==null||mc.level==null){battle(false);return;}
        if(player.hurtTime>0||player.getLastHurtMob()!=null&&player.tickCount-player.getLastHurtMobTimestamp()<5)combat=100;else if(combat>0)combat--;
        battle(mc.gui.screen()==null&&player.isAlive());
        if(mc.gui.screen()!=null||!mc.options.keyAttack.isDown()||!(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK){
            return;
        }
        var state=mc.level.getBlockState(hit.getBlockPos());
        if(on(5)&&!player.isCreative()&&!player.isUsingItem()&&!player.isShiftKeyDown()){
            var inv=player.getInventory();
            int chosen=inv.getSelectedSlot();
            float best=1;
            for(int j=0;j<9;j++){
                var stack=inv.getItem(j);
                if(worn(stack)||state.requiresCorrectToolForDrops()&&!stack.isCorrectToolForDrops(state))continue;
                float speed=stack.getDestroySpeed(state);
                if(speed>best||speed==best&&speed>1&&j==inv.getSelectedSlot()){best=speed;chosen=j;}
            }
            if(chosen!=inv.getSelectedSlot())inv.setSelectedSlot(chosen);
        }
    }
    static void cross(GuiGraphicsExtractor g){
        int x=g.guiWidth()/2,y=g.guiHeight()/2,d=v[22]+1,n=v[21],c=0xff000000|v[23];
        g.fill(x-d-n+1,y,x-d+1,y+1,c);g.fill(x+d,y,x+d+n,y+1,c);
        g.fill(x,y-d-n+1,x+1,y-d+1,c);g.fill(x,y+d,x+1,y+d+n,c);
    }
    static void panel(GuiGraphicsExtractor g,int x,int y,int w,int h){
        panel(g,x,y,w,h,v);
    }
    static void panel(GuiGraphicsExtractor g,int x,int y,int w,int h,int[] v){
        int r=Math.min(v[26],Math.min(w,h)/2);
        int bg=(v[27]*255/100<<24)|v[35];
        float hue=timing.enabled?System.currentTimeMillis()%100000L*v[25]/100000f:0;
        for(int j=0;j<h;j++){
            int k=Math.max(0,r-Math.min(j,h-1-j));
            int pad=r-(int)Math.round(Math.sqrt(r*r-k*k));
            int a=x+pad,b=x+w-pad,t=y+j;
            if(v[28]!=0){
                g.fill(a-2,t+4,b+3,t+5,0x10000000);
                g.fill(a-1,t+3,b+2,t+4,0x18000000);
                g.fill(a,t+2,b+1,t+3,0x22000000);
            }
            int color=v[24]!=0?java.awt.Color.HSBtoRGB(hue+.32f*j/h,.52f,1):0xff000000|v[39];
            if(v[24]==0){
                int rgb=v[39],amount=35*(h-1-j)/h;
                int red=rgb>>16,green=(rgb>>8)&255,blue=rgb&255;
                color=0xff000000|((red+(255-red)*amount/100)<<16)|((green+(255-green)*amount/100)<<8)|(blue+(255-blue)*amount/100);
            }
            g.fill(a,t,b,t+1,j==0||j==h-1?color:bg);
            g.fill(a,t,a+1,t+1,color);g.fill(b-1,t,b,t+1,color);
        }
    }
    static void hud(GuiGraphicsExtractor g){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(p==null||mc.gui.hud.isHidden()||mc.gui.screen()!=null)return;
        Designer.draw(g,false);
        closing(g);
        dashboard(g,v,null);
        for(var data:custom)dashboard(g,data,null);
    }
    static void dashboard(GuiGraphicsExtractor g,int[] v,Designer.Card box){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(v!=Extras.v&&v[14]+v[15]+v[16]+v[17]+v[32]+v[33]+v[34]==0)return;
        var lines=new ArrayList<String>();
        if(v==Extras.v&&combat())lines.add("♥ "+Math.ceil(p.getHealth())+"  ⚔ "+combat/20+"s");
        if(v==Extras.v&&on(9)&&p.getMainHandItem().is(ItemTags.PICKAXES))lines.add("⛏ "+mined);
        if(v[14]!=0){
            var data=p.getFoodData();var food=p.getMainHandItem().get(DataComponents.FOOD);
            lines.add(tr("meal")+" "+data.getFoodLevel()+(food==null?"":" +"+food.nutrition())+"   ◇ "+Math.round(data.getSaturationLevel())+(food==null?"":" +"+Math.round(food.saturation())));
        }
        if(v[15]!=0)for(var e:p.getActiveEffects()){
            int sec=e.getDuration()/20;
            lines.add(e.getEffect().value().getDisplayName().getString()+" "+(e.isInfiniteDuration()?"∞":sec/60+":"+(sec%60<10?"0":"")+sec%60));
        }
        if(v[16]!=0||v[17]!=0||v[34]!=0){
            int free=0,totems=0;
            Map<String,Integer> counts=new LinkedHashMap<>();
            Map<String,String> labels=new HashMap<>();
            for(int i=0;i<=36;i++){
                var st=p.getInventory().getItem(i==36?40:i);
                if(st.isEmpty()){if(i<36)free++;continue;}
                if(st.is(Items.TOTEM_OF_UNDYING))totems+=st.getCount();
                if(v[17]!=0&&tracked.contains(id(st))){
                    counts.merge(id(st),st.getCount(),Integer::sum);labels.put(id(st),st.getHoverName().getString());
                }
            }
            if(v[16]!=0)lines.add(tr("totems")+" × "+totems);
            if(v[17]!=0)for(String key:tracked)lines.add(labels.getOrDefault(key,key.substring(key.indexOf(':')+1))+" × "+counts.getOrDefault(key,0));
            if(v[34]!=0)lines.add(tr("free")+" "+free);
        }
        if(v[32]!=0)lines.add("XYZ  "+p.blockPosition().toShortString());
        if(v[33]!=0){long time=(mc.level.getDefaultClockTime()+6000)%24000;lines.add(String.format(Locale.ROOT,"%02d:%02d",time/1000,time%1000*60/1000));}
        if(lines.isEmpty()&&box!=null)lines.add(tr("designer")+" "+(box.builtIn+1));
        if(lines.isEmpty())return;
        int w=Math.min(g.guiWidth()-4,14+lines.stream().mapToInt(mc.font::width).max().orElse(0));
        int h=Math.min(g.guiHeight()-4,8+lines.size()*12);
        int x=2+Math.round((g.guiWidth()-4-w)*v[18]/100f),y=2+Math.round((g.guiHeight()-4-h)*v[19]/100f);
        if(box!=null){
            box.left=x;box.top=y;box.w=w;box.h=h;
        }else if(v[38]!=0)Glass.draw(g,x,y,w,h,Math.min(v[26],h/2));
        panel(g,x,y,w,h,v);
        int row=y+5;
        for(String line:lines){if(row+9>y+h)break;g.text(mc.font,mc.font.plainSubstrByWidth(line,w-12),x+6,row,0xff000000|v[40]);row+=12;}
    }
    private static long closed;
    private static int oldX,oldY,oldW,oldH;
    private record Ghost(int x,int y,ItemStack item){}
    private static final List<Ghost> ghosts=new ArrayList<>();
    public static float entrance(long age){
        if(!on(31)||!timing.enabled)return 1;
        return timing.elapsed(age/1e6f,180);
    }
    static void capture(AbstractContainerScreen<?> screen){
        ghosts.clear();
        if(!on(31)||!timing.enabled)return;
        closed=System.nanoTime();
        oldX=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getLeftPos();oldY=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getTopPos();oldW=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getImageWidth();oldH=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getImageHeight();
        for(var slot:screen.getMenu().slots)if(slot.isActive()&&slot.hasItem()&&ghosts.size()<128)
            ghosts.add(new Ghost(slot.x,slot.y,slot.getItem().copy()));
    }
    static void closing(GuiGraphicsExtractor g){
        if(closed==0)return;
        float t=on(31)?timing.elapsed((System.nanoTime()-closed)/1e6f,timing.close):1;
        if(t>=1){closed=0;ghosts.clear();return;}
        g.pose().pushMatrix();
        g.pose().translate(oldX+oldW*.5f*t,oldY+(oldH*.5f+16)*t);
        g.pose().scale(1-t,1-t);
        panel(g,0,0,oldW,oldH);
        for(var ghost:ghosts)g.item(ghost.item,ghost.x,ghost.y);
        g.pose().popMatrix();
    }
    static void resetSearch(){
        ChestSearch.field=null;searchScreen=null;query="";ChestPreview.page=0;typing=false;history=false;flights.clear();
    }
    static Object searchScreen;
    static String query="";
    static boolean typing,history;
    public static boolean showingHistory(Object screen){return history&&searchScreen==screen;}
    static boolean matches(ItemStack st){
        return InventoryTools.matches(st);
    }
    static boolean locked(net.minecraft.world.inventory.Slot slot){
        return on(13)&&slot!=null&&pins.contains(pinId(slot,Minecraft.getInstance()));
    }
    static boolean key(AbstractContainerScreen<?> screen,net.minecraft.client.input.KeyEvent e){
        int k=e.key();var slot=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getHoveredSlot();
        if(!history&&ChestSearch.key(screen,e))return true;
        if(InventoryTools.historyEnabled&&e.hasControlDown()&&k==InputConstants.KEY_H){ChestSearch.field=null;
            searchScreen=screen;typing=true;history=k==InputConstants.KEY_H;query="";ChestPreview.page=0;return true;
        }

        if(history&&(k==InputConstants.KEY_LEFT||k==InputConstants.KEY_RIGHT)){ChestPreview.page+=k==InputConstants.KEY_LEFT?-1:1;return true;}
        if(typing){
            if(k==InputConstants.KEY_BACKSPACE)ChestPreview.page=0;
            if(k==InputConstants.KEY_ESCAPE){typing=false;history=false;query="";ChestPreview.page=0;}
            if(k==InputConstants.KEY_RETURN)typing=false;
            if(k==InputConstants.KEY_BACKSPACE&&!query.isEmpty())query=query.substring(0,query.offsetByCodePoints(query.length(),-1));
            return true;
        }
        if(k==InputConstants.KEY_ESCAPE&&(!query.isEmpty()||history)){ChestSearch.field=null;history=false;query="";ChestPreview.page=0;return true;}
        if(history)return true;
        
        if(slot==null)return false;
        var stack=slot.getItem();
        if(e.hasControlDown()&&!stack.isEmpty()&&(k==InputConstants.KEY_D||k==InputConstants.KEY_T)){
            var set=k==InputConstants.KEY_D?stars:tracked;
            if(!set.remove(id(stack)))set.add(id(stack));
            if(set==tracked)v[17]=1;
            saveConfig();return true;
        }
        var opts=Minecraft.getInstance().options;
        if(opts.keyDrop.matches(e)&&favorite(stack))return true;
        if(locked(slot)&&!pin.matches(e)&&(opts.keyDrop.matches(e)||opts.keySwapOffhand.matches(e)||Arrays.stream(opts.keyHotbarSlots).anyMatch(key->key.matches(e))))return true;
        return false;
    }
    static double stat(ItemStack st,net.minecraft.world.entity.EquipmentSlot slot,net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> key){
        double[] value={0};
        st.forEachModifier(slot,(attribute,mod)->{if(attribute.equals(key))value[0]+=mod.amount();});
        return value[0];
    }
    record Flight(ItemStack stack,int x,int y,int tx,int ty,long start){}
    static final ArrayList<Flight> flights=new ArrayList<>();
    static void fly(net.minecraft.world.inventory.AbstractContainerMenu menu,int index){
        if(!on(30)||flights.size()>=24||!(Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen))return;
        var slot=menu.slots.get(index);
        if(slot.container==Minecraft.getInstance().player.getInventory())return;
        for(var dest:menu.slots.reversed())if(dest.container==Minecraft.getInstance().player.getInventory()&&
                (dest.getItem().isEmpty()||ItemStack.isSameItemSameComponents(dest.getItem(),slot.getItem())&&dest.getItem().getCount()<dest.getMaxStackSize())){
            searchScreen=screen;
            flights.add(new Flight(slot.getItem().copy(),slot.x,slot.y,dest.x,dest.y,System.nanoTime()));break;
        }
    }
    static void inventory(AbstractContainerScreen<?> screen,GuiGraphicsExtractor g,float progress){
        var mc=Minecraft.getInstance();var font=mc.font;var slot=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getHoveredSlot();
        int left=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getLeftPos(),top=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getTopPos();
        if(!history)ChestSearch.draw(screen,g);
        if(!history)InventoryTools.highlights(screen,g,slot,left,top);
        if(!history&&(!query.isEmpty()||!stars.isEmpty()))for(var s:screen.getMenu().slots){
            if(!s.isActive())continue;
            int x=left+s.x,y=top+s.y;
            if(!query.isEmpty()&&s.hasItem()&&!matches(s.getItem()))g.fill(x,y,x+16,y+16,0xb0101522);
            if(favorite(s.getItem()))g.text(font,"★",x+9,y-2,0xffffcf64);
        }
        flights.removeIf(f->{
            float t=timing.elapsed((System.nanoTime()-f.start)/1e6f,300);
            if(t>=1)return true;
            g.item(f.stack,left+Math.round(f.x+(f.tx-f.x)*t),top+Math.round(f.y+(f.ty-f.y)*t-60*t*(1-t)));return false;
        });
        if(history){
            int y=Math.max(1,top-16),x=Math.max(1,left);
            g.fill(x,y,x+165,y+14,0xee101824);
            g.text(font,font.plainSubstrByWidth( "Ctrl+H  "+query+(typing?"_":""),155),x+4,y+3,Themes.accent());
            ChestPreview.history(g,x,y+15);
            return;
        }
        if(slot==null||!slot.hasItem())return;
        var st=slot.getItem();
        if(on(12)&&screen.getMenu().getCarried().isEmpty()){
            float zoom=1+.22f*progress;
            g.fill(left+slot.x,top+slot.y,left+slot.x+16,top+slot.y+16,0xec242934);
            g.pose().pushMatrix();g.pose().translate(left+slot.x+8,top+slot.y+8);g.pose().scale(zoom,zoom);
            g.item(st,-8,-8);g.itemDecorations(font,st,-8,-8);g.pose().popMatrix();
        }
        int x=left+slot.x>g.guiWidth()/2?3:g.guiWidth()-171,y=top+slot.y>g.guiHeight()/2?3:g.guiHeight()-65;
        var contents=st.get(DataComponents.CONTAINER);
        if(on(10)&&contents!=null&&contents.size()>0){
            panel(g,x,y,168,62);
            var stacks=contents.itemCopies().limit(27).toList();
            for(int j=0;j<27;j++){
                int a=x+4+j%9*18,b=y+5+j/9*18;
                g.fill(a,b,a+16,b+16,0x553e5065);
                if(j<stacks.size()&&!stacks.get(j).isEmpty()){
                    g.item(stacks.get(j),a,b);g.itemDecorations(font,stacks.get(j),a,b);
                }
            }
        }else if(on(11)){
            var equip=st.get(DataComponents.EQUIPPABLE);
            if(equip==null||!equip.slot().isArmor())return;
            var pos=equip.slot();var old=mc.player.getItemBySlot(pos);
            if(old==st)return;
            double armor=stat(st,pos,Attributes.ARMOR)-stat(old,pos,Attributes.ARMOR);
            double tough=stat(st,pos,Attributes.ARMOR_TOUGHNESS)-stat(old,pos,Attributes.ARMOR_TOUGHNESS);
            panel(g,x,y,168,28);
            g.text(font,tr("armorDiff")+String.format(Locale.ROOT," %+.1f",armor),x+6,y+5,armor<0?0xffff9090:0xff98edc3);
            g.text(font,tr("toughDiff")+String.format(Locale.ROOT," %+.1f",tough),x+6,y+15,tough<0?0xffff9090:0xff98edc3);
        }
    }
}
























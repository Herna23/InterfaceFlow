package ru.codex.inventoryfade;

import java.util.Properties;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.Item;
import static ru.codex.inventoryfade.InventoryFade.Client.activeHudOpacity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.*;
import static ru.codex.inventoryfade.InventoryFade.Client.tr;

/** Client-side crosshair information. No additional network requests. */
final class InspectHud {
    static final InspectHud INSTANCE=new InspectHud();
    enum Field {
        ENABLED("enabled",1), BLOCKS("blocks",1), ENTITIES("entities",1),
        SOURCE("source",1), TOOL("tool",1), HEALTH("health",1), PROGRESS("progress",1),
        STYLE("style",0,3,1), BORDER("border",0,0xffffff,0x77e3cd),
        WIDTH("width",1,4,1), BG("bg",0,0xffffff,0x101827),
        ALPHA("alpha",0,100,86), SCALE("scale",50,200,100), X("x",0,100,50), Y("y",0,100,4), OPACITY("opacity",10,100,100);
        final String key;
        final int min,max,initial;
        Field(String key,int value){this(key,0,1,value);}
        Field(String key,int min,int max,int value){
            this.key="inspect."+key;this.min=min;this.max=max;initial=value;
        }
    }
    private final int[] values=new int[Field.values().length];
    private ItemStack sample;
    InspectHud(){read(new Properties());}
    int get(Field f){return values[f.ordinal()];}
    boolean on(Field f){return get(f)!=0;}
    void read(Properties p){
        for(Field f:Field.values()){
            int n=f.initial;
            try{n=Integer.parseInt(p.getProperty(f.key));}catch(NumberFormatException ignored){}
            values[f.ordinal()]=Math.clamp(n,f.min,f.max);
        }
    }
    void write(Properties p){
        for(Field f:Field.values())p.setProperty(f.key,Integer.toString(get(f)));
    }
    void bind(SettingsMenu menu){
        for(Field f:Field.values()){
            int i=f.ordinal();
            menu.add(f==Field.OPACITY?116:85+i,f.key,f.min,f.max,f.initial,()->values[i],n->values[i]=n);
        }
    }
    record Info(String name,String source,String detail,ItemStack icon,float fraction,ItemStack tool,boolean correct){
        Info(String name,String source,String detail,ItemStack icon,float fraction){
            this(name,source,detail,icon,fraction,ItemStack.EMPTY,false);
        }
    }
    private BlockState previousState;
    private ItemStack cachedTool=ItemStack.EMPTY;
    private ItemStack toolFor(BlockState state){
        if(previousState==state)return cachedTool;
        previousState=state;
        boolean diamond=state.is(BlockTags.NEEDS_DIAMOND_TOOL);
        boolean iron=state.is(BlockTags.NEEDS_IRON_TOOL);
        boolean stone=state.is(BlockTags.NEEDS_STONE_TOOL);
        Item item;
        if(state.is(BlockTags.MINEABLE_WITH_PICKAXE))
            item=diamond?Items.DIAMOND_PICKAXE:iron?Items.IRON_PICKAXE:stone?Items.STONE_PICKAXE:Items.WOODEN_PICKAXE;
        else if(state.is(BlockTags.MINEABLE_WITH_AXE))item=diamond?Items.DIAMOND_AXE:Items.IRON_AXE;
        else if(state.is(BlockTags.MINEABLE_WITH_SHOVEL))item=diamond?Items.DIAMOND_SHOVEL:Items.IRON_SHOVEL;
        else if(state.is(BlockTags.MINEABLE_WITH_HOE))item=diamond?Items.DIAMOND_HOE:Items.IRON_HOE;
        else if(state.is(BlockTags.WOOL))item=Items.SHEARS;
        else item=Items.AIR;
        return cachedTool=item.getDefaultInstance();
    }
    void zoom(double delta){
        if(delta==0)return;
        values[Field.SCALE.ordinal()]=Math.clamp(get(Field.SCALE)+5*(int)Math.signum(delta),50,200);
        InventoryFade.Client.saveConfig();
    }
    boolean hit(double x,double y){
        return x>=left&&x<left+boxW&&y>=top&&y<top+boxH;
    }
    Info inspect(Minecraft mc,HitResult hit){
        if(hit==null||hit.getType()==HitResult.Type.MISS||mc.player==null||mc.level==null)return null;
        if(hit instanceof BlockHitResult b && on(Field.BLOCKS)){
            var pos=b.getBlockPos();
            var state=mc.level.getBlockState(pos);
            if(state.isAir())return null;
            var block=state.getBlock();
            ItemStack tool=on(Field.TOOL)?toolFor(state):ItemStack.EMPTY;
            boolean correct=!tool.isEmpty()&&mc.player.hasCorrectToolForDrops(state)
                    &&mc.player.getMainHandItem().getDestroySpeed(state)>1f;
            int stage=on(Field.PROGRESS)&&mc.gameMode!=null?mc.gameMode.getDestroyStage():-1;
            return new Info(block.getName().getString(),BuiltInRegistries.BLOCK.getKey(block).getNamespace(),
                    "",block.asItem().getDefaultInstance(),stage<0?-1:Math.min(1,(stage+1)/10f),tool,correct);
        }
        if(hit instanceof EntityHitResult e && on(Field.ENTITIES)){
            var entity=e.getEntity();
            if(entity.isRemoved()||entity.isInvisibleTo(mc.player))return null;
            
            String detail="";
            if(entity instanceof LivingEntity living && on(Field.HEALTH)){
                
                detail="♥ "+(int)Math.ceil(living.getHealth())+" / "+(int)Math.ceil(living.getMaxHealth());
            }
            return new Info(entity.getName().getString(),BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace(),
                    detail,ItemStack.EMPTY,-1);
        }
        return null;
    }
    private float left,top,boxW,boxH,travelX,travelY;
    private double dragX,dragY;
    boolean moving;

    void edit(GuiGraphicsExtractor g,boolean force){
        boxW=boxH=0;
        var mc=Minecraft.getInstance();
        if(mc.level==null||!force&&!on(Field.ENABLED))return;
        if(sample==null)sample=new ItemStack(Items.GRASS_BLOCK);
        Info info=inspect(mc,mc.hitResult);
        if(info==null)info=new Info(sample.getHoverName().getString(),"minecraft","",sample,-1);
        draw(g,info,3,3,g.guiWidth()-6,g.guiHeight()-6,false);
        if(moving||!on(Field.STYLE))g.outline((int)left,(int)top,(int)Math.ceil(boxW),(int)Math.ceil(boxH),Themes.accent());
    }
    boolean begin(double x,double y){
        if(!hit(x,y))return false;
        dragX=left-3;dragY=top-3;
        moving=true;
        return true;
    }
    void drag(double dx,double dy){
        if(!moving)return;
        dragX+=dx;dragY+=dy;
        if(travelX>0)values[Field.X.ordinal()]=Math.clamp((int)Math.round(100*dragX/travelX),0,100);
        if(travelY>0)values[Field.Y.ordinal()]=Math.clamp((int)Math.round(100*dragY/travelY),0,100);
    }
    void end(){
        if(moving){moving=false;InventoryFade.Client.saveConfig();}
    }
    private Info lastInfo;
    private long lastFrame,change;
    private float reveal;
    void render(GuiGraphicsExtractor g){
        var mc=Minecraft.getInstance();
        if(!on(Field.ENABLED)||mc.gui.screen()!=null||mc.gui.hud.isHidden()||mc.level==null){
            lastInfo=null;reveal=0;return;
        }
        Info info=inspect(mc,mc.hitResult);
        var timing=InventoryFade.Client.timing;
        boolean animate=timing.enabled&&Extras.on(29);
        long now=System.nanoTime();
        if(now-lastFrame>500000000L){lastInfo=null;reveal=0;lastFrame=now;}
        float step=animate?(now-lastFrame)/1e6f/Math.max(1,timing.ms(info==null?110:145)):1;
        lastFrame=now;
        if(info!=null){
            if(lastInfo!=null&&!info.name.equals(lastInfo.name))change=now;
            lastInfo=info;
        }
        reveal=Math.clamp(reveal+(info==null?-step:step),0f,1f);
        if(reveal==0||lastInfo==null){lastInfo=null;return;}
        float eased=animate?timing.ease(reveal):1;
        float shift=animate?1-timing.elapsed((now-change)/1e6f,125):0;
        float old=activeHudOpacity.get();
        activeHudOpacity.set(old*eased);
        g.pose().pushMatrix();
        try{
            g.pose().translate(0,Math.round((1-eased)*-5+shift*2));
            draw(g,lastInfo,3,3,g.guiWidth()-6,g.guiHeight()-6,false);
        }finally{g.pose().popMatrix();activeHudOpacity.set(old);}
    }
    void preview(GuiGraphicsExtractor g,int x,int y,int w,int h){
        if(Minecraft.getInstance().level==null)return;
        if(sample==null)sample=new ItemStack(Items.GRASS_BLOCK);
        draw(g,new Info(sample.getHoverName().getString(),"minecraft","",sample,on(Field.PROGRESS)?.65f:-1,on(Field.TOOL)?Items.IRON_SHOVEL.getDefaultInstance():ItemStack.EMPTY,true),x,y,w,h,true);
    }
    private void draw(GuiGraphicsExtractor g,Info info,int x,int y,int w,int h,boolean preview){
        var font=Minecraft.getInstance().font;
        String source=on(Field.SOURCE)?info.source:"";
        if(source.equals("minecraft"))source="Minecraft";
        int inset=4+get(Field.WIDTH),textX=inset+(info.icon.isEmpty()?0:21);
        int extra=info.tool.isEmpty()?0:24;
        int available=Math.min(205,Math.max(60,(int)(w*100f/get(Field.SCALE))-textX-inset-extra));
        String name=font.plainSubstrByWidth(info.name,available);
        source=font.plainSubstrByWidth(source,available);
        String detail=font.plainSubstrByWidth(info.detail,available);
        int width=textX+Math.max(48,Math.max(font.width(name),Math.max(font.width(source),font.width(detail))))+inset+extra;
        int lines=1+(detail.isEmpty()?0:1)+(source.isEmpty()?0:1);
        int height=2*inset+Math.max(extra>0?20:info.icon.isEmpty()?9:16,lines*10)+(info.fraction>=0?5:0);
        float scale=Math.min(get(Field.SCALE)/100f,Math.min((float)w/width,(float)h/height));
        int color=Themes.accent(0xff000000|get(Field.BORDER)),d=get(Field.WIDTH);
        float oldOpacity=activeHudOpacity.get();
        activeHudOpacity.set(oldOpacity*get(Field.OPACITY)/100f);
        g.pose().pushMatrix();
        try{
            float px=x+(w-width*scale)*(preview?.5f:get(Field.X)/100f);
            float py=y+(h-height*scale)*(preview?.5f:get(Field.Y)/100f);
            if(!preview){
                left=px;top=py;boxW=width*scale;boxH=height*scale;
                travelX=w-boxW;travelY=h-boxH;
            }
            g.pose().translate(px,py);
            g.pose().scale(scale,scale);
            if(on(Field.ALPHA))g.fill(0,0,width,height,(get(Field.ALPHA)*255/100<<24)|Themes.background(get(Field.BG)));
            switch(get(Field.STYLE)){
                case 1 -> {for(int i=0;i<d;i++)g.outline(i,i,width-2*i,height-2*i,color);}
                case 2 -> {
                    for(int a=0;a<2;a++)for(int b=0;b<2;b++){
                        int xx=a*(width-10),yy=b*(height-10);
                        g.fill(xx,b*(height-d),xx+10,b*(height-d)+d,color);
                        g.fill(a*(width-d),yy,a*(width-d)+d,yy+10,color);
                    }
                }
                case 3 -> g.fill(0,0,d,height,color);
            }
            if(!info.icon.isEmpty())g.item(info.icon,inset,(height-16)/2);
            if(extra>0){
                int right=width-inset,ty=(height-16)/2;
                g.fill(right-21,inset,right-20,height-inset,0x46ffffff);
                g.item(info.tool,right-16,ty);
                int mark=info.correct?0xff72eea5:0xffff826e;
                g.fill(right-5,ty+11,right+2,ty+18,0xff101721);
                g.fill(right-4,ty+12,right+1,ty+17,mark);
            }
            int line=lines==1?(height-9)/2:inset;
            g.text(font,name,textX,line,0xffffffff);
            if(!detail.isEmpty())g.text(font,detail,textX,line+=10,0xffffb0a3);
            if(!source.isEmpty())g.text(font,source,textX,line+10,0xff9fb2cc);
            if(info.fraction>=0){
                int bottom=height-inset;
                g.fill(textX,bottom-3,width-inset-extra,bottom,0xff384052);
                g.fill(textX,bottom-3,textX+Math.round((width-inset-extra-textX)*info.fraction),bottom,color);
            }
        }finally{g.pose().popMatrix();activeHudOpacity.set(oldOpacity);}
    }
}

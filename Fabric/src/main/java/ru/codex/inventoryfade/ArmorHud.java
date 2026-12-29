package ru.codex.inventoryfade;

import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class ArmorHud {
    static final ArmorHud INSTANCE=new ArmorHud(-1);
    final int slot;
    final ArmorHud[] pieces;
    private ArmorHud grabbed;
    boolean split;
    int selected;

    private ArmorHud(int slot){
        this.slot=slot;
        if(slot<0)pieces=new ArmorHud[]{new ArmorHud(0),new ArmorHud(1),new ArmorHud(2),new ArmorHud(3)};
        else{pieces=null;v[5]=27+slot*19;}
    }
    private String prefix(){return slot<0?"gear.":"gear."+slot+".";}
    private int initial(int i){return slot>=0&&i==5?27+slot*19:DEFAULTS[i];}
    private ArmorHud under(double x,double y){
        if(split){
            for(int i=3;i>=0;i--)if(pieces[i].hit(x,y))return pieces[i];
            return null;
        }
        return hit(x,y)?this:null;
    }
    boolean zoomAt(double x,double y,double delta){
        ArmorHud piece=under(x,y);
        if(piece==null)return false;
        piece.zoom(delta);
        return true;
    }
    private static final EquipmentSlot[] SLOTS={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
    private static final String[] NAMES={"enabled","format","vertical","scale","x","y","background","warning"};
    private static final int[] MIN={0,0,0,50,0,0,0,0},MAX={1,2,1,200,100,100,1,50};
    private static final int[] DEFAULTS={1,0,1,100,99,66,1,15};
    private final int[] v={1,0,1,100,99,66,1,15};
    private ItemStack[] sample;
    private int left,top,bw,bh,screenW,screenH;
    private double startX,startY,dx,dy;
    private int startScale,startW,startH;
    private boolean resizing,editor;
    boolean dragging;

    boolean hit(double x,double y){
        return bw>0&&x>=left&&x<left+bw&&y>=top&&y<top+bh;
    }
    boolean begin(double x,double y){
        if(split){
            grabbed=under(x,y);
            if(grabbed==null)return false;
            selected=grabbed.slot;
            return dragging=grabbed.begin(x,y);
        }
        if(!hit(x,y))return false;
        dragging=true;
        resizing=x>=left+bw-8&&y>=top+bh-8;
        startX=left;startY=top;startScale=v[3];startW=bw;startH=bh;
        dx=dy=0;
        return true;
    }
    void drag(double moveX,double moveY){
        if(!dragging)return;
        if(grabbed!=null){grabbed.drag(moveX,moveY);return;}
        dx+=moveX;dy+=moveY;
        if(resizing){
            double ratio=(dx*startW+dy*startH)/(startW*startW+startH*startH);
            v[3]=Math.clamp((int)Math.round(startScale*(1+ratio)),50,200);
        }
        double ratio=v[3]/(double)startScale;
        v[4]=coordinate(startX+(resizing?0:dx),screenW-startW*ratio);
        v[5]=coordinate(startY+(resizing?0:dy),screenH-startH*ratio);
    }
    private int coordinate(double value,double space){
        return Math.clamp((int)Math.round(100*(value-3)/Math.max(1,space)),0,100);
    }
    void end(){
        if(!dragging)return;
        dragging=false;
        if(grabbed!=null){grabbed.end();grabbed=null;}
        else InventoryFade.Client.saveConfig();
    }
    void zoom(double delta){
        v[3]=Math.clamp(v[3]+5*(int)Math.signum(delta),50,200);
        InventoryFade.Client.saveConfig();
    }
    void edit(GuiGraphicsExtractor g,boolean force){
        bw=0;
        var player=Minecraft.getInstance().player;
        if(player==null||!force&&v[0]==0)return;
        if(split){
            for(ArmorHud piece:pieces)piece.edit(g,force);
            return;
        }
        boolean empty=true;
        for(int i=0;i<4;i++)if((slot<0||i==slot)&&!player.getItemBySlot(SLOTS[i]).isEmpty())empty=false;
        editor=true;
        try{draw(g,3,3,g.guiWidth()-6,g.guiHeight()-6,empty);}
        finally{editor=false;}
        if(bw==0)return;
        g.outline(left,top,bw,bh,Themes.accent());
        g.fill(left+bw-6,top+bh-6,left+bw,top+bh,Themes.accent());
    }

    void bind(SettingsMenu m){
        if(slot<0){
            m.info(114,()->InventoryFade.Client.tr("gear.move"));
            m.add(117,"gear.layout",0,1,0,()->split?1:0,n->split=n==1);
            m.add(118,"gear.piece",0,3,0,()->selected,n->selected=n);
            for(ArmorHud piece:pieces)piece.bind(m);
        }
        for(int i=0;i<v.length;i++){
            int n=i;
            if(slot>=0&&i==2)continue;
            m.add((slot<0?103:120+8*slot)+i,prefix()+NAMES[i],MIN[i],MAX[i],initial(i),()->v[n],a->v[n]=a);
        }
    }
    void read(Properties p){
        if(slot<0){
            split=Boolean.parseBoolean(p.getProperty("gear.split","false"));
            selected=0;
            for(ArmorHud piece:pieces)piece.read(p);
        }
        for(int i=0;i<v.length;i++){
            try{v[i]=Math.clamp(Integer.parseInt(p.getProperty(prefix()+NAMES[i])),MIN[i],MAX[i]);}
            catch(NumberFormatException e){v[i]=initial(i);}
        }
    }
    void write(Properties p){
        if(slot<0){
            p.setProperty("gear.split",""+split);
            for(ArmorHud piece:pieces)piece.write(p);
        }
        for(int i=0;i<v.length;i++)p.setProperty(prefix()+NAMES[i],""+v[i]);
    }
    void render(GuiGraphicsExtractor g){
        var mc=Minecraft.getInstance();
        if(v[0]==0||mc.player==null||mc.player.isSpectator()||mc.gui.screen()!=null||mc.gui.hud.isHidden())return;
        if(split){for(ArmorHud piece:pieces)piece.render(g);return;}
        draw(g,3,3,g.guiWidth()-6,g.guiHeight()-6,false);
    }
    private ItemStack item(int index,boolean preview){
        if(slot>=0&&index!=slot)return ItemStack.EMPTY;
        return preview?sample[index]:Minecraft.getInstance().player.getItemBySlot(SLOTS[index]);
    }
    private boolean critical(ItemStack stack){
        return stack.isDamageableItem()&&100L*(stack.getMaxDamage()-stack.getDamageValue())<=v[7]*(long)stack.getMaxDamage();
    }
    String value(ItemStack stack){
        if(!stack.isDamageableItem())return "∞";
        int max=stack.getMaxDamage(),left=Math.max(0,max-stack.getDamageValue());
        return format(left,max);
    }
    String format(int left,int max){
        String percent=(int)Math.ceil(100.0*left/max)+"%";
        return v[1]==0?percent:v[1]==1?left+"/"+max:percent+"  "+left+"/"+max;
    }
    void draw(GuiGraphicsExtractor g,int x,int y,int w,int h,boolean preview){
        if(split){pieces[selected].draw(g,x,y,w,h,preview);return;}
        if(preview&&Minecraft.getInstance().level==null)return;
        if(preview&&sample==null){
            sample=new ItemStack[]{new ItemStack(Items.DIAMOND_HELMET),new ItemStack(Items.DIAMOND_CHESTPLATE),
                    new ItemStack(Items.DIAMOND_LEGGINGS),new ItemStack(Items.DIAMOND_BOOTS)};
            for(int i=0;i<4;i++)sample[i].setDamageValue(sample[i].getMaxDamage()*(i+1)*22/100);
        }
        var font=Minecraft.getInstance().font;
        boolean criticalOnly=!preview&&Extras.on(3)&&!Extras.combat();
        int n=0,cell=0;
        for(int i=0;i<4;i++){
            var stack=item(i,preview);
            if(stack.isEmpty()||criticalOnly&&!critical(stack))continue;
            n++;
            cell=Math.max(cell,26+font.width(value(stack)));
        }
        if(n==0)return;
        boolean vertical=v[2]==1;
        int width=vertical?cell:cell*n,height=vertical?20*n:20;
        float k=Math.min(v[3]/100f,Math.min((float)w/width,(float)h/height));
        g.pose().pushMatrix();
        try{
            boolean centered=preview&&!editor;
            float px=x+(w-width*k)*(centered?.5f:v[4]/100f);
            float py=y+(h-height*k)*(centered?.5f:v[5]/100f);
            if(editor){
                left=Math.round(px);top=Math.round(py);
                bw=Math.round(width*k);bh=Math.round(height*k);
                screenW=w;screenH=h;
            }
            g.pose().translate(px,py);
            g.pose().scale(k,k);
            int j=0;
            for(int i=0;i<4;i++){
                var stack=item(i,preview);
                if(stack.isEmpty())continue;
                int a=vertical?0:cell*j,b=vertical?20*j:0;
                boolean low=critical(stack);
                if(criticalOnly&&!low)continue;
            int color=low?0xffff7878:Themes.accent();
            if(Extras.on(36)&&stack.isDamageableItem())color=java.awt.Color.HSBtoRGB(.34f*(1f-stack.getDamageValue()/(float)stack.getMaxDamage()),.65f,1);
            if(low&&Extras.on(4)){
                int alpha=InventoryFade.Client.timing.enabled&&Extras.on(29)?(int)(145+75*Math.sin(System.nanoTime()/195000000.0)):190;
                g.outline(a-1,b-1,cell+1,21,(alpha<<24)|0xff5044);
            }
                if(v[6]!=0){
                    g.fill(a+1,b,a+cell-2,b+19,0xcc000000|Themes.panel());
                g.fill(a+cell-2,b+1,a+cell-1,b+18,0xcc000000|Themes.panel());
                g.fill(a+2,b,a+cell-3,b+1,0x18ffffff);
                if(stack.isDamageableItem()){
                    int len=cell-25;
                    int remaining=Math.round(len*(1-stack.getDamageValue()/(float)stack.getMaxDamage()));
                    g.fill(a+22,b+16,a+22+len,b+17,0x50ffffff);
                    if(remaining>0)g.fill(a+22,b+16,a+22+remaining,b+17,color);
                }
                    g.fill(a,b,a+1,b+19,color);
                }
                g.item(stack,a+3,b+2);
                g.text(font,value(stack),a+22,b+6,color);
                j++;
            }
        }finally{g.pose().popMatrix();}
    }
}

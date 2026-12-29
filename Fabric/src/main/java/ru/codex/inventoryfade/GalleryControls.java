package ru.codex.inventoryfade;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;

final class GalleryControls {
    // Left/right tile bounds and three rows of the supplied artwork.
    private static final int[][] TILES={
        {285,516,220,34,211,252,292},
        {1056,1286,220,34,211,252,292},
        {278,515,222,31,615,651,687},
        {1053,1287,221,31,615,651,687},
        {461,831,349,19,925,945,964}
    };
    private static final int[][] FOOT={
        {281,513,521,742,371,32,365,583},{1052,1283,1290,1511,371,32,1136,1352},
        {278,513,522,742,750,28,365,584},{1052,1287,1295,1511,750,28,1140,1355},
        {455,817,827,1190,998,21,615,990}
    };
    private static final int[][] FLOWER={{26,14,25,23},{794,14,25,23},{23,435,25,22},{791,435,25,22},{22,793,25,15}};
    private static final int[][] SELECT={{24,45,151,23},{791,45,147,23},{21,463,125,20},{790,463,124,20},{22,813,119,15}};
    private static final int[][] SEARCH={{274,11,437,26},{1045,11,436,26},{268,432,437,24},{1044,432,437,24},{447,792,713,20}};
    private static final int[] NAV_X={37,805,33,801,34};
    private static final int[][] NAV_Y={
        {85,106,127,148,169,189,210,230,250,271,290,309,329,348,366,386},
        {85,106,127,148,169,189,210,230,250,271,290,309,329,348,366,386},
        {495,513,532,551,569,588,606,625,644,662,680,699,717,736,757},
        {495,513,532,551,569,588,606,625,644,662,680,699,717,736,757},
        {837,849,860,871,881,894,905,917,929,941,953,965,977,990,1006}
    };
    static void sprite(GuiGraphicsExtractor g,int x,int y,int w,int h,int u,int v,int sw,int sh){
        var tex=Minecraft.getInstance().getTextureManager().getTexture(Themes.GALLERY);
        var sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        g.blit(tex.getTextureView(),sampler,x,y,x+w,y+h,u/1536f,(u+sw)/1536f,v/1024f,(v+sh)/1024f);
    }
    static void tile(GuiGraphicsExtractor g,int i,int x,int y,int w,int h,boolean hover){
        int[] t=TILES[Themes.preset];
        int u=t[i%2],v=t[4+i/2],cap=Math.min(h+3,w/4);
        int cut=Themes.preset==4?45:41;
        sprite(g,x,y,cap,h,u,v,cut,t[3]);
        sprite(g,x+cap,y,w-cap,h,u+cut,v,t[2]-cut,t[3]);
        if(hover)highlight(g,x,y,w,h);
    }
    static void nav(GuiGraphicsExtractor g,int id,int x,int y,int step,int span,boolean selected){
        int p=Themes.preset;
        if(selected){
            int[] r=SELECT[p];
            sprite(g,x,y,span,step-1,r[0],r[1],r[2],r[3]);
            if(id==1)return;
            g.fill(x+2,y+1,x+15,y+step-2,Themes.panel()|0xff000000);
        }
        int size=Math.min(step-2,id==0?13:10),a=x+9-size/2,b=y+(step-size)/2;
        if(id==0){
            int[] f=FLOWER[p];sprite(g,a,b,size,size,f[0],f[1],f[2],f[3]);
        }else if(id==1||id==9||id==13||id==11||id==14||id==15){
            int i=switch(id){case 1->0;case 9->1;case 13->2;case 11->3;case 14->4;default->5;};
            int[] t=TILES[p];
            int sw=28,sh=p==4?15:23;
            int center=switch(p){case 0->i%2==0?308:538;case 1,3->i%2==0?1078:1308;case 2->i%2==0?303:538;default->i%2==0?486:852;};
            sprite(g,a,b,size,size,center-sw/2,t[4+i/2]+(t[3]-sh)/2,sw,sh);
        }else{
            if(id==16){
                g.fill(a,b+size/2,a+size,b+size/2+1,Themes.accent());
                for(int k=1;k<=3;k++)for(int sign:new int[]{-1,1})
                    g.fill(a+k,b+size/2+k*sign,a+k+1,b+size/2+k*sign+1,Themes.accent());
                return;
            }
            int sh=p==4?10:14;
            sprite(g,a,b,size,size,NAV_X[p]-7,NAV_Y[p][id-2]-sh/2,14,sh);
        }
    }
    static void search(GuiGraphicsExtractor g,int x,int y,int w,int h,boolean focus){
        int[] t=SEARCH[Themes.preset];
        int cap=Themes.preset==4?34:29;
        sprite(g,x,y,18,h,t[0],t[1],cap,t[3]);
        sprite(g,x+18,y,w-18,h,t[0]+cap,t[1],t[2]-cap,t[3]);
        if(focus)highlight(g,x,y,w,h);
    }
    static void footer(GuiGraphicsExtractor g,int x,int y,int w,int h,boolean reset,boolean hover){
        int[] f=FOOT[Themes.preset];
        int start=f[reset?2:0],end=f[reset?3:1],v=f[4],sh=f[5],mid=f[reset?7:6];
        sprite(g,x,y,6,h,start,v,10,sh);
        sprite(g,x+6,y,14,h,mid-12,v,24,sh);
        sprite(g,x+20,y,w-20,h,mid+13,v,end-mid-13,sh);
        if(hover)highlight(g,x,y,w,h);
    }
    static void highlight(GuiGraphicsExtractor g,int x,int y,int w,int h){
        g.fill(x+1,y+1,x+w-1,y+h-1,0x31000000|(Themes.accent()&0xffffff));
        g.outline(x,y,w,h,Themes.accent());
    }
    private static void pill(GuiGraphicsExtractor g,int x,int y,int w,int h,int color){
        for(int i=0;i<h;i++){
            double r=h*.5,d=i+.5-r;
            int pad=(int)Math.round(r-Math.sqrt(r*r-d*d));
            g.fill(x+pad,y+i,x+w-pad,y+i+1,color);
        }
    }
    static void toggle(GuiGraphicsExtractor g,int x,int y,int color,float state){
        g.pose().pushMatrix();
        g.pose().translate(x,y);
        g.pose().scale(.5f,.5f);
        pill(g,0,0,40,20,color);
        pill(g,2+Math.round(20*state),2,16,16,Themes.shade(3));
        g.pose().popMatrix();
    }
}

package ru.codex.inventoryfade;

import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import java.time.Duration;

final class WardrobeButton extends Button {
    private WardrobeButton(PauseScreen parent,int x,int y,int width){
        super(x,y,width,20,Component.translatable("flow.cape.upload"),
            b->Minecraft.getInstance().gui.setScreen(new Wardrobe(parent)),DEFAULT_NARRATION);
        var key=InventoryFade.Client.wardrobeKey;
        var label=getMessage().copy();
        if(!key.isUnbound())label.append("  ·  ").append(key.getTranslatedKeyMessage());
        setTooltip(Tooltip.create(label));
        setTooltipDelay(Duration.ZERO);
    }

    private static WardrobeButton create(PauseScreen parent,int x,int y,int screenWidth){
        int width=25+Minecraft.getInstance().font.width(Component.translatable("flow.cape.upload"));
        boolean fits=x+width<=screenWidth-2&&Screens.getWidgets(parent).stream().noneMatch(a->
            a.visible&&a.getRight()>x+20&&a.getX()<x+width&&a.getBottom()>y&&a.getY()<y+20);
        return new WardrobeButton(parent,x,y,fits?width:20);
    }

    static void add(PauseScreen screen,int width,int height){
        var widgets=Screens.getWidgets(screen);
        if(widgets.stream().anyMatch(a->a instanceof WardrobeButton))return;
        int center=width/2;
        // Line up with the small vanilla buttons without shifting any other mod's controls.
        var row=widgets.stream().filter(a->a.visible&&a.getWidth()==20&&a.getHeight()==20
            && Math.abs(a.getX()+10-center)<50 && Math.abs(a.getY()-height/2)<36)
            .max(java.util.Comparator.comparingInt(a->a.getX())).orElse(null);
        int start=row==null?center+106:row.getRight()+4;
        int top=row==null?height/4+8:row.getY();
        // Center the five buttons only for the standard four-button layout.
        if(row!=null){
            var icons=widgets.stream().filter(a->a.visible&&a.getY()==top&&a.getWidth()==20&&a.getHeight()==20)
                .sorted(java.util.Comparator.comparingInt(a->a.getX())).toList();
            boolean standard=icons.size()==4;
            for(int i=0;standard&&i<4;i++)
                standard=icons.get(i).getX()==center-46+i*24;
            if(standard&&widgets.stream().noneMatch(a->a.visible&&!icons.contains(a)
                &&a.getRight()>center-58&&a.getX()<center+58&&a.getBottom()>top&&a.getY()<top+20)){
                for(var icon:icons)icon.setX(icon.getX()-12);
                widgets.add(create(screen,center+38,top,width));
                return;
            }
        }
        for(int i=0;i<7;i++){
            int x=i==0?start:center+106, y=i==0?top:height/4+8+(i-1)*24;
            if(x+20>width||y+20>height)continue;
            if(widgets.stream().noneMatch(a->a.visible&&a.getX()<x+20&&a.getRight()>x&&a.getY()<y+20&&a.getBottom()>y)){
                widgets.add(create(screen,x,y,width));
                return;
            }
        }
    }

    @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float delta){
        extractDefaultSprite(g);
        int left=getX(),top=getY();
        int ink=MenuStyle.styled(this)?MenuStyle.ink(this):0xffffffff;
        if(getWidth()>20){
            var font=Minecraft.getInstance().font;
            g.text(font,getMessage(),left+20,top+(20-font.lineHeight+1)/2,ink,false);
        }
        int x=getX()+3,y=getY()+3;
        String[] sprite={"..##########..",".#bbggggggbb#.",".#bggyyyyggb#.",".##bggggggb##.",
            "..#ldbbbbdl#..","..#lbbggbbl#..","..#lbgwwgbl#..","..#lbbggbbl#..",
            ".#llbbbbbbll#.",".#lbdbbbbdbl#.",".#lbdbbbbdbl#.","#llbbddddbbll#","#gggggggggggg#","##############"};
        for(int j=0;j<sprite.length;j++)for(int i=0;i<14;i++){
            int color=switch(sprite[j].charAt(i)){
                case '#'->0xff151323;case 'g'->0xffffbc40;case 'y'->0xfffff194;
                case 'l'->0xffff7180;case 'b'->isHoveredOrFocused()?0xfffc315f:0xffd92750;
                case 'd'->0xff881637;case 'w'->0xfffff8da;default->0;
            };
            if(color!=0)g.fill(x+i,y+j,x+i+1,y+j+1,color);
        }
    }
}

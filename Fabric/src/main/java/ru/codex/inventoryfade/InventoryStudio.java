package ru.codex.inventoryfade;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.nio.file.Path;
import static ru.codex.inventoryfade.InventoryTools.*;
import static com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;

final class InventoryStudio extends Screen {
    final Screen parent;
    int drag=-1,mx,my;
    InventoryStudio(Screen parent){super(Component.literal("Инвентарь"));this.parent=parent;}
    static void open(Screen parent){net.minecraft.client.Minecraft.getInstance().gui.setScreen(new InventoryStudio(parent));}
    int x(){return width/2-152;}
    int y(){return height/2-108;}
    private final String[] labels={"Сброс позиций","Сменить фон","Папка картинок","Картинка","Готово"};
    private final String[] tips={"Вернуть ряды и броню на место","Следующая картинка в папке","Открыть папку фонов","Показать или скрыть фон","Сохранить и вернуться в F8"};
    int hit(double a,double b){
        for(int i=0;i<5;i++)if(a>=x()+181&&a<x()+304&&b>=y()+51+i*24&&b<y()+71+i*24)return i;
        return -1;
    }
    void note(GuiGraphicsExtractor g,int dx,int dy,String value){
        g.text(font,value,x()+dx,y()+dy,0xffedf3ff,false);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int a,int b,float f){
        g.fill(0,0,width,height,0xf4101621);
        super.extractRenderState(g,a,b,f);
        int l=x(),t=y()+27;
        g.fill(l-6,y(),l+310,y()+216,Themes.shade(0));
        g.outline(l-6,y(),316,216,Themes.accent());
        note(g,2,9,"Редактор инвентаря");
        note(g,183,32,themes[style]);
        for(int i=0;i<5;i++){
            int top=y()+51+i*24;
            boolean hover=hit(a,b)==i;
            g.fill(l+181,top,l+304,top+20,Themes.shade(hover?33:14));
            if(hover)g.fill(l+181,top,l+183,top+20,Themes.accent());
            note(g,187,top-y()+6,labels[i]+(i==3?(InventoryArt.INSTANCE.enabled?" ✓":" –"):""));
        }
        {
            g.fill(l,t,l+176,t+166,style==0?0xffbababa:panel());
            InventoryArt.INSTANCE.draw(g,l+2,t+2,172,162);
            int model=flip?7:26,armor=flip?59:8;
            g.fill(l+model,t+7,l+model+50,t+79,0xb0101621);
            note(g,model+6,65,"Модель");
            for(int i=0;i<4;i++)cell(g,l+armor,t+8+18*i);
            for(int i=0;i<4;i++)cell(g,l+98+18*(i%2),t+18+18*(i/2));
            cell(g,l+154,t+28);cell(g,l+77,t+62);
            for(int i=0;i<4;i++){
                int yy=t+rowY(i),index=rows.charAt(i)-48;
                for(int j=0;j<9;j++){
                    int xx=l+8+18*j;
                    cell(g,xx,yy);
                    if(minecraft.player!=null){
                        var st=minecraft.player.getInventory().getItem(((index+1)%4)*9+j);
                        if(!st.isEmpty())g.item(st,xx,yy);
                    }
                }
                if(drag==i||drag>=0&&drag<4&&Math.abs(b-yy-8)<11)g.outline(l+6,yy-2,164,20,accent());
                g.text(font,index==3?"H":""+(index+1),l+1,yy+4,-1);
            }
            if(drag>=0)g.centeredText(font,drag==4?"↔":"↕",a,b-10,-1);
            var art=InventoryArt.INSTANCE;
            note(g,183,174,font.plainSubstrByWidth(art.error.isBlank()?art.file.substring(art.file.lastIndexOf(47)+1).replaceFirst("^[0-9]{13}-",""):art.error,118));
            note(g,183,187,"Перетащи файл сюда");
            note(g,1,202,hit(a,b)>=0?tips[hit(a,b)]:"Тяни ряды, броню или модель");
        }
    }
    public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()==MOUSE_BUTTON_LEFT){
            var art=InventoryArt.INSTANCE;
            switch(hit(e.x(),e.y())){
                case 0: rows="0123";flip=false;return true;
                case 1: art.choose(77,null);return true;
                case 2: art.choose(78,null);return true;
                case 3: art.enabled=!art.enabled;return true;
                case 4: onClose();return true;
            }
            int a=(int)e.x()-x(),b=(int)e.y()-y()-27;
            if(a>=5&&a<171){
                for(int i=0;i<4;i++)if(Math.abs(b-rowY(i)-8)<=9)drag=i;
                if(b>=7&&b<79&&a<94&&!(a>=76&&b>=61))drag=4;
                if(drag>=0){mx=a;my=b;return true;}
            }
        }
        return super.mouseClicked(e,twice);
    }
    public boolean mouseReleased(MouseButtonEvent e){
        if(drag<0)return super.mouseReleased(e);
        int a=(int)e.x()-x(),b=(int)e.y()-y()-27;
        if(a>=0&&a<176){
            if(drag==4&&Math.abs(mx-a)>14&&b>=0&&b<81){flip=!flip;if(style==0)style=1;}
            if(drag<4)for(int i=0;i<4;i++)if(i!=drag&&Math.abs(b-rowY(i)-8)<=9){
                char[] order=rows.toCharArray();char temp=order[i];order[i]=order[drag];order[drag]=temp;
                rows=new String(order);if(style==0)style=1;break;
            }
        }
        drag=-1;rebuildWidgets();return true;
    }
    public void onFilesDrop(java.util.List<Path> files){if(!files.isEmpty()){InventoryArt.INSTANCE.choose(77,files.getFirst());rebuildWidgets();}}
    public void removed(){InventoryFade.Client.saveConfig();}
    public void onClose(){minecraft.gui.setScreen(parent);}
}

package ru.codex.inventoryfade;

import java.util.Arrays;
import java.util.Properties;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import ru.codex.inventoryfade.InventoryFade.Client.Part;

public final class MeterColors {
    private MeterColors(){}
    static boolean saturation=true, customHealth, customFood;
    static int armorMode, health=0xff5c5c, food=0xe29144, armor=0x87caff, outline=0xffda55;
    static void bind(SettingsMenu m){
        m.toggle(154,"meter.saturation",true,()->saturation,n->saturation=n);
        m.add(155,"meter.outline",0,0xffffff,0xffda55,()->outline,n->outline=n);
        m.toggle(156,"meter.customHealth",false,()->customHealth,n->customHealth=n);
        m.add(157,"meter.health",0,0xffffff,0xff5c5c,()->health,n->health=n);
        m.toggle(158,"meter.customFood",false,()->customFood,n->customFood=n);
        m.add(159,"meter.food",0,0xffffff,0xe29144,()->food,n->food=n);
        m.add(2001,"meter.armorMode",0,2,0,()->armorMode,n->armorMode=n);
        m.add(2002,"meter.armor",0,0xffffff,0x87caff,()->armor,n->armor=n);
    }
    private static int read(Properties p,String key,int fallback){
        try{return Math.clamp(Integer.parseInt(p.getProperty("meter."+key,"")),0,0xffffff);}
        catch(NumberFormatException ignored){return fallback;}
    }
    static void load(Properties p){
        saturation=Boolean.parseBoolean(p.getProperty("meter.saturation","true"));
        customHealth=Boolean.parseBoolean(p.getProperty("meter.customHealth","false"));
        customFood=Boolean.parseBoolean(p.getProperty("meter.customFood","false"));
        health=read(p,"health",0xff5c5c);
        food=read(p,"food",0xe29144);
        outline=read(p,"outline",0xffda55);
        armor=read(p,"armor",0x87caff);
        armorMode=Math.min(2,read(p,"armorMode",0));
    }
    static void save(Properties p){
        p.setProperty("meter.saturation",""+saturation);
        p.setProperty("meter.customHealth",""+customHealth);
        p.setProperty("meter.customFood",""+customFood);
        p.setProperty("meter.health",""+health);
        p.setProperty("meter.food",""+food);
        p.setProperty("meter.outline",""+outline);
        p.setProperty("meter.armor",""+armor);
        p.setProperty("meter.armorMode",""+armorMode);
    }

    private static final EquipmentSlot[] SLOTS={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
    static final int[] points=new int[20];
    private static int material(ItemStack stack){
        var gear=stack.get(DataComponents.EQUIPPABLE);
        String type=gear==null?"":gear.assetId().map(k->k.identifier().getPath()).orElse("");
        return switch(type){
            case "diamond" -> 0x34e8dc;
            case "netherite" -> 0x846a87;
            case "gold","golden" -> 0xffce36;
            case "iron" -> 0xe0e5ec;
            case "chainmail" -> 0x899bb3;
            case "turtle_scute","turtle" -> 0x53bc75;
            case "leather" -> DyedItemColor.getOrDefault(stack,0xb47546)&0xffffff;
            case "copper" -> 0xe38158;
            default -> armor;
        };
    }
    static void equipment(Player player){
        Arrays.fill(points,armor);
        int used=0;
        double[] total={0};
        for(var slot:SLOTS){
            var item=player.getItemBySlot(slot);
            if(item.isEmpty())continue;
            item.forEachModifier(slot,(attribute,modifier)->{
                if(attribute.equals(Attributes.ARMOR)&&modifier.operation()==net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE)
                    total[0]+=Math.max(0,modifier.amount());
            });
            int end=Math.clamp(Math.round(total[0]),used,points.length);
            Arrays.fill(points,used,end,material(item));
            used=end;
        }
    }

    // Render only inside the three HUD callbacks, including their F8 previews.
    private static Part active;
    private static int index;
    private static float level;
    static void begin(Part part,Player player){
        active=null;
        if(player==null)return;
        index=0;
        if(part==Part.ARMOR&&armorMode!=0){
            if(armorMode==2)equipment(player);
            active=part;
        }else if(part==Part.FOOD&&(customFood||saturation)){
            level=player.getFoodData().getSaturationLevel();
            active=part;
        }else if(part==Part.HEALTH&&customHealth)active=part;
    }
    static void end(){active=null;}
    private static final String[] HEART={
        ".........","..aa.aa..",".awbaaaa.",".abwaaaa.",".aaaaaaa.","..aaaaa..","...ada...","....d....","........."};
    private static final String[] PLATE={
        ".##...##.","#bb###bb#","#baaaaab#","##aaaaa##",".#aaaaa#.",".#aaaaa#.",".#addda#.",".#######.","........."};
    // One atlas for the entire food icon, including the outline. All pixels
    // share the same sampling grid even with a fractional HUD scale.
    private static final String[] LEG={
        "...###...","..#bbaa#.",".#bwaaa#.",".#baaad#.",".#aaadd#.",
        ".#ddd##..",".#w##....","#ww#.....",".##......"};
    private static final Identifier MEALS=Identifier.fromNamespaceAndPath("inventoryfade","food_icons");
    private static net.minecraft.client.renderer.texture.DynamicTexture meals;
    private static int lastFood=-1,lastRim=-1;
    private static void meal(GuiGraphicsExtractor g,int x,int y,int units,int width){
        int rgb=customFood?food:0xc86735;
        if(meals==null||lastFood!=rgb||lastRim!=outline){
            var pixels=meals==null?new com.mojang.blaze3d.platform.NativeImage(90,27,true):meals.getPixels();
            for(int row=0;row<3;row++)for(int rim=0;rim<=9;rim++)
                for(int j=0;j<9;j++)for(int i=0;i<9;i++){
                    char ch=LEG[j].charAt(i);
                    boolean filled=row==2||row==1&&i>=4;
                    int color=ch=='.'?0:ch=='#'?(i>=8-rim?0xff000000|outline:0xff180f14)
                        :filled?shade(rgb,ch):0xff393139;
                    pixels.setPixel(rim*9+i,row*9+j,color);
                }
            if(meals==null){
                meals=new net.minecraft.client.renderer.texture.DynamicTexture(()->"InterfaceFlow food",pixels);
                net.minecraft.client.Minecraft.getInstance().getTextureManager().register(MEALS,meals);
            }else meals.upload();
            lastFood=rgb;lastRim=outline;
        }
        g.blit(RenderPipelines.GUI_TEXTURED,MEALS,x,y,9*width,9*units,9,9,9,9,90,27,
            InventoryFade.Client.applyHudOpacity(0xffffffff));
    }
    private static int shade(int rgb,char pixel){
        return switch(pixel){
            case '#' -> 0xff15151b;
            case 'w' -> 0xfffff6e1;
            case 'b' -> 0xff000000|(((rgb&0xfefefe)>>1)+0x808080);
            case 'd' -> 0xff000000|((rgb&0xfefefe)>>1);
            default -> 0xff000000|rgb;
        };
    }
    private static void paint(GuiGraphicsExtractor g,String[] art,int x,int y,int left,int right){
        for(int row=0;row<art.length;row++){
            String line=art[row];
            for(int col=0;col<9;){
                char ch=line.charAt(col);
                int rgb=col<5?left:right;
                int start=col++;
                while(col<9&&line.charAt(col)==ch&&(left==right||col!=5))col++;
                if(ch!='.'&&rgb>=0)g.fill(x+start,y+row,x+col,y+row+1,shade(rgb,ch));
            }
        }
    }
    static int rimWidth(float saturation,int slot){
        return Math.clamp((int)Math.ceil((saturation-slot*2)*4.5f),0,9);
    }
    public static boolean replace(GuiGraphicsExtractor g,Identifier sprite,int x,int y){
        if(active==null||!sprite.getNamespace().equals("minecraft"))return false;
        String name=sprite.getPath();
        if(active==Part.HEALTH){
            if(!name.equals("hud/heart/full")&&!name.equals("hud/heart/half")&&
               !name.equals("hud/heart/hardcore_full")&&!name.equals("hud/heart/hardcore_half"))return false;
            paint(g,HEART,x,y,health,name.endsWith("half")?-1:health);
            return true;
        }
        if(active==Part.ARMOR&&name.startsWith("hud/armor_")){
            int point=2*index++;
            if(point>=20||name.endsWith("empty"))return false;
            int left=armorMode==2?points[point]:armor;
            int right=armorMode==2?points[point+1]:armor;
            if(name.endsWith("half"))right=0x45454e;
            paint(g,PLATE,x,y,left,right);
            return true;
        }
        if(active==Part.FOOD&&name.startsWith("hud/food_")){
            if(name.startsWith("hud/food_empty")){
                index++;
                if(name.endsWith("_hunger")||!customFood&&!saturation)return false;
                meal(g,x,y,0,0);
                return true;
            }
            if(!name.startsWith("hud/food_full")&&!name.startsWith("hud/food_half"))return false;
            int width=saturation?rimWidth(level,index-1):0;
            if(name.endsWith("_hunger")){
                if(width==0)return false;
                g.blitSprite(RenderPipelines.GUI_TEXTURED,sprite,x,y,9,9,0xffffffff);
                for(int j=0;j<9;j++)for(int i=Math.max(0,8-width);i<9;i++)if(LEG[j].charAt(i)==35)
                    g.fill(x+i,y+j,x+i+1,y+j+1,0xff000000|outline);
            }else meal(g,x,y,name.startsWith("hud/food_half")?1:2,width);
            return true;
        }
        return false;
    }
}




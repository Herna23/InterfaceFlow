package ru.codex.inventoryfade;

import com.google.gson.Gson;
import com.mojang.blaze3d.Blaze3D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static com.mojang.blaze3d.platform.InputConstants.*;
import java.net.*;
import java.nio.file.*;
import java.io.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Wardrobe extends Screen {
    static final String HOST="https://interfaceflow-capes.hernaberjuck.workers.dev";
    record Item(String id,String image,String title,String description,boolean personal,boolean available){}
    record Wear(String name,String item){}
    record Catalog(List<Item> items,List<Wear> players){}
    static Catalog catalog=new Catalog(List.of(),List.of());
    static final Map<String,OwnerCape> loaded=new HashMap<>();
    static final Map<String,String> worn=new HashMap<>();
    static long next;
    static boolean pending;
    static String message=""; private static volatile String key,code;
    private static final ExecutorService io=Executors.newFixedThreadPool(3,Thread.ofPlatform().daemon().factory());
    static void identity()throws Exception{
        if(key!=null)return;
        Path file=Path.of("config","interfaceflow-player.key");
        Files.createDirectories(file.getParent());
        if(!Files.exists(file)){
            byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);
            Files.writeString(file,HexFormat.of().formatHex(bytes),StandardOpenOption.CREATE_NEW);
        }
        String k=Files.readString(file).trim();
        if(!k.matches("[0-9a-f]{64}"))throw new IOException("profile key");
        code=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(k.getBytes(UTF_8)));
        key=k;
    }
    static byte[] request(String path,boolean put)throws IOException{return request(path,put,null);}
    static byte[] request(String path,boolean put,String voucher)throws IOException{
        var c=(HttpURLConnection)URI.create(HOST+"/v2/"+path).toURL().openConnection();
        c.setConnectTimeout(6000);c.setReadTimeout(10000);c.setInstanceFollowRedirects(false);
        try{
            if(put){c.setRequestMethod("PUT");c.setRequestProperty("X-Player-Key",key);}
            if(voucher!=null)c.setRequestProperty("X-Cape-Code",voucher);
            int status=c.getResponseCode();
            if(status!=200)throw new IOException("HTTP "+status);
            try(var in=c.getInputStream()){return in.readNBytes(2000001);}
        }finally{c.disconnect();}
    }
    static void refresh(boolean force){
        if(!pending&&(force||System.currentTimeMillis()>=next))sync(null);
    }
    static void sync(String item){sync(item,null);}
    static void sync(String item,String voucher){
        if(pending)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null)return;
        String name=mc.player.getGameProfile().name();
        pending=true;message="Обновление…";
        io.execute(()->{
            try{
                identity();
                if(voucher!=null)request("redeem?name="+URLEncoder.encode(name,UTF_8),true,voucher);
                else if(item!=null)request("wear?name="+URLEncoder.encode(name,UTF_8)+"&item="+item,true);
                var data=new Gson().fromJson(new String(request("catalog?id="+code,false),UTF_8),Catalog.class);
                if(data.items.size()>48||data.players.size()>1000)throw new IOException();
                for(var c:data.items){UUID.fromString(c.id);UUID.fromString(c.image);}
                mc.execute(()->{
                    apply(data);
                    pending=false;next=System.currentTimeMillis()+90000;
                    if(voucher!=null&&mc.gui.screen() instanceof Wardrobe w){
                        w.entering=false;w.query="";w.filter=0;w.wings=false;w.input="";
                        for(int i=0;i<data.items.size();i++)if(data.items.get(i).id.equals(w.wearing())){w.selected=i;w.updateList();w.reveal();}
                    }
                    message=voucher!=null?"Плащ активирован":item==null?"":item.isEmpty()?"Плащ снят":"Плащ надет";
                });
            }catch(Exception e){mc.execute(()->{
                pending=false;next=System.currentTimeMillis()+30000;
                message=voucher!=null?switch(String.valueOf(e.getMessage())){
                    case "HTTP 422","HTTP 400"->"Код неверный или использован";
                    case "HTTP 412"->"Уже доступен. Код сохранён";
                    case "HTTP 403"->"Ник занят другим профилем";
                    case "HTTP 409"->"Конфликт. Повтори запрос";
                    default->"Проверь связь и обнови список";
                }:"HTTP 403".equals(e.getMessage())?"Нет доступа или ник занят":"Ошибка связи • повтори позже";
            });}
        });
    }
    static void apply(Catalog data){
        catalog=data;worn.clear();
        for(var p:data.players)worn.put(p.name.toLowerCase(Locale.ROOT),p.item);
        loaded.entrySet().removeIf(e->{
            if(data.items.stream().anyMatch(i->i.image.equals(e.getKey())))return false;
            if(e.getValue()!=null)e.getValue().release();return true;
        });
        failures.clear();
    }
    static final Set<String> failures=new HashSet<>();
    static OwnerCape get(Item c){
        if(c==null)return null;
        if(!loaded.containsKey(c.image)&&!failures.contains(c.image)){
            loaded.put(c.image,null);
            io.execute(()->{
                try{
                    var asset=new OwnerCape(c.image);
                    asset.loadImage(request("image/"+c.image,false));
                    Minecraft.getInstance().execute(()->loaded.replace(c.image,asset));
                }catch(Exception e){Minecraft.getInstance().execute(()->{loaded.remove(c.image);failures.add(c.image);});}
            });
        }
        return loaded.get(c.image);
    }
    static OwnerCape equipped(String name){
        String id=worn.get(name.toLowerCase(Locale.ROOT));
        if(id!=null)for(var i:catalog.items)if(i.id.equals(id))return get(i);
        return null;
    }

    final Screen parent;
    int selected=0;
    float angle=0;
    boolean wings;
    Wardrobe(Screen parent){
        super(Component.literal("Гардероб"));this.parent=parent;
        try{if(Files.exists(favFile))favorites.addAll(Files.readAllLines(favFile));}catch(IOException ignored){}
        refresh(true);
    }
    public void onClose(){minecraft.gui.setScreen(parent);}
    public boolean isPauseScreen(){return parent instanceof net.minecraft.client.gui.screens.PauseScreen;}
    int x(){return (width-308)/2;}
    int y(){return (height-218)/2;}
    Item current(){return selected<catalog.items.size()?catalog.items.get(selected):null;}
    String wearing(){return minecraft.player==null?null:worn.get(minecraft.player.getGameProfile().name().toLowerCase(Locale.ROOT));}
    private void label(GuiGraphicsExtractor g,String value,int x,int y,int ink){
        g.text(font,value,x,y,ink,((ink>>8)&255)>155);
    }
    private void centerLabel(GuiGraphicsExtractor g,String value,int x,int y,int ink){
        label(g,value,x-font.width(value)/2,y,ink);
    }
    void button(GuiGraphicsExtractor g,int x,int y,int w,String text,boolean focus){
        g.fill(x,y,x+w,y+18,focus?accent:buttonBg);
        centerLabel(g,text,x+w/2,y+5,focus?onAccent:this.text);
    }
    private int panel,accent,base,card,buttonBg,divider,selectedBg,hoverBg,text,muted,accentText,onAccent,gold,green,backdrop;
    private static int mix(int from,int to,int percent){
        int rgb=0xff000000;
        for(int shift=0;shift<=16;shift+=8){
            int a=(from>>>shift)&255,b=(to>>>shift)&255;
            rgb|=((a*(100-percent)+b*percent)/100)<<shift;
        }
        return rgb;
    }
    private static double channel(int value){
        double v=(value&255)/255.0;
        return v<=.04045?v/12.92:Math.pow((v+.055)/1.055,2.4);
    }
    private static double luminance(int c){
        return .2126*channel(c>>16)+.7152*channel(c>>8)+.0722*channel(c);
    }
    private int readable(int color,int bg){
        double level=luminance(bg);
        for(int i=0;i<100;i+=10){
            int c=mix(color,text,i);
            double v=luminance(c);
            if((Math.max(level,v)+.05)/(Math.min(level,v)+.05)>=4.5)return c;
        }
        return text;
    }
    private void palette(){
        int bg=Themes.shade(0),theme=Themes.accent();
        if(bg==panel&&theme==accent)return;
        panel=bg;accent=theme;
        boolean light=luminance(panel)>.18;
        text=light?0xff080b10:0xfff6f9ff;
        onAccent=luminance(accent)>.18?0xff080b10:0xffffffff;
        base=mix(panel,light?0xffffffff:0xff000000,15);
        backdrop=mix(panel,0xff07090c,light?68:42);
        card=mix(panel,text,6);
        buttonBg=mix(panel,text,11);
        divider=mix(panel,text,19);
        hoverBg=mix(card,accent,12);
        selectedBg=mix(panel,accent,18);
        muted=readable(mix(panel,text,68),buttonBg);
        accentText=readable(accent,card);
        gold=readable(0xffffca63,card);
        green=readable(0xff67dfa3,card);
        accentText=readable(accentText,selectedBg);
    }
    private static final String[] tabs={"Все плащи","Доступные","Личные","Избранное","Закрытые"};
    private static final Path favFile=Path.of("config","interfaceflow-favorites.txt");
    private final Set<String> favorites=new HashSet<>();
    private final List<Hit> hits=new ArrayList<>();
    private record Hit(int x,int y,int w,int h,Runnable action){
        boolean has(double a,double b){return a>=x&&a<x+w&&b>=y&&b<y+h;}
    }
    private int filter,scroll,maxScroll,cols,rows,gridLeft,gridRight,modelTop,modelBottom,right,mouseX,mouseY;
    private boolean searching,dragging,flat;
    private String query="";
    private List<Integer> visible=List.of();
    private boolean hit(int x,int y,int w,int h,Runnable action){
        Hit r=new Hit(x,y,w,h,action);hits.add(r);return r.has(mouseX,mouseY);
    }
    private void toggleStar(Item item){
        if(!favorites.add(item.id))favorites.remove(item.id);
        try{Files.createDirectories(favFile.getParent());Files.write(favFile,favorites);}
        catch(IOException e){message="Не удалось сохранить избранное";}
    }
    private String shorten(String s,int w){
        return font.width(s)<=w?s:font.plainSubstrByWidth(s,Math.max(0,w-9))+"…";
    }
    private void control(GuiGraphicsExtractor g,int x,int y,int w,String label,int bg,int fg,Runnable action){
        boolean hot=hit(x,y,w,17,action);
        g.fill(x,y+1,x+w,y+18,backdrop);
        g.fill(x,y,x+w,y+17,bg);
        if(hot)g.fill(x,y,x+w,y+17,(text&0xffffff)|0x16_000000);
        centerLabel(g,shorten(label,w-4),x+w/2,y+5,fg);
    }
    private void choose(int i){
        selected=i;angle=0;wings=false;searching=false;
        if(!pending)message="";
    }
    private void reveal(){
        int pos=visible.indexOf(selected);
        if(pos<0||cols==0)return;
        int row=pos/cols;
        if(row<scroll)scroll=row;
        if(row>=scroll+rows)scroll=row-rows+1;
    }
    private void step(int direction){
        if(visible.isEmpty())return;
        choose(visible.get(Math.floorMod(visible.indexOf(selected)+direction,visible.size())));reveal();
    }
    private void openCode(){
        if(!pending){entering=true;input="";message="";searching=false;dragging=false;}
    }
    private void model(GuiGraphicsExtractor g,OwnerCape asset,int x,int y,int w,int h,float rotation,boolean wing){
        if(minecraft.player==null||h<10)return;
        var p=minecraft.player;
        var state=(AvatarRenderState)minecraft.getEntityRenderDispatcher().getRenderer(p).createRenderState(p,1);
        state.shadowPieces.clear();state.bodyRot=rotation;state.yRot=state.xRot=0;
        state.showCape=false;
        state.chestEquipment=wing?new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA):net.minecraft.world.item.ItemStack.EMPTY;
        if(asset!=null)asset.paint(state);
        int scale=Math.min((h-4)/2,wing?w*8/15:w*4/5);
        g.entity(state,scale,new Vector3f(0,.96f,0),new Quaternionf().rotateZ((float)Math.PI),new Quaternionf(),x,y,x+w,y+h);
    }
    private void updateList(){
        List<Integer> ids=new ArrayList<>();
        String needle=query.toLowerCase(Locale.ROOT);
        for(int i=0;i<catalog.items.size();i++){
            Item item=catalog.items.get(i);
            boolean matches=switch(filter){
                case 1->item.available;case 2->item.personal&&item.available;
                case 3->favorites.contains(item.id);case 4->!item.available;default->true;
            };
            if(matches&&item.title.toLowerCase(Locale.ROOT).contains(needle))ids.add(i);
        }
        visible=ids;
        if(!ids.isEmpty()&&!ids.contains(selected)){selected=ids.getFirst();wings=false;}
        maxScroll=Math.max(0,(ids.size()+cols-1)/cols-rows);
        scroll=Math.clamp(scroll,0,maxScroll);
    }
    public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float tick){
        palette();hits.clear();mouseX=mx;mouseY=my;
        g.fill(0,0,width,height,backdrop);
        if(entering){activation(g);return;}
        int W=Math.min(920,width-2*Math.clamp((width-360)/12,4,70));
        int H=Math.min(485,height-2*Math.clamp((height-200)/5,5,60));
        int x=(width-W)/2,y=(height-H)/2,b=y+H;
        right=x+W;
        int nav=Math.clamp(W/6,70,118),pane=Math.clamp(W*35/100,108,330);
        gridLeft=x+nav;gridRight=right-pane;
        int area=gridRight-gridLeft,center=gridRight+pane/2;
        cols=Math.clamp((area-9)/Math.clamp(H/5,56,93),2,5);
        rows=Math.clamp((H-59)/Math.max(70,(area-9)/cols),2,4);
        updateList();
        Item item=visible.isEmpty()?null:current();
        var asset=get(item);
        boolean hasWings=asset!=null&&asset.wings();
        g.fill(x-2,y-2,right+2,b+2,divider);
        g.fill(x,y,right,b,panel);
        g.fill(x,y,right,y+25,card);
        g.fill(gridLeft-1,y,gridLeft+1,b,divider);
        g.fill(gridRight-1,y,gridRight+1,b,divider);
        label(g,"Гардероб",x+7,y+9,text);
        for(int i=0;i<tabs.length;i++){
            int t=i,top=y+30+i*22;
            boolean hot=hit(x,top,nav-1,21,()->{filter=t;scroll=0;searching=false;});
            if(filter==i||hot)g.fill(x,top,gridLeft-1,top+21,filter==i?selectedBg:hoverBg);
            if(filter==i)g.fill(x,top,x+2,top+21,accent);
            label(g,shorten(tabs[i],nav-10),x+6,top+7,filter==i?accentText:text);
        }
        control(g,x+4,b-62,nav-9,"Активация",accent,onAccent,this::openCode);
        control(g,x+4,b-41,nav-9,"Панель",buttonBg,muted,()->Blaze3D.openUri(URI.create(HOST+"/admin")));
        control(g,x+4,b-20,nav-9,"Назад",buttonBg,text,this::onClose);
        int field=area-55;
        boolean hover=hit(gridLeft+6,y+4,field,17,()->searching=true);
        g.fill(gridLeft+6,y+4,gridLeft+6+field,y+21,base);
        if(searching||hover)g.fill(gridLeft+6,y+20,gridLeft+6+field,y+21,accentText);
        String label=searching?query+"_":query.isEmpty()?"Поиск…":query;
        label(g,shorten(label,field-19),gridLeft+10,y+9,searching?text:muted);
        if(!query.isEmpty())control(g,gridLeft+field-9,y+4,15,"×",buttonBg,text,()->{query="";scroll=0;});
        control(g,gridRight-45,y+4,19,flat?"3D":"2D",buttonBg,text,()->flat=!flat);
        control(g,gridRight-23,y+4,18,"",buttonBg,text,()->refresh(true));
        int rx=gridRight-18,ry=y+8;
        g.fill(rx+1,ry,rx+7,ry+1,text);g.fill(rx,ry+1,rx+1,ry+7,text);
        g.fill(rx+1,ry+7,rx+7,ry+8,text);g.fill(rx+7,ry+5,rx+8,ry+7,text);
        g.fill(rx+5,ry+2,rx+8,ry+3,text);g.fill(rx+7,ry,rx+8,ry+3,text);
        if(mx>=rx-5&&mx<rx+13&&my>=ry-4&&my<ry+13)centerLabel(g,"Обновить",(gridLeft+gridRight)/2,b-12,text);
        int mid=(gridLeft+gridRight)/2;
        String heading=tabs[filter]+"  ·  "+visible.size();
        int margin=font.width(heading)/2+6;
        g.fill(gridLeft+6,y+36,mid-margin,y+37,divider);
        g.fill(mid+margin,y+36,gridRight-6,y+37,divider);
        centerLabel(g,heading,mid,y+32,muted);
        int cw=(area-9)/cols,ch=(H-62)/rows;
        String wornId=wearing();
        for(int slot=0;slot<cols*rows;slot++){
            int pos=scroll*cols+slot;
            if(pos>=visible.size())break;
            int idx=visible.get(pos);
            Item v=catalog.items.get(idx);
            int a=gridLeft+5+slot%cols*cw,t=y+46+slot/cols*ch,w=cw-4,h=ch-15;
            boolean hot=hit(a,t,w,h+11,()->choose(idx));
            boolean on=v.id.equals(wornId),star=favorites.contains(v.id);
            int color=on?green:!v.available?gold:v.personal?accentText:divider;
            if(idx==selected||hot)g.fill(a-1,t-1,a+w+1,t+h+1,idx==selected?accentText:muted);
            g.fill(a,t,a+w,t+h,hot?hoverBg:card);
            g.fill(a,t+h-2,a+w,t+h,color);
            var texture=get(v);
            if(texture!=null){
                if(flat){
                    int ph=Math.min(h-7,(w-4)*8/5),pw=ph*5/8;
                    g.blit(RenderPipelines.GUI_TEXTURED,texture.update(),a+(w-pw)/2,t+2,8,8,pw,ph,80,128,512,256,-1);
                }else model(g,texture,a,t,w,h-2,hot?-25:16,false);
            }else centerLabel(g,failures.contains(v.image)?"!":"…",a+w/2,t+h/2,muted);
            if(star)label(g,"★",a+2,t+2,gold);
            if(on)label(g,"✓",a+w-10,t+h-12,green);
            if(!v.available){
                g.fill(a+w-10,t+6,a+w-3,t+11,gold);
                g.fill(a+w-9,t+3,a+w-4,t+7,gold);
                g.fill(a+w-8,t+4,a+w-5,t+6,card);
            }
            label(g,shorten(v.title,w),a,t+h+3,idx==selected?text:muted);
        }
        if(maxScroll>0){
            hit(gridRight-5,y+46,6,ch*rows,()->scroll=Math.clamp((my-y-46)*(maxScroll+1)/(ch*rows),0,maxScroll));
            int length=ch*rows,thumb=Math.max(10,length*rows/(maxScroll+rows)),top=y+46+(length-thumb)*scroll/maxScroll;
            g.fill(gridRight-4,y+46,gridRight-2,y+46+length,divider);
            g.fill(gridRight-4,top,gridRight-2,top+thumb,accentText);
        }
        if(item==null)centerLabel(g,pending?"Загрузка…":"Нет плащей",mid,y+H/2,muted);
        if(!message.isBlank()&&!(mx>=rx-5&&mx<rx+13&&my>=ry-4&&my<ry+13))centerLabel(g,shorten(message,area-8),mid,b-12,accentText);
        control(g,gridRight+5,y+4,17,"‹",buttonBg,text,()->step(-1));
        control(g,right-22,y+4,17,"›",buttonBg,text,()->step(1));
        centerLabel(g,shorten(item==null?"Примерка":item.title,pane-49),center,y+9,text);
        if(item==null)return;
        boolean on=item.id.equals(wornId);
        modelTop=y+47;modelBottom=b-(item.description.isBlank()?43:56);
        control(g,gridRight+6,y+29,18,"★",buttonBg,favorites.contains(item.id)?gold:muted,()->toggleStar(item));
        if(hasWings)control(g,right-54,y+29,48,wings?"Плащ":"Элитры",accent,onAccent,()->wings=!wings);
        model(g,asset,gridRight+3,modelTop,pane-6,modelBottom-modelTop,angle,wings&&hasWings);
        if(!item.description.isBlank())centerLabel(g,shorten(item.description,pane-10),center,b-52,muted);
        centerLabel(g,on?"Надето":!item.available?"По коду":item.personal?"Личный":"Общий",center,b-38,on?green:!item.available?gold:muted);
        control(g,gridRight+6,b-24,pane-12,on?"Снять":item.available?"Надеть":"Ввести код",pending||on?buttonBg:accent,pending||on?text:onAccent,()->{
            if(!item.available)openCode();else sync(on?"":item.id);
        });
    }
    private void activation(GuiGraphicsExtractor g){
        int x=x(),y=y();
            g.fill(x-1,y-1,x+309,y+219,accent);
            g.fill(x,y,x+308,y+218,panel);
            centerLabel(g,"АКТИВАЦИЯ ПЛАЩА",x+154,y+35,accentText);
            centerLabel(g,"После активации плащ наденется сразу.",x+154,y+54,text);
            centerLabel(g,"Владелец увидит ник, плащ и дату активации.",x+154,y+66,muted);
            g.fill(x+32,y+84,x+276,y+106,card);
            String formatted=input.replaceAll("(.{5})(?=.)","$1-");
            centerLabel(g,input.isEmpty()?"XXXXX-XXXXX-XXXXX-XXXXX":formatted,x+154,y+91,text);
            button(g,x+32,y+116,72,"Вставить",false);
            button(g,x+108,y+116,96,"Активировать",input.length()==20&&!pending);
            button(g,x+208,y+116,68,"Отмена",false);
            centerLabel(g,message,x+154,y+148,accentText);
    }
    boolean entering;
    String input="";
    void paste(){
        String value=minecraft.keyboardHandler.getClipboard().trim().toUpperCase(Locale.ROOT).replace("-","");
        if(value.matches("[A-HJ-NP-Z2-9]{20}")){input=value;message="";}
        else message="Проверь скопированный код";
    }
    void activate(){
        if(input.length()!=20){message="Нужно 20 символов";return;}
        sync(null,input);
    }
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event){
        if(searching&&!entering){if(event.isAllowedChatCharacter()&&query.length()<40){query+=event.codepointAsString();scroll=0;}return true;}
        if(!entering)return super.charTyped(event);
        String s=event.codepointAsString().toUpperCase(Locale.ROOT);
        if(!pending&&input.length()<20&&s.matches("[A-HJ-NP-Z2-9]"))input+=s;
        return true;
    }
    public boolean keyPressed(net.minecraft.client.input.KeyEvent e){
        if(!entering&&searching){
            if(e.isEscape()||e.isConfirmation())searching=false;
            if(e.key()==KEY_BACKSPACE&&!query.isEmpty()){query=query.substring(0,query.offsetByCodePoints(query.length(),-1));scroll=0;}
            return true;
        }
        if(!entering&&(e.isLeft()||e.isRight())){step(e.isLeft()?-1:1);return true;}
        if(!entering&&InventoryFade.Client.wardrobeKey.matches(e)){onClose();return true;}
        if(!entering)return super.keyPressed(e);
        if(!pending)switch(e.key()){
            case KEY_ESCAPE -> {entering=false;input="";message="";}
            case KEY_RETURN,KEY_NUMPADENTER -> activate();
            case KEY_BACKSPACE -> {if(!input.isEmpty())input=input.substring(0,input.length()-1);}
            case KEY_V -> {if(e.isPaste())paste();}
        }
        return true;
    }
    public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(!entering&&x>=gridLeft&&x<gridRight){
            scroll=Math.clamp(scroll-(int)Math.signum(dy),0,maxScroll);return true;
        }
        return false;
    }
    public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(dragging&&!entering){angle+=dx*2;return true;}
        return false;
    }
    public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        dragging=false;
        if(e.button()!=MOUSE_BUTTON_LEFT)return false;
        if(entering){
            int a=(int)e.x()-x(),b=(int)e.y()-y();
            if(!pending&&b>=116&&b<134){
                if(a>=32&&a<104)paste();
                if(a>=108&&a<204)activate();
                if(a>=208&&a<276){entering=false;message="";input="";}
            }
            return true;
        }
        searching=false;
        for(int i=hits.size()-1;i>=0;i--){
            Hit h=hits.get(i);
            if(h.has(e.x(),e.y())){h.action.run();return true;}
        }
        dragging=e.x()>gridRight&&e.x()<right&&e.y()>=modelTop&&e.y()<modelBottom;
        if(dragging&&twice)angle=0;
        return dragging;
    }
}





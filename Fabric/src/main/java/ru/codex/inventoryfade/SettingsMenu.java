package ru.codex.inventoryfade;

import java.util.*;
import java.util.function.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import static ru.codex.inventoryfade.InventoryFade.Client.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

abstract class SettingsMenu extends Screen {
    static final int[][] groups = {{0,25},{1,2020,2014,2015,2016,2017,2,3,4,36,37,70,71,72,73,74,75,26},{2051,2050,2052,2053,2054,38,39,40,5,6,7,33,170,171,172,173,165,166,167},{8,9,10,153},{27,28,29,30,31,34,35},{11,32,12,13,14,15},{16,17,18,19,20,21,22,160,161,162,163,164,168,197,169,196},{154,155,156,157,158,159,2001,2002,23,24,26,180,181,182,183},{},{41,59,42,60,43,44,45,58,54,55,56,57,52,53,46,47,48,49,50,51,174,175,176,177,178,179,192,193,194},{61,62,63,64,2,68,40,69,39,38,53,65,66,67,15,189,190,191},{2013,77,78,84,2010,2020,76,79,80,2011,2012,81,82,83},{85,115,97,116,96,89,101,102,86,87,88,90,91,92,93,94,95,98,99},{103,152,2031,2030,114,104,105,106,107,108,109,110},{2040,111,112,113,184,185,186,187,188,195,198,199,2000},{}};
    private MenuSkin skin;
    private int ACCENT=0xff77e3cd, TEXT=0xffedf3ff, MUTED=0xffa6b4c9;
    private int PANEL=0xff151c29, TILE=0xff202b3c, HOT=0xff304458;
    private final int[] palette;
    private final Map<Integer,Setting> registry = new LinkedHashMap<>();
    private final Deque<Runnable> history = new ArrayDeque<>();
    int page=-1, offset;
    private String query="", input="";
    private boolean searching, replace, positioning,gearPosition,inspectPosition;
    private double lastGearX,lastGearY;
    private void finishPlacement(){
        if(inspectPosition)InspectHud.INSTANCE.end();else if(gearPosition)ArmorHud.INSTANCE.end();else side.end();
        inspectPosition=gearPosition=positioning=false;
    }
    private Setting edit, slider;
    private final HotbarDock demoDock=new HotbarDock();
    private int confirm=-1, demoId=39;
    private int x,y,w,h,step,rows,body,right;

    SettingsMenu(Component title, int[] palette) {
        super(title);
        this.palette=palette;
    }

    record Setting(int id, String key, int min, int max, int initial, IntSupplier get,
                   IntConsumer set, Supplier<String> description) {
        boolean info(){ return description!=null; }
        boolean color(){ return max==0xffffff; }
        boolean choice(){ return id==2051 || id==2013 || id==2014 || id==2016 || id==2001 || id==1 || id==8 || id==32 || id==42 || id==43 || id==52 || id==63 || id==79 || id==92 || id==104 || id==111 || id==117 || id==118 || (id>=121&&id<=145&&(id-121)%8==0); }
        boolean toggle(){ return !info() && !choice() && max==1; }
        String name(){ return info()?description.get():tr(key); }
        String value(int n){
            if(color()) return String.format(Locale.ROOT,"#%06X",n);
            if(toggle()) return tr(n==0?"off":"on");
            return choice()?tr(key+n):Integer.toString(n);
        }
    }
    void add(int id,String key,int min,int max,int initial,IntSupplier read,IntConsumer write){
        registry.put(id,new Setting(id,key,min,max,initial,read,write,null));
    }
    void toggle(int id,String key,boolean initial,BooleanSupplier read,Consumer<Boolean> write){
        add(id,key,0,1,initial?1:0,()->read.getAsBoolean()?1:0,n->write.accept(n!=0));
    }
    void color(int id,String key,IntSupplier read,IntConsumer write){
        add(id,key,0,0xffffff,palette[0]&0xffffff,read,write);
    }
    void info(int id,Supplier<String> text){
        registry.put(id,new Setting(id,"",0,0,0,null,null,text));
    }
    abstract Runnable resetMenuPositions(boolean all);

    private void remember(Runnable undo){
        if(history.size()==40) history.removeLast();
        history.push(undo);
        saveConfig();
    }
    private void commit(Setting s,int previous){
        if(previous!=s.get.getAsInt()) remember(()->s.set.accept(previous));
    }
    private void change(Setting s,int value){
        lastSearch=null;
        int previous=s.get.getAsInt();
        s.set.accept(value);
        if(s.id==112||s.id==113){
            int old=Themes.preset;Themes.preset=5;
            remember(()->{s.set.accept(previous);Themes.preset=old;});
        }else commit(s,previous);
        edit=null;
    }
    private void undo(){
        if(!history.isEmpty()){history.pop().run();saveConfig();}
    }
    private void reset(){
        List<Runnable> restore=new ArrayList<>();
        for(Setting s:registry.values()){
            if(s.info() || !(confirm==25 || confirm==s.id || confirm==100 && (page==13?s.key.startsWith("gear."):category(page).contains(s.id)))) continue;
            int old=s.get.getAsInt();
            restore.add(()->s.set.accept(old));
            s.set.accept(s.initial);
        }
        if(confirm==25 || confirm==33 || confirm==100 && page==2)
            restore.add(resetMenuPositions(confirm==25));
        remember(()->restore.forEach(Runnable::run));
        confirm=-1;
    }
    private List<Integer> category(int index){
        if(index==9||index==14){
            var ids=new ArrayList<Integer>();
            ids.add(200);
            for(int id:groups[index]){
                if(Extras.editing>0&&((id>=160&&id<200)||id==2000))id=201+(Extras.editing-1)*41+(id==2000?40:id-160);
                ids.add(id);
            }
            // Keep existing inventory HUD controls first.
            if(index==9){ids.removeFirst();ids.add(20,200);}
            return ids;
        }
        if(index==13){
            var gear=ArmorHud.INSTANCE;
            if(!gear.split)return List.of(103,152,2031,2030,117,114,104,105,106,107,108,109,110);
            int k=120+8*gear.selected;
            return List.of(103,152,2031,2030,117,114,118,k,k+1,k+3,k+4,k+5,k+6,k+7);
        }
        if(index==8) return registry.keySet().stream().filter(favorites::contains).toList();
        return Arrays.stream(groups[index]).boxed().toList();
    }
    private record SearchKey(String query,int panel,int piece,boolean split,Object language) {}
    private SearchKey lastSearch;
    private List<Integer> results=List.of();
    private static String normalized(String text){
        return text.strip().toLowerCase(Locale.ROOT).replace('ё','е');
    }
    List<Integer> visible(){
        String term=normalized(query);
        if(term.isEmpty())return category(page).stream().filter(registry::containsKey).toList();
        var gear=ArmorHud.INSTANCE;
        var key=new SearchKey(term,Extras.editing,gear.selected,gear.split,net.minecraft.locale.Language.getInstance());
        if(key.equals(lastSearch))return results;
        // Search the actual controls of the active panel and equipment piece only.
        Set<Integer> ids=new LinkedHashSet<>();
        for(int i=0;i<15;i++)if(i!=8)ids.addAll(category(i));
        String[] words=term.split("[ ]+");
        var hits=new ArrayList<Integer>();
        for(int id:ids){
            var setting=registry.get(id);
            if(setting==null)continue;
            String name=normalized(setting.name());
            String help=tr("help"+id);
            String text=help.startsWith("flow.help")?name:name+" "+normalized(help);
            boolean match=true;
            for(String word:words)if(!text.contains(word)){match=false;break;}
            if(match)hits.add(id);
        }
        hits.sort(Comparator.comparingInt(id->{
            String name=normalized(registry.get(id).name());
            return name.equals(term)?0:name.startsWith(term)?1:name.contains(term)?2:3;
        }));
        results=List.copyOf(hits);lastSearch=key;
        return results;
    }
    private net.minecraft.client.gui.components.EditBox searchBox;
    private void ensureSearch(){
        if(searchBox==null){
            searchBox=new net.minecraft.client.gui.components.EditBox(font,Component.literal(tr("search")));
            searchBox.setBordered(false);
            searchBox.setMaxLength(48);
            searchBox.setHint(Component.literal(tr("search")));
            searchBox.setResponder(value->{query=value;offset=0;lastSearch=null;});
        }
        searchBox.setWidth(Math.max(10,right-body-(Themes.preset<5?46:32)));
        searchBox.setHeight(10);
        searchBox.setX(body+(Themes.preset<5?20:6));
        searchBox.setY(y+9);
        searchBox.setTextColor(TEXT);
        searchBox.setHint(skin==null?Component.literal(tr("search")):Component.literal(tr("search")).withColor(Themes.preset==0?0x99b8d6:Themes.preset==3?0xffb9a7:skin.secondary&0xffffff));
    }
    private void focusSearch(boolean on){
        searching=on;
        if(on){
            ensureSearch();
            setFocused(searchBox);
            searchBox.setFocused(true);
        }else if(searchBox!=null){
            if(getFocused()==searchBox)setFocused(null);
            searchBox.setFocused(false);
        }
    }
    private void clearSearch(){
        focusSearch(false);
        if(searchBox!=null)searchBox.setValue("");
        query="";offset=0;
    }
    boolean searchClick(net.minecraft.client.input.MouseButtonEvent e,boolean twice){
        if(picker!=null||barEditor!=null||canvas!=null||page==15||positioning||edit!=null||confirm>=0)return false;
        layout();
        double px=localX(e.x()),py=localY(e.y());
        if(hit(px,py,right-19,y+4,19,17)){
            boolean empty=query.isBlank();
            clearSearch();
            if(empty)navigate(16);
            return true;
        }
        if(hit(px,py,body,y+4,right-body-20,17)){
            focusSearch(true);
            searchBox.onClick(new net.minecraft.client.input.MouseButtonEvent(px,py,new net.minecraft.client.input.MouseButtonInfo(e.button(),e.modifiers())),twice);
            return true;
        }
        focusSearch(false);
        return false;
    }
    void openSettings(){
        lastSearch=null;clearSearch();page=0; offset=0; history.clear();
    }
    // The illustrated F8 panel uses one coordinate system for drawing and input.
    private float menuScale=1;
    private double localX(double px){return width/2+(px-width/2)/menuScale;}
    private double localY(double py){return height/2+(py-height/2)/menuScale;}
    void layout(){
        boolean gallery=Themes.preset<5;
        w=gallery?550:Math.min(width-8,510); h=gallery?300:Math.min(height-8,302);
        menuScale=gallery?Math.min(1.35f,Math.min((width-10f)/w,(height-10f)/h)):1f;
        x=(width-w)/2; y=(height-h)/2;
        step=Math.min(17,(h-2)/17);
        body=x+(Themes.preset<5?w*35/100:Math.min(134,w/3))+4; right=x+w-5;
        rows=Math.max(1,(h-(gallery?59:51)-((page==9||page==1||page==11||page==12||page==13||page==14)?(h>=210?56:32):h>=210||page==10?24:0))/24);
    }
    boolean scrollMenu(double mx,double my,double dy){
        if(picker!=null)return true;
        if(barEditor!=null){barEditor.zoom(dy);return true;}
        if(canvas!=null){canvas.zoom(dy);return true;}
        if(page==15){if(profileAction==0&&dy!=0)cycleProfile(dy<0?1:-1);return true;}
        if(inspectPosition){InspectHud.INSTANCE.zoom(dy);return true;}
        if(gearPosition){ArmorHud.INSTANCE.zoomAt(mx,my,dy);return true;}
        if(slider!=null||positioning)return true;
        if(edit==null && confirm<0) offset=Math.clamp(offset-(int)Math.signum(dy),0,Math.max(0,visible().size()-rows));
        return true;
    }

    private boolean hit(double mx,double my,int a,int b,int width,int height){
        return mx>=a && mx<a+width && my>=b && my<b+height;
    }
    private void label(GuiGraphicsExtractor g,String text,int a,int b,int span,int color){
        if(font.width(text)>span) text=font.plainSubstrByWidth(text,Math.max(1,span-8))+"…";
        g.text(font,text,a,b,color);
    }
    // All transitions use the same clock. Input always uses final layout coordinates.
    private final java.util.Map<Long,Tween> animations=new java.util.HashMap<>();
    private long frame,entered;
    private int lastPage=-1;
    private static final class Tween {
        float start,target;
        long changed;
        Tween(float value,long now){start=target=value;changed=now;}
        float sample(long now,int duration){
            return start+(target-start)*timing.elapsed((now-changed)/1e6f,duration);
        }
    }
    private float animate(long id,float value,int duration){
        if(!timing.enabled)return value;
        Tween tween=animations.computeIfAbsent(id,k->new Tween(value,frame));
        if(tween.target!=value){
            tween.start=tween.sample(frame,duration);tween.target=value;tween.changed=frame;
        }
        return tween.sample(frame,duration);
    }
    private void surface(GuiGraphicsExtractor g,int a,int b,int width,int height,int color){
        g.fill(a+1,b,a+width-1,b+height,color);
        g.fill(a,b+1,a+1,b+height-1,color);
        g.fill(a+width-1,b+1,a+width,b+height-1,color);
        g.fill(a+2,b,a+width-2,b+1,0x0effffff);
    }
    private boolean button(GuiGraphicsExtractor g,double mx,double my,int a,int b,int span,int ht,String text,boolean active){
        boolean over=hit(mx,my,a,b,span,ht);
        if(g==null) return over;
        if(Themes.preset<5&&b==y+h-29&&ht==23&&(text.equals(tr("section"))||text.equals("↶ "+tr("undo")))){
            boolean reset=text.equals(tr("section"));
            if(skin!=null){
                skin.card(g,a,b,span,ht,reset,over);
                skin.icon(g,reset?19:18,a+7,b+5,13);
            }else GalleryControls.footer(g,a,b,span,ht,reset,over);
            String title=reset?text:tr("undo");
            label(g,title,a+Math.max(24,(span-font.width(title))/2),b+(ht-8)/2,span-28,TEXT);
            return false;
        }
        float hover=animate(0x100000000L+((long)a<<16)+b,over?1:0,125);
        surface(g,a,b,span,ht,blend(active?blend(PANEL,ACCENT,18):TILE,HOT,Math.round(100*hover)));
        int line=Math.round((span-4)*hover*.5f);
        if(Themes.preset<5)g.outline(a,b,span,ht,blend(PANEL,ACCENT,active?85:43));
        if(line>0)g.fill(a+span/2-line,b+ht-1,a+span/2+line,b+ht,blend(TILE,ACCENT,65));
        if(active)g.fill(a,b,a+2,b+ht,ACCENT);
        label(g,text,a+Math.max(4,(span-font.width(text))/2),b+(ht-8)/2,span-7,active?ACCENT:TEXT);
        return false;
    }
    private final InventoryArt art=InventoryArt.INSTANCE;
    int artTarget;
    InventoryArt targetArt(){return artTarget==1?BarStyle.bar:artTarget==2?BarStyle.selection:art;}
    private ArtCanvas canvas;
    private ColorPicker picker;
    private BarEditor barEditor;
    private void finishBar(boolean apply){
        if(barEditor==null)return;
        if(apply)remember(barEditor::undo);else barEditor.undo();
        barEditor=null;
    }
    void cancelBar(){finishBar(false);}
    private void finishCanvas(boolean apply){
        if(apply)remember(canvas.undo);else canvas.undo.run();
        canvas=null;
    }
    private void selectArt(int action,java.nio.file.Path drop){
        InventoryArt art=targetArt();
        int base=BarStyle.base,focus=BarStyle.focus;
        String previous=art.file;
        boolean enabled=art.enabled;
        art.choose(action,drop);
        if(action!=78&&art.error.isEmpty()&&!art.file.isEmpty()){
            if(artTarget==1)BarStyle.base=2;
            if(artTarget==2)BarStyle.focus=2;
        }
        if(!previous.equals(art.file)||enabled!=art.enabled||base!=BarStyle.base||focus!=BarStyle.focus)
            remember(()->{art.file=previous;art.enabled=enabled;art.error="";BarStyle.base=base;BarStyle.focus=focus;});
    }
    @Override public void onFilesDrop(List<java.nio.file.Path> files){
        if(picker!=null)return;
        if(barEditor!=null){if(!files.isEmpty())barEditor.file(files.getFirst());return;}
        if(page==15&&!files.isEmpty()&&profileAction==0){importProfile(files.getFirst());return;}
        if(page==11&&!files.isEmpty()&&edit==null&&confirm<0)selectArt(77,files.getFirst());
    }
    private int hintId=-1;
    private long hintSince;
    private boolean hoveredHint;

    static String hint(String title,String description){
        String name=title.strip(),detail=description.strip();
        if(detail.startsWith("flow.help")||detail.isBlank()||normalized(name).equals(normalized(detail)))return "";
        return detail;
    }
    static org.joml.Vector2i hintPosition(int sw,int sh,int mouse,int top,int rowHeight,int tw,int th){
        int margin=7;
        int below=top+rowHeight+margin,above=top-th-margin;
        int py=below+th+margin<=sh?below:above;
        return new org.joml.Vector2i(Math.clamp(mouse-tw/2,margin,Math.max(margin,sw-tw-margin)),
                Math.clamp(py,margin,Math.max(margin,sh-th-margin)));
    }
    private void hintAt(GuiGraphicsExtractor g,String text,int mouse,int top,int rowHeight,int id){
        if(text.isBlank())return;
        hoveredHint=true;
        if(hintId!=id){hintId=id;hintSince=System.nanoTime();return;}
        if(System.nanoTime()-hintSince<310000000L)return;
        var lines=font.split(Component.literal(text),Math.min(width-24,238));
        int screenTop=Math.round(height/2+(top-height/2)*menuScale);
        int screenMouse=Math.round(width/2+(mouse-width/2)*menuScale);
        g.setTooltipForNextFrame(font,lines,(sw,sh,mx,my,tw,th)->hintPosition(sw,sh,mx,screenTop,Math.round(rowHeight*menuScale),tw,th),screenMouse,screenTop,false);
    }
    void panel(GuiGraphicsExtractor g,double mx,double my){
        if(picker!=null){
            if(picker.panel(g,font,width,height,mx,my))picker=null;
            return;
        }
        if(barEditor!=null){
            int action=barEditor.panel(g,font,width,height,mx,my);
            if(action==2)picker=barEditor.picker();
            else if(action!=0)finishBar(action>0);
            return;
        }
        if(canvas!=null){
            if(g!=null){
                canvas.draw(g,font,width,height);
                button(g,mx,my,canvas.inset(width),canvas.toolbar(),75,16,tr("apply"),true);
                button(g,mx,my,width-canvas.inset(width)-77,canvas.toolbar(),77,16,tr("art.reset"),false);
            }else if(hit(mx,my,canvas.inset(width),canvas.toolbar(),75,16))finishCanvas(true);
            else if(hit(mx,my,width-canvas.inset(width)-77,canvas.toolbar(),77,16))canvas.reset();
            else canvas.start(mx,my);
            return;
        }
        hoveredHint=false;
        if(positioning){drawPanel(g,mx,my);return;}
        layout();
        if(g!=null){
            g.fillGradient(0,0,width,height,0x71060911,0xb2080d17);
            g.pose().pushMatrix();
            g.pose().translate(width/2,height/2);
            g.pose().scale(menuScale,menuScale);
            g.pose().translate(-(width/2),-(height/2));
        }
        try{drawPanel(g,localX(mx),localY(my));}
        finally{if(g!=null)g.pose().popMatrix();if(!hoveredHint)hintId=-1;}
    }
    private void drawPanel(GuiGraphicsExtractor g,double mx,double my){
        skin=MenuSkin.current();
        ACCENT=Themes.accent();
        PANEL=Themes.shade(0);TILE=Themes.shade(14);HOT=Themes.shade(33);
        int bg=Themes.panel();
        boolean bright=((bg>>16)*3+((bg>>8)&255)*6+(bg&255))>1350;
        TEXT=bright?0xff101722:0xffedf3ff;
        MUTED=bright?0xff304050:0xffa6b4c9;
        TILE=blend(PANEL,TEXT,7);HOT=blend(PANEL,TEXT,14);
        int contrast=Math.abs(luma(ACCENT)-luma(PANEL));
        if(contrast<80)ACCENT=blend(ACCENT,TEXT,60);
        if(skin!=null){
            ACCENT=skin.accent;PANEL=skin.panel;TILE=skin.panel;TEXT=skin.text;
            MUTED=blend(skin.secondary,TEXT,58);HOT=blend(PANEL,skin.secondary,28);
        }
        if(positioning){
            if(g!=null){
                g.fill(0,0,width,height,0x66060911);
                if(inspectPosition)InspectHud.INSTANCE.edit(g,true);
                else if(gearPosition)ArmorHud.INSTANCE.edit(g,true);else side.positionPreview(g);
                if(InspectHud.INSTANCE.moving||ArmorHud.INSTANCE.dragging)return;
                button(g,mx,my,4,4,82,16,"← "+tr("apply"),true);
                label(g,tr(gearPosition?"gear.drag":"side.drag"),92,8,width-98,TEXT);
            }else if(hit(mx,my,4,4,82,16)){
                finishPlacement();
            }else if(inspectPosition||gearPosition){
                lastGearX=mx;lastGearY=my;
                if(inspectPosition)InspectHud.INSTANCE.begin(mx,my);else ArmorHud.INSTANCE.begin(mx,my);
            }else side.begin(width,height,mx,my);
            return;
        }
        layout();
        boolean modal=edit!=null || confirm>=0;
        if(modal && g==null){popup(null,mx,my);return;}
        if(g!=null){
            long now=System.nanoTime();
            if(now-frame>500000000L)animations.clear();
            frame=now;
            if(page!=lastPage){lastPage=page;entered=frame;}
            
            for(int pad=4;pad>0;pad--)g.fill(x-pad,y-pad+1,x+w+pad,y+h+pad+2,0x17000000);
            g.fill(x,y,x+w,y+h,PANEL);
            g.outline(x,y,w,h,blend(PANEL,TEXT,22));
            g.fillGradient(body-4,y+1,x+w-1,y+h-1,blend(PANEL,ACCENT,6),PANEL);
            int length=Math.round((w-2)*timing.elapsed((frame-entered)/1e6f,235));
            if(length>0)g.fill(x+1,y,x+1+length,y+1,blend(PANEL,ACCENT,75));
        }
        if(modal){mx=-1;my=-1;}
        if(g!=null){
            if(Themes.preset<5){
                int side=body-x-6;
                if(skin!=null)skin.background(g,x+1,y+1,w-2,h-2,body);
                else Themes.backdrop(g,x+1,y+1,w-2,h-2,side);
                
                if(skin==null)for(int j=0;j<side;j++){
                    int alpha=Math.clamp(320-(j*460/side),0,225);
                    g.fill(x+1+j,y+1,x+2+j,y+h-1,(alpha<<24)|Themes.panel());
                }
                g.outline(x,y,w,h,blend(PANEL,ACCENT,78));
                for(int dx:new int[]{x,x+w-14})for(int dy:new int[]{y,y+h-2})g.fill(dx,dy,dx+14,dy+2,ACCENT);
            }else g.fill(x+1,y+1,body-5,y+h-1,blend(PANEL,TEXT,4));
            if(Themes.preset==5)g.fill(body-6,y+1,body-5,y+h-1,blend(PANEL,TEXT,12));
        }
        for(int i=0;i<17;i++){
            int top=y+(h-step*17)/2+i*step;
            int left=x+4,span=body-left-9;
            if(Themes.preset<5)span=Math.min(span,Math.max(85,span*57/100));
            boolean over=hit(mx,my,left,top,span,step);
            if(g==null){
                if(over){navigate(i);return;}
                continue;
            }
            boolean active=i==page&&query.isEmpty();
            float focus=animate(10+i,active?1:over?.48f:0,160);
            if(Themes.preset<5){
                if(skin!=null)skin.nav(g,i,left,top,span,step-1,active,over);
                else if(over&&!active)surface(g,left,top,span,step-1,blend(PANEL,ACCENT,18));
                if(skin==null)GalleryControls.nav(g,i,left,top,step,span,active);
            }else if(focus>0){
                surface(g,left,top,span,step-1,blend(PANEL,ACCENT,4+Math.round(34*focus)));
                if(active&&Themes.preset<5)g.outline(left,top,span,step-1,ACCENT);
            }
            if(active&&Themes.preset>=5){
                int marker=Math.round(animate(1,top,185));
                g.fill(left,marker+1,left+2,marker+step-2,ACCENT);
                g.fill(left+span-7,top+step/2-1,left+span-4,top+step/2+2,ACCENT);
            }
            int baseline=top+(step-8)/2;
            int color=active||i==16?ACCENT:over?TEXT:MUTED;
            if(Themes.preset<5)color=i==16?ACCENT:TEXT;
            if(Themes.preset>=5)icon(g,i,left+6,baseline,color);
            String caption=i==16?"HUD":tr("tab"+i).replace("★ ","");
            if(Themes.preset<5&&font.width(caption)>span-19){
                float scale=Math.min(1f,(span-16f)/font.width(caption));
                g.pose().pushMatrix();
                g.pose().translate(left+16,baseline+4*(1-scale));
                g.pose().scale(scale,scale);
                g.text(font,caption,0,0,TEXT);
                g.pose().popMatrix();
            }else label(g,caption,left+18,baseline,span-19,active||over?TEXT:color);
        }
        if(page==15){profilePanel(g,mx,my);return;}
        int span=right-body;
        if(g!=null){
            ensureSearch();
            if(skin!=null){
                skin.card(g,body,y+4,span-20,17,searching,false);
                skin.icon(g,17,body+4,y+7,11);
            }else if(Themes.preset<5)GalleryControls.search(g,body,y+4,span-20,17,searching);
            else button(g,mx,my,body,y+4,span-20,17,"",searching);
            searchBox.extractWidgetRenderState(g,(int)mx,(int)my,0);
            if(skin!=null)skin.icon(g,22,right-15,y+6,13);
            else if(Themes.preset<5)g.text(font,"×",right-12,y+8,ACCENT);
            else button(g,mx,my,right-18,y+4,18,17,"×",false);
            if(hit(mx,my,right-18,y+4,18,17))
                hintAt(g,query.isBlank()?"← HUD":tr("clearSearch"),(int)mx,y+4,17,1);
        }
        List<Integer> ids=visible();
        offset=Math.min(offset,Math.max(0,ids.size()-rows));
        if(g!=null && ids.isEmpty())label(g,tr(page==8&&query.isEmpty()?"noStars":"empty"),body+3,y+35,span-6,MUTED);
        for(int i=0;i<rows && i+offset<ids.size();i++){
            Setting s=registry.get(ids.get(i+offset));
            int b=y+25+i*24;
            boolean over=hit(mx,my,body,b,span,22);
            if(page==10 && over && slider==null)demoId=s.id;
            if(g!=null){
                float hover=animate(10000+s.id,over?1:0,135);
                float appear=timing.elapsed(Math.max(0,(frame-entered)/1e6f-i*16),160);
                int tile=blend(TILE,HOT,Math.round(hover*100));
                int fill=blend(PANEL,tile,65+Math.round(35*appear));
                if(skin!=null)skin.card(g,body,b,span,22,false,over);
                else surface(g,body,b,span,22,Themes.preset<5?(fill&0xffffff)|0xd0000000:fill);
                if(skin==null&&Themes.preset<5)g.fill(body+2,b+21,right-2,b+22,(ACCENT&0xffffff)|0x44000000);
                int reach=Math.round(10*hover);
                if(reach>0)g.fill(body,b+11-reach,body+2,b+11+reach,ACCENT);
                if(over && slider==null){
                    int area=mx<body+16?1:mx>=right-16&&!s.info()?2:0;
                    String help=area==1?tr("star"):area==2?tr("single"):hint(s.name(),tr("help"+s.id));
                    hintAt(g,help,(int)mx,b,22,10+s.id*3+area);
                }
                if(skin!=null&&!favorites.contains(s.id))skin.icon(g,8,body+4,b+6,10);
                else g.text(font,favorites.contains(s.id)?"★":"☆",body+4,b+7,favorites.contains(s.id)?0xffffd46a:MUTED);
                if(s.info())label(g,s.name(),body+18,b+7,span-21,s.id==2050||s.id==2040||s.id==2030||s.id==2020||s.id==2010||s.id==25||s.id==33||s.id==60||s.id==77||s.id==78||s.id==84||s.id==114||s.id==115?ACCENT:MUTED);
                else drawValue(g,s,b);
            }else if(over){
                if(mx<body+16){
                    if(!favorites.add(s.id)) favorites.remove(s.id);
                    remember(()->{if(!favorites.add(s.id))favorites.remove(s.id);});
                }else if(s.info()){
                    if(s.id==2050)InventoryStudio.open(this);else if(s.id==2040)MenuStyle.open(this);else if(s.id==2030)OwnerCape.open(); else if(s.id==2020){barEditor=new BarEditor(artTarget);}
                    else if(s.id==2010){artTarget=0;canvas=new ArtCanvas(art);}
                    else if(s.id==77||s.id==78||s.id==84)selectArt(s.id,null);
                    else if(s.id==60||s.id==114||s.id==115){inspectPosition=s.id==115;gearPosition=s.id==114;positioning=true;}
                    else if(s.id==25||s.id==33)confirm=s.id;
                }else if(mx>=right-16) confirm=s.id;
                else if(s.toggle())change(s,1-s.get.getAsInt());
                else if(!s.choice()&&!s.color() && mx<right-62 && my>=b+12){
                    slider=s; startValue=s.get.getAsInt();moveSlider(mx);
                }else{
                    if(s.color()){picker=new ColorPicker(s.get.getAsInt(),n->change(s,n));return;}
                    edit=s; input=s.value(s.get.getAsInt()).replace("#","");replace=true;
                }
                return;
            }
        }
        if(g!=null && ids.size()>rows){
            int top=y+25+offset*24*rows/ids.size();
            g.fill(right+1,top,right+3,top+24*rows*rows/ids.size(),ACCENT);
        }
        if(page==0&&query.isBlank()&&dashboard(g,mx,my))return;
        int footer=y+h-(Themes.preset<5?29:21);
        int footerHeight=Themes.preset<5?23:17;
        if(g!=null && page==13){
            int top=y+25+rows*24;
            ArmorHud.INSTANCE.draw(g,body,top,span,footer-top-2,true);
         }else if(g!=null && page==14){
                int top=y+25+rows*24;
                Extras.panel(g,body,top,span,footer-top-2,Extras.editing==0?Extras.v:Extras.custom[Extras.editing-1]);
                label(g,tr("theme.style"+Themes.preset),body+8,top+7,span-16,TEXT);
        }else if(g!=null && page==12){
            int top=y+25+rows*24;
            InspectHud.INSTANCE.preview(g,body,top,span,footer-top-2);
        }else if(g!=null && page==11){
            InventoryArt art=targetArt();
            int top=y+25+rows*24,ph=footer-top-2,pw=Math.min(span/2,ph*3/2);
            g.fill(body,top,body+pw,top+ph,0xffbbbbbb);
            if(artTarget!=0){
                int hh=artTarget==1?Math.min(ph,pw*22/182):Math.min(ph,pw);
                art.sprite(g,body,top+(ph-hh)/2,artTarget==1?pw:hh,hh,-1);
            }else if(art.draw(g,body,top,pw,ph)){
                art.frame(g,body,top,pw,ph);
                for(int i=0;i<3;i++)art.cell(g,body+pw/2-26+i*18,top+ph/2-8);
            }
            label(g,tr("art.drop"),body+pw+5,top+3,span-pw-6,ACCENT);
            label(g,art.error.isEmpty()?art.file:tr("art."+art.error),body+pw+5,top+16,span-pw-6,TEXT);
        }else if(g!=null && page==1){
            int top=y+25+rows*24;
            demoDock.enabled=dock.enabled;
            demoDock.zoom=dock.zoom;
            demoDock.lift=dock.lift;
            demoDock.gap=dock.gap;
            demoDock.duration=dock.duration;
            demoDock.radius=dock.radius;
            demoDock.preview(g,body,top,span,footer-top-2);
        }else if(g!=null && page==9){
            int top=y+25+rows*24;
            side.sample(g,body,top,span,footer-top-2);
        }else if(g!=null && page==10){
            timing.preview(g,body,footer-23,span,slider==null?demoId:slider.id);
        }else if(g!=null && h>=210)preview(g,footer-24);
        if(button(g,mx,my,body,footer,span/2-1,footerHeight,"↶ "+tr("undo"),!history.isEmpty()))undo();
        if(page!=8 && query.isBlank()){
            if(button(g,mx,my,body+span/2+1,footer,span-span/2-1,footerHeight,tr("section"),false))confirm=100;
        }else if(g!=null)label(g,tr("found")+" "+ids.size(),body+span/2,footer+4,span/2-8,MUTED);
        if(modal)popup(g,-1,-1);
    }
    private void preview(GuiGraphicsExtractor g,int top){
        int n=page==6?20:13;
        int rgb=registry.get(n).get.getAsInt();
        if(page==5){
            for(int i=0;i<4;i++){
                int a=body+2+i*21;
                g.fill(a,top,a+18,top+18,TILE);
                if(i%2==0 && glow){
                    int opacity=intensity;
                    if(timing.enabled && highlightStyle==2)opacity=(int)(opacity*(.7+.3*Math.sin(System.currentTimeMillis()/210.0)));
                    g.fill(a,top,a+18,top+18,opacity<<24|rgb);
                    if(highlightStyle==1){
                        for(int dx:new int[]{0,13})for(int dy:new int[]{0,13}){
                            g.fill(a+dx,top+(dy==0?0:16),a+dx+5,top+(dy==0?2:18),0xff000000|rgb);
                            g.fill(a+(dx==0?0:16),top+dy,a+(dx==0?2:18),top+dy+5,0xff000000|rgb);
                        }
                    }
                }
            }
            label(g,tr("style"+highlightStyle),body+93,top+5,right-body-96,MUTED);
        }else if(page==6 && notices){
            int opacity=alpha*255/100;
            if(background)g.fill(body,top,right,top+19,(opacity*3/4)<<24);
            label(g,Component.translatable("item.minecraft.iron_ingot").getString()+" × 8"+(totals?" (536)":""),body+7,top+5,right-body-10,opacity<<24|rgb);
        }else{
            label(g,"InterfaceFlow  /  P"+activeProfile+"    ·    Ctrl+F    ·    Ctrl+Z",body+2,top+6,right-body-4,MUTED);
        }
    }

    private void drawValue(GuiGraphicsExtractor g,Setting s,int b){
        int n=s.get.getAsInt();
        String value=s.value(n);
        int space=right-body-38;
        int field=s.choice()?Math.min(space/2,font.width(value)+13):s.color()?60:s.toggle()?54:42;
        int a=right-18-field;
        boolean bar=!s.choice()&&!s.color()&&!s.toggle();
        label(g,s.name(),body+18,b+(bar?3:7),space-field,TEXT);
        if(bar){
            int end=right-62;
            g.fill(body+18,b+15,end,b+18,0xff101722);
            int thumb=body+18+(end-body-18)*Math.clamp(n-s.min,0,s.max-s.min)/(s.max-s.min);
            if(skin!=null)skin.slider(g,body+18,b+15,end,thumb);
            else{
            g.fill(body+18,b+15,thumb,b+18,ACCENT);
            g.fill(thumb-2,b+13,thumb+3,b+20,blend(TILE,ACCENT,60));
            g.fill(thumb-1,b+14,thumb+2,b+19,TEXT);}
        }
        if(s.color())g.fill(a,b+5,a+10,b+17,0xff000000|n);
        if(s.toggle()){
            float state=animate(20000+s.id,n,155);
            int track=blend(blend(TILE,MUTED,48),ACCENT,Math.round(100*state));
            if(Themes.preset<5)GalleryControls.toggle(g,a,b+6,track,state);
            else{
            surface(g,a,b+7,15,8,track);
            int knob=a+1+Math.round(7*state);
            g.fill(knob,b+8,knob+6,b+14,blend(TEXT,PANEL,Math.round(88*state)));}
        }
        int pad=s.color()?12:s.toggle()?(Themes.preset<5?23:17):0;
        label(g,value+(s.choice()?" ▾":""),a+pad,b+7,field-pad,s.toggle()&&n==0?MUTED:ACCENT);
        if(skin!=null)skin.icon(g,18,right-14,b+6,10);
        else g.text(font,"↺",right-13,b+7,MUTED);
    }
    private int startValue;
    boolean dragMenu(double mx,double my){
        if(picker!=null){picker.move(mx,my);return true;}
        if(barEditor!=null){barEditor.move(mx,my);return true;}
        if(canvas!=null){canvas.drag(mx,my);return true;}
        if(inspectPosition||gearPosition){
            if(inspectPosition)InspectHud.INSTANCE.drag(mx-lastGearX,my-lastGearY);else ArmorHud.INSTANCE.drag(mx-lastGearX,my-lastGearY);
            lastGearX=mx;lastGearY=my;return true;
        }
        if(positioning){side.move(width,height,mx,my);return true;}
        if(slider!=null)moveSlider(localX(mx));
        return true;
    }
    private void moveSlider(double mx){
            double t=Math.clamp((mx-body-18)/(right-body-80),0,1);
            slider.set.accept(slider.min+(int)Math.round(t*(slider.max-slider.min)));
    }
    boolean releaseMenu(){
        if(picker!=null){picker.release();return true;}
        if(barEditor!=null){barEditor.release();return true;}
        if(canvas!=null){canvas.dragging=false;return true;}
        if(inspectPosition){InspectHud.INSTANCE.end();return true;}
        if(gearPosition){ArmorHud.INSTANCE.end();return true;}
        if(positioning){side.end();return true;}
        if(slider!=null){commit(slider,startValue);slider=null;}
        return true;
    }
    private int parsed(){
        if(edit.color() && input.length()!=6)return -1;
        try{
            int n=Integer.parseInt(input,edit.color()?16:10);
            return n>=edit.min && n<=edit.max?n:-1;
        }catch(NumberFormatException ex){return -1;}
    }
    private void popup(GuiGraphicsExtractor g,double mx,double my){
        int a=width/2-110, ht=edit!=null&&edit.choice()?28+18*(edit.max+1):96;
        int b=(height-ht)/2;
        if(g!=null){
            g.fill(-w,-h,width+w,height+h,0xb0080c14);
            g.fill(a,b,a+220,b+ht,PANEL);
            g.outline(a,b,220,ht,ACCENT);
            String title=confirm==100?tr("tab"+page):confirm>=0?registry.get(confirm).name():edit.name();
            label(g,title,a+9,b+8,188,TEXT);
        }
        if(button(g,mx,my,a+198,b+3,18,16,"×",false)||g==null&&!hit(mx,my,a,b,220,ht)){
            edit=null;confirm=-1;return;
        }
        if(confirm>=0){
            if(g!=null){
                label(g,tr("sure"),a+9,b+27,202,ACCENT);
                if(confirm==25)label(g,tr("warning"),a+9,b+45,202,MUTED);
            }
        }else if(edit.choice()){
            for(int i=0;i<=edit.max;i++)
                if(button(g,mx,my,a+8,b+22+i*18,204,16,edit.value(i),edit.get.getAsInt()==i)){
                    change(edit,i);return;
                }
            return;
        }else{
            int n=parsed();
            if(g!=null){
                g.fill(a+8,b+23,a+212,b+42,replace?HOT:TILE);
                label(g,(edit.color()?"#":"")+input+"_",a+14,b+29,110,n<0?0xffff8279:TEXT);
                if(edit.color()&&n>=0){
                    g.fill(a+148,b+26,a+179,b+39,0xff000000|n);
                    g.fill(a+179,b+26,a+209,b+39,((edit.id==13?intensity:edit.id==20?alpha*255/100:edit.id==47?side.get(SideInventory.Option.ALPHA)*255/100:255)<<24)|n);
                }else if(!edit.color()){
                    label(g,edit.min+" – "+edit.max,a+130,b+29,80,MUTED);
                    g.fill(a+8,b+50,a+212,b+56,TILE);
                    if(n>=0)g.fill(a+8,b+50,a+8+204*(n-edit.min)/(edit.max-edit.min),b+56,ACCENT);
                }
            }
            if(edit.color())for(int i=0;i<palette.length;i++){
                int px=a+9+i*26;
                if(g!=null)g.fill(px,b+47,px+21,b+63,palette[i]);
                else if(hit(mx,my,px,b+47,21,16)){
                    input=edit.value(palette[i]&0xffffff).substring(1);replace=true;return;
                }
            }
        }
        if(button(g,mx,my,a+8,b+70,100,18,tr("cancel"),false)){edit=null;confirm=-1;return;}
        if(button(g,mx,my,a+112,b+70,100,18,tr("apply"),true))accept();
    }
    private void accept(){
        if(confirm>=0)reset();
        else if(edit!=null&&!edit.choice()&&parsed()>=0)change(edit,parsed());
    }
    @Override public boolean charTyped(CharacterEvent event){
        if(picker!=null){picker.type(event.codepointAsString());return true;}
        if(page<0)return super.charTyped(event);
        if(!event.isAllowedChatCharacter()||confirm>=0)return true;
        String c=event.codepointAsString();
        if(page==15){
            if(profileAction>=1&&profileAction<=3&&profileName.length()<24)profileName+=c;
            return true;
        }
        if(edit!=null){
            if(!edit.choice()&&c.matches(edit.color()?"[a-fA-F0-9]":"[0-9]")){
                if(replace)input="";
                replace=false;
                if(input.length()<6)input+=c.toUpperCase(Locale.ROOT);
            }
        }else if(searching){searchBox.charTyped(event);}
        return true;
    }
    private String shorten(String text){
        return text.isEmpty()?"":text.substring(0,text.offsetByCodePoints(text.length(),-1));
    }
    boolean menuKey(KeyEvent event){
        if(picker!=null){if(picker.key(event))picker=null;return true;}
        if(barEditor!=null){
            if(event.key()==KEY_ESCAPE)finishBar(false);
            if(event.key()==KEY_RETURN||event.key()==KEY_NUMPADENTER)finishBar(true);
            return true;
        }
        if(canvas!=null){
            if(event.key()==KEY_ESCAPE)finishCanvas(false);
            else if(event.key()==KEY_RETURN||event.key()==KEY_NUMPADENTER)finishCanvas(true);
            return true;
        }
        int key=event.key();
        if(page==15&&profileAction!=0){
            if(key==KEY_ESCAPE)profileAction=0;
            if(key==KEY_BACKSPACE)profileName=shorten(profileName);
            if(key==KEY_RETURN||key==KEY_NUMPADENTER)finishProfile();
            return true;
        }
        if(positioning){
            if(key==KEY_ESCAPE||key==KEY_RETURN){finishPlacement();}
            return true;
        }
        if(searching&&key!=KEY_ESCAPE&&key!=KEY_RETURN&&key!=KEY_NUMPADENTER&&!toggleEditor.matches(event)){
            searchBox.keyPressed(event);
            return true;
        }
        if(key==KEY_ESCAPE){
            releaseMenu();
            if(confirm>=0||edit!=null){confirm=-1;edit=null;}
            else if(searching||!query.isEmpty()){clearSearch();}
            else {page=-1;offset=0;}
        }else if(key==KEY_RETURN||key==KEY_NUMPADENTER){accept();focusSearch(false);}
        else if(key==KEY_BACKSPACE){
            if(edit!=null){input=replace?"":shorten(input);replace=false;}
            else if(searching){query=shorten(query);offset=0;}
        }else if(edit==null&&confirm<0){
            if(toggleEditor.matches(event)){releaseMenu();onClose();return true;}
            if(key==KEY_F && event.hasControlDown()){if(page==15)navigate(0);layout();focusSearch(true);}
            if(key==KEY_Z && (event.modifiers()&MOD_CONTROL)!=0)undo();
        }
        return true;
    }

    private static int luma(int rgb){return (((rgb>>16)&255)*3+((rgb>>8)&255)*6+(rgb&255))/10;}
    private static int blend(int a,int b,int percent){
        int color=0xff000000;
        for(int shift=0;shift<24;shift+=8)
            color|=(((a>>shift)&255)*(100-percent)+((b>>shift)&255)*percent)/100<<shift;
        return color;
    }
    // Seven rows per glyph, independent of the selected Minecraft font.
    private static final int[][] GLYPHS={
        {0,127,16,0,4,127,4},{0,127,73,73,73,127,0},{62,34,127,73,127,65,127},
        {64,126,64,0,16,124,16},{0,127,85,107,65,127,0},{8,8,28,127,28,8,8},
        {8,28,34,34,34,127,8},{12,50,85,65,126,24,16},{8,8,127,62,28,54,34},
        {127,81,81,81,81,81,127},{0,68,102,119,102,68,0},{127,65,81,69,75,85,127},
        {28,42,73,119,73,42,28},{54,107,65,34,34,34,62},{8,20,34,65,65,34,28},
        {28,34,34,28,0,62,65},{8,16,32,127,32,16,8}
    };
    private void icon(GuiGraphicsExtractor g,int id,int x,int y,int color){
        for(int j=0;j<7;j++){
            int mask=GLYPHS[id][j];
            for(int i=0;i<7;i++)if((mask&(64>>i))!=0)g.fill(x+i,y+j,x+i+1,y+j+1,color);
        }
    }
    private void navigate(int i){
        profileAction=0;status="";page=i==16?-1:i;
        clearSearch();
    }
    private final String buildLabel=net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("inventoryfade").orElseThrow().getMetadata().getVersion().getFriendlyString();
    private static final int[] QUICK={1,9,13,11,14,15};
    private boolean dashboard(GuiGraphicsExtractor g,double mx,double my){
        int top=y+(Themes.preset<5?80:76),span=right-body;
        int end=y+h-(Themes.preset<5?59:h>=210?50:26);
        if(h>=210){
            int bannerHeight=Themes.preset<5?43:33;
            if(g!=null){
                g.fill(body,top,right,top+bannerHeight,blend(PANEL,ACCENT,9));
                if(Themes.preset<5){
                    if(skin!=null)skin.banner(g,body,top,span,bannerHeight);
                    else Themes.banner(g,body,top,span,bannerHeight);
                }
                if(Themes.preset==5)g.fill(body,top,body+2,top+bannerHeight,ACCENT);
                top+=(bannerHeight-33)/2;
                int pad=Themes.preset<5?Math.max(26,span/9):9;
                label(g,"InterfaceFlow",body+pad,top+6,span/2-pad,TEXT);
                label(g,buildLabel.replace("+fabric",""),body+pad,top+19,span/2-pad,MUTED);
                label(g,profileNames[activeProfile-1],body+span/2+6,top+6,span/2-5,TEXT);
                label(g,tr("theme.style"+Themes.preset),body+span/2+6,top+19,span/2-5,ACCENT);
            }
            top=y+(Themes.preset<5?128:117);
        }
        int gap=Themes.preset<5?7:0;
        int row=(end-top-13-gap)/3;
        if(g!=null&&Themes.preset<5){
            if(skin!=null){
                g.fill(body,top-1,right,end,(skin.base&0xffffff)|0xa0000000);
                g.fill(body,top-1,right,top+11,(skin.panel&0xffffff)|0xec000000);
                g.fill(body,top-1,body+2,top+11,ACCENT);
            }else g.fill(body,top-1,right,top+11,blend(PANEL,ACCENT,9));
            label(g,tr("design.open"),body+5,top+1,span-24,ACCENT);
            g.fill(right-18,top+4,right-5,top+5,ACCENT);
            g.fill(right-10,top+5,right-7,top+6,ACCENT);
        }else if(button(g,mx,my,body,top-1,span,13,tr("design.open"),true)){
            navigate(16);Designer.start();return true;
        }
        for(int i=0;i<QUICK.length;i++){
            int id=QUICK[i],a=body+gap+(span-gap+4)/2*(i%2),b=top+13+gap+i/2*row,w=(span-3*gap-4)/2;
            boolean hover=hit(mx,my,a,b,w,row-(Themes.preset<5?5:2));
            if(g==null){if(hover){navigate(id);return true;}continue;}
            if(Themes.preset<5){
                if(skin!=null)skin.tile(g,id,a,b,w,row-5,hover);
                else GalleryControls.tile(g,i,a,b,w,row-5,hover);
                int pad=36;
                label(g,tr("tab"+id),a+pad,b+(row-13)/2,w-pad-(skin==null?3:16),TEXT);
                continue;
            }
            g.fill(a,b,a+w,b+row-2,hover?HOT:TILE);
            
            int line=b+(row-10)/2;
            icon(g,id,a+5,line,ACCENT);
            label(g,tr("tab"+id),a+17,line,w-21,TEXT);
        }
        return false;
    }

    private int profileAction;
    private String profileName="",status="";
    private final java.nio.file.Path exports=java.nio.file.Path.of("config","interfaceflow","profiles").toAbsolutePath();

    private void selectProfile(int i){
        history.clear();profileAction=0;status="";
        switchProfile(i);
    }
    private void cycleProfile(int step){
        for(int j=1;j<=PROFILE_COUNT;j++){
            int i=Math.floorMod(activeProfile-1+j*step,PROFILE_COUNT);
            if(layoutProfiles[i]!=null){selectProfile(i);return;}
        }
    }
    private void createProfile(Properties data,String name){
        for(int i=3;i<PROFILE_COUNT;i++)if(layoutProfiles[i]==null){
            profileNames[i]=name;
            layoutProfiles[i]=data;
            selectProfile(i);
            return;
        }
        status=tr("profiles.full");
    }
    private void finishProfile(){
        int action=profileAction;
        int index=activeProfile-1;
        String name=profileName.strip();
        if(action!=4&&name.isEmpty())return;
        profileAction=0;
        if(action==1||action==2){
            var data=new Properties();
            data.putAll(action==1?defaults:currentLayout());
            createProfile(data,name);
        }else if(action==3){
            profileNames[index]=name;saveConfig();
        }else if(action==4&&index>=3){
            selectProfile(0);
            layoutProfiles[index]=null;profileNames[index]=null;
            saveConfig();
        }
    }
    private void exportProfile(){
        try{
            java.nio.file.Files.createDirectories(exports);
            var data=currentLayout();
            data.setProperty("interfaceflow.profile","1");
            data.setProperty("name",profileNames[activeProfile-1]);
            var dest=exports.resolve("P"+activeProfile+"-"+System.currentTimeMillis()+".properties");
            try(var writer=java.nio.file.Files.newBufferedWriter(dest,java.nio.file.StandardOpenOption.CREATE_NEW)){
                data.store(writer,"InterfaceFlow");
            }
            status=dest.getFileName().toString();
        }catch(Exception e){status=tr("profiles.error");}
    }
    private void importProfile(java.nio.file.Path path){
        try{
            if(!path.toString().endsWith(".properties")||!java.nio.file.Files.isRegularFile(path)
                    ||java.nio.file.Files.size(path)>262144)throw new java.io.IOException();
            var data=new Properties();
            try(var reader=java.nio.file.Files.newBufferedReader(path)){data.load(reader);}
            if(!"1".equals(data.getProperty("interfaceflow.profile")))throw new java.io.IOException();
            String name=data.getProperty("name","Import").strip();
            if(name.isBlank()||name.length()>24||name.chars().anyMatch(Character::isISOControl))throw new java.io.IOException();
            var safe=new Properties();
            for(String k:defaults.stringPropertyNames()){
                String v=data.getProperty(k,defaults.getProperty(k));
                if(k.equals("art.file")&&!v.isEmpty()&&!InventoryArt.valid(v))throw new java.io.IOException();
                safe.setProperty(k,v);
            }
            createProfile(safe,name);
        }catch(Exception e){status=tr("profiles.error");}
    }
    private void profilePanel(GuiGraphicsExtractor g,double mx,double my){
        int span=right-body,half=span/2,top=y+8;
        String current="P"+activeProfile+"  "+profileNames[activeProfile-1];
        if(profileAction!=0){
            if(g!=null){
                label(g,tr("profiles."+profileAction),body,top+6,span,ACCENT);
                g.fill(body,top+25,right,top+48,TILE);
                label(g,profileAction==4?current+" ?":profileName+"_",body+5,top+32,span-10,TEXT);
            }
            if(button(g,mx,my,body,top+57,half-2,19,tr("cancel"),false))profileAction=0;
            if(button(g,mx,my,body+half,top+57,half,19,tr("apply"),true))finishProfile();
            return;
        }
        if(button(g,mx,my,body,top,23,20,"<",false))cycleProfile(-1);
        if(button(g,mx,my,right-23,top,23,20,">",false))cycleProfile(1);
        if(g!=null)label(g,current,body+30,top+6,span-58,ACCENT);
        for(int i=1;i<=6;i++){
            int a=body+(i-1)%2*half,b=top+30+(i-1)/2*23;
            if(button(g,mx,my,a,b,half-2,20,tr("profiles."+i),false)){
                status="";
                if(i==4&&activeProfile<=3){status=tr("profiles.lock");return;}
                if(i==5){exportProfile();return;}
                if(i==6){
                    try{java.nio.file.Files.createDirectories(exports);com.mojang.blaze3d.Blaze3D.openPath(exports);}
                    catch(Exception e){status=tr("profiles.error");}
                    return;
                }
                profileAction=i;
                profileName=i==3?profileNames[activeProfile-1]:"";
                return;
            }
        }
        if(g!=null){
            label(g,tr("profiles.drop"),body,top+106,span,MUTED);
            label(g,status.isEmpty()?tr("profiles.wheel"):status,body,top+124,span,TEXT);
        }
    }
}










































































































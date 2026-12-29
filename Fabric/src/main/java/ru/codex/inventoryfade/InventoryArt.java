package ru.codex.inventoryfade;

import java.nio.file.*;
import net.minecraft.client.gui.screens.inventory.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import javax.imageio.stream.FileImageInputStream;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import static ru.codex.inventoryfade.InventoryFade.Client.tr;

public final class InventoryArt {
    public static final InventoryArt INSTANCE=new InventoryArt();
    static final Path DIR=Path.of("config","interfaceflow","backgrounds").toAbsolutePath();
    private final Identifier ID;
    private final boolean soften;
    private DynamicTexture texture;
    private InventoryArt(){this("background",true);}
    private final String folder;
    InventoryArt(String name,boolean soften){
        folder=name.equals("background")?"inventory":name.equals("hotbar")?"hotbar":name.equals("hotbar_selection")?"selection":name.startsWith("slot_1")?"selection-slots":"hotbar-slots";
        ID=Identifier.fromNamespaceAndPath("inventoryfade",name);
        this.soften=soften;
    }
    int wide=100,tall=100;
    boolean enabled;
    int mode,opacity=45,zoom=100,x=50,y=50;
    String file="",loaded="",error="";
    private String requested;
    private int iw,ih;
    private int light,dark,tint;

    // Vote by hue so highlights and shadows of the same color stay together.
    static int dominant(BufferedImage image){
        long[] votes=new long[24];
        int best=0;
        float[] hsb=new float[3];
        int step=Math.max(1,Math.max(image.getWidth(),image.getHeight())/96);
        for(int j=0;j<image.getHeight();j+=step)for(int i=0;i<image.getWidth();i+=step){
            int c=image.getRGB(i,j);
            if((c>>>24)<64)continue;
            java.awt.Color.RGBtoHSB(c>>16&255,c>>8&255,c&255,hsb);
            if(hsb[1]<.14f||hsb[2]<.11f)continue;
            int bin=Math.round(hsb[0]*24)%24;
            votes[bin]+=Math.round((c>>>24)*hsb[1]*(.45f+hsb[2]));
            if(votes[bin]>votes[best])best=bin;
        }
        return votes[best]==0?0xffa6b2c0:java.awt.Color.HSBtoRGB(best/24f,.56f,.94f);
    }
    private static int mix(int a,int b,int percent){
        int rgb=0;
        for(int shift=0;shift<=16;shift+=8)
            rgb|=(((a>>shift&255)*(100-percent)+(b>>shift&255)*percent)/100)<<shift;
        return rgb;
    }
    void frame(GuiGraphicsExtractor g,int x,int y,int w,int h){
        g.outline(x,y,w,h,0xff000000|dark);
        g.outline(x+1,y+1,w-2,h-2,0xff000000|light);
        g.outline(x+2,y+2,w-4,h-4,0xdc000000|tint);
    }
    void cell(GuiGraphicsExtractor g,int x,int y){
        // Adjacent slots have an 18 px pitch. Keep both edges inside that pitch.
        g.fill(x,y,x+16,y+16,0x9877797d);
        g.fill(x-1,y-1,x+17,y,0xe5323439);
        g.fill(x-1,y,x,y+16,0xe5323439);
        g.fill(x-1,y+16,x+17,y+17,0xd6c4c7cb);
        g.fill(x+16,y,x+17,y+16,0xd6c4c7cb);
    }
        private record Frame(BufferedImage image,int delay){}
    private java.util.List<Frame> frames=java.util.List.of();
    private int index;
    private long deadline;
    private static int field(org.w3c.dom.Node n,String key,int fallback){
        var attr=n.getAttributes().getNamedItem(key);
        return attr==null?fallback:Integer.parseInt(attr.getNodeValue());
    }
    private java.util.List<Frame> animation(Path path){
        // Eighteen independent slot animations can be resident at once.
        final int pixelBudget=ID.getPath().startsWith("slot_")?1048576:12582912;
        try{
            String name=path.getFileName().toString();
            var list=new java.util.ArrayList<Frame>();
            if(name.toLowerCase(java.util.Locale.ROOT).endsWith(".gif")){
                if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>16777216)return list;
                try(var in=new FileImageInputStream(path.toFile())){
                    var reader=ImageIO.getImageReadersByFormatName("gif").next();
                    try{
                        reader.setInput(in);
                        var root=reader.getStreamMetadata().getAsTree("javax_imageio_gif_stream_1.0");
                        var desc=root.getFirstChild();
                        while(desc!=null&&!desc.getNodeName().equals("LogicalScreenDescriptor"))desc=desc.getNextSibling();
                        if(desc==null)return list;
                        int w=field(desc,"logicalScreenWidth",0),h=field(desc,"logicalScreenHeight",0);
                        if(w<1||h<1||w>2048||h>2048)return list;
                        int count=Math.min(120,Math.max(1,reader.getNumImages(true)));
                        double ratio=Math.min(1,Math.sqrt((double)pixelBudget/(w*(double)h*count)));
                        int cw=Math.max(1,(int)(w*ratio)),ch=Math.max(1,(int)(h*ratio));
                        BufferedImage canvas=new BufferedImage(cw,ch,BufferedImage.TYPE_INT_ARGB);
                        for(int j=0;j<count;j++){
                            try{
                                if(reader.getWidth(j)>w||reader.getHeight(j)>h)break;
                            }catch(IndexOutOfBoundsException end){break;}
                            int x=0,y=0,delay=100;
                            String disposal="";
                            var metadata=reader.getImageMetadata(j).getAsTree("javax_imageio_gif_image_1.0");
                            for(var node=metadata.getFirstChild();node!=null;node=node.getNextSibling()){
                                if(node.getNodeName().equals("ImageDescriptor")){
                                    x=field(node,"imageLeftPosition",0);y=field(node,"imageTopPosition",0);
                                }else if(node.getNodeName().equals("GraphicControlExtension")){
                                    delay=Math.max(20,field(node,"delayTime",10)*10);
                                    disposal=node.getAttributes().getNamedItem("disposalMethod").getNodeValue();
                                }
                            }
                            var frame=reader.read(j);
                            var image=new BufferedImage(cw,ch,BufferedImage.TYPE_INT_ARGB);
                            var graphics=image.createGraphics();
                            graphics.drawImage(canvas,0,0,null);
                            graphics.scale((double)cw/w,(double)ch/h);
                            graphics.drawImage(frame,x,y,null);graphics.dispose();
                            list.add(new Frame(image,delay));
                            if(!disposal.equals("restoreToPrevious")){
                                graphics=canvas.createGraphics();
                                graphics.setComposite(java.awt.AlphaComposite.Src);
                                graphics.drawImage(image,0,0,null);
                                if(disposal.equals("restoreToBackgroundColor")){
                                    graphics.setComposite(java.awt.AlphaComposite.Clear);
                                    graphics.scale((double)cw/w,(double)ch/h);
                                    graphics.fillRect(x,y,frame.getWidth(),frame.getHeight());
                                }
                                graphics.dispose();
                            }
                        }
                    }finally{reader.dispose();}
                }
            }else{
                var first=decode(path);
                if(first==null)return list;
                list.add(new Frame(first,100));
                if(name.endsWith(".000.png")){
                    for(int j=1;j<120&&(j+1L)*first.getWidth()*first.getHeight()<=pixelBudget;j++){
                        var next=decode(path.resolveSibling(name.substring(0,name.length()-7)+String.format(java.util.Locale.ROOT,"%03d.png",j)));
                        if(next==null||next.getWidth()!=first.getWidth()||next.getHeight()!=first.getHeight())break;
                        list.add(new Frame(next,100));
                    }
                }
            }
            return list;
        }catch(Exception invalid){return java.util.List.of();}
    }

    private CompletableFuture<java.util.List<Frame>> pending;

    void bind(SettingsMenu m){
        m.toggle(76,"art.enabled",false,()->enabled,n->enabled=n);
        m.add(2013,"art.target",0,2,0,()->m.artTarget,n->m.artTarget=n);
        m.info(77,()->{
            InventoryArt target=m.targetArt();
            return !target.error.isEmpty()?tr("art.error"):target.file.isEmpty()?tr("art.drop"):"▶ "+target.file;
        });
        m.info(78,()->tr("art.folder"));
        m.info(2010,()->tr("art.edit"));
        m.add(2011,"art.wide",10,300,100,()->wide,n->{wide=n;mode=3;});
        m.add(2012,"art.tall",10,300,100,()->tall,n->{tall=n;mode=3;});
        m.add(79,"art.mode",0,3,0,()->mode,n->mode=n);
        m.add(80,"art.opacity",0,100,45,()->opacity,n->opacity=n);
        m.add(81,"art.zoom",25,300,100,()->zoom,n->zoom=n);
        m.add(82,"art.x",0,100,50,()->x,n->x=n);
        m.add(83,"art.y",0,100,50,()->y,n->y=n);
        m.info(84,()->tr("art.reload"));
    }
    private int number(Properties p,String k,int min,int max,int def){
        try{return Math.clamp(Integer.parseInt(p.getProperty("art."+k)),min,max);}
        catch(NumberFormatException e){return def;}
    }
    void read(Properties p){
        enabled=Boolean.parseBoolean(p.getProperty("art.enabled"));
        file=p.getProperty("art.file","");
        mode=number(p,"mode",0,3,0);
        wide=number(p,"wide",10,300,100);
        tall=number(p,"tall",10,300,100);
        opacity=number(p,"opacity",0,100,45);
        zoom=number(p,"zoom",25,300,100);
        x=number(p,"x",0,100,50);
        y=number(p,"y",0,100,50);
        requested=null;error="";
    }
    void write(Properties p){
        p.setProperty("art.enabled",""+enabled);
        p.setProperty("art.file",file);
        p.setProperty("art.mode",""+mode);
        p.setProperty("art.wide",""+wide);
        p.setProperty("art.tall",""+tall);
        p.setProperty("art.opacity",""+opacity);
        p.setProperty("art.zoom",""+zoom);
        p.setProperty("art.x",""+x);
        p.setProperty("art.y",""+y);
    }
    static boolean valid(String name){
        return !name.contains("\\")&&name.matches("(?i)[^/\\:]+[.](png|jpe?g|gif)");
    }
    static BufferedImage decode(Path path){
        try{
            if(!valid(path.getFileName().toString())||!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)
                    ||Files.size(path)>16777216)return null;
            try(var in=new FileImageInputStream(path.toFile())){
                var readers=ImageIO.getImageReaders(in);
                if(!readers.hasNext())return null;
                var reader=readers.next();
                try{
                    if(!reader.getFormatName().matches("(?i)png|jpeg"))return null;
                    reader.setInput(in);
                    int w=reader.getWidth(0),h=reader.getHeight(0);
                    if(w>8192||h>8192||(long)w*h>16777216)return null;
                    var options=reader.getDefaultReadParam();
                    int step=Math.ceilDiv(Math.max(w,h),2048);
                    options.setSourceSubsampling(step,step,0,0);
                    return reader.read(0,options);
                }finally{reader.dispose();}
            }
        }catch(Exception ex){return null;}
    }
    void choose(int action,Path drop){
        error="";
        try{
            Path sub=DIR.resolve(folder);Files.createDirectories(sub);if(Files.isSymbolicLink(sub))throw new java.io.IOException();
            if(action==78){com.mojang.blaze3d.Blaze3D.openPath(sub);return;}
            if(drop!=null){
                String name=drop.getFileName().toString();
                if(!valid(name)||!Files.isRegularFile(drop,LinkOption.NOFOLLOW_LINKS)||Files.size(drop)>16777216)
                    throw new java.io.IOException();
                Path dest=sub.resolve(name);
                if(!drop.toAbsolutePath().equals(dest)){
                    if(Files.exists(dest))dest=sub.resolve(System.currentTimeMillis()+"-"+name);
                    Files.copy(drop,dest);
                }
                file=folder+"/"+dest.getFileName().toString();
            }else if(action==77||file.isEmpty()){
                try(var root=Files.list(DIR);var part=Files.list(sub);var entries=java.util.stream.Stream.concat(root,part)){
                    var names=entries.filter(a->Files.isRegularFile(a,LinkOption.NOFOLLOW_LINKS))
                        .filter(a->valid(a.getFileName().toString())).map(a->DIR.relativize(a).toString().replace((char)92,(char)47)).sorted().toList();
                    if(names.isEmpty()){error="empty";return;}
                    file=names.get((names.indexOf(file)+1)%names.size());
                }
            }
            enabled=true;
            requested=null;
        }catch(Exception e){error="invalid";}
    }
    boolean ready(){
        if(!valid(file)&&!(file.startsWith(folder+"/")&&!Files.isSymbolicLink(DIR.resolve(folder))&&valid(file.substring(folder.length()+1))))return false;
        if(!file.equals(requested)){
            if(pending!=null&&!pending.isDone())return false;
            requested=file;
            Path path=DIR.resolve(file);
            pending=CompletableFuture.supplyAsync(()->animation(path));
            loaded="";
        }
        if(pending!=null){
            if(!pending.isDone())return false;
            frames=pending.getNow(java.util.List.of());
            pending=null;
            if(frames.isEmpty()){error="invalid";return false;}
            index=0;
        }else if(frames.size()>1&&file.equals(loaded)&&System.nanoTime()>=deadline){
            index=(index+1)%frames.size();
        }else return file.equals(loaded);
        {
            var image=frames.get(index).image();
            deadline=System.nanoTime()+frames.get(index).delay()*1000000L;
            iw=image.getWidth();ih=image.getHeight();
            if(soften&&loaded.isEmpty())tint=dominant(image)&0xffffff;
            light=mix(tint,0xffffff,68);
            dark=mix(tint,0x080c18,81);
            var pixels=texture==null?null:texture.getPixels();
            boolean create=pixels==null||pixels.getWidth()!=iw||pixels.getHeight()!=ih;
            if(create)pixels=new NativeImage(iw,ih,false);
            // Blend letterbox boundaries into the original panel without trimming the image.
            float edge=Math.min(iw,ih)*.05f;
            for(int j=0;j<ih;j++)for(int i=0;i<iw;i++){
                int argb=image.getRGB(i,j);
                float distance=.5f+Math.min(Math.min(i,iw-1-i),Math.min(j,ih-1-j));
                float a=soften?Math.min(1,distance/edge):1;
                pixels.setPixel(i,j,(argb&0xffffff)|(Math.round((argb>>>24)*a*a*(3-2*a))<<24));
            }
            if(create){
                texture=new DynamicTexture(()->"InterfaceFlow artwork",pixels);
                Minecraft.getInstance().getTextureManager().register(ID,texture);
            }else texture.upload();
            loaded=file;
        }
        return file.equals(loaded);
    }
    record Rect(int x,int y,int w,int h){}
    Rect currentBounds(int w,int h){return ready()?bounds(w,h,iw,ih):new Rect(0,0,w,h);}
    Rect bounds(int w,int h,int a,int b){
        if(mode==3){
            int dw=Math.max(1,Math.round(w*wide*zoom/10000f)),dh=Math.max(1,Math.round(h*tall*zoom/10000f));
            return new Rect(Math.round(w*x/100f-dw/2f),Math.round(h*y/100f-dh/2f),dw,dh);
        }
        float k=mode==0?Math.min((float)w/a,(float)h/b):Math.max((float)w/a,(float)h/b);
        int dw=Math.max(1,Math.round((mode==2?w:a*k)*zoom/100f));
        int dh=Math.max(1,Math.round((mode==2?h:b*k)*zoom/100f));
        return new Rect(Math.round((w-dw)*x/100f),Math.round((h-dh)*y/100f),dw,dh);
    }
    boolean sprite(GuiGraphicsExtractor g,int x,int y,int w,int h,int slot){
        return sprite(g,x,y,w,h,slot,null);
    }
    boolean sprite(GuiGraphicsExtractor g,int x,int y,int w,int h,int slot,BarStyle.Style style){
        if(!ready())return false;
        int u=0,sw=iw;
        if(slot>=0&&iw>=ih*4){
            int margin=Math.round(iw/182f);
            u=margin+Math.round((iw-2*margin)*slot/9f);
            sw=Math.max(1,margin+Math.round((iw-2*margin)*(slot+1)/9f)-u);
        }
        int v=0,sh=ih,alpha=255;
        if(style!=null){
            int[] a=style.values;
            int left=sw*a[5]/100,top=ih*a[6]/100;
            u+=left;v+=top;
            sw=Math.max(1,sw-left-sw*a[7]/100);
            sh=Math.max(1,sh-top-ih*a[8]/100);
            alpha=a[4]*255/100;
        }
        if(alpha!=0)g.blit(RenderPipelines.GUI_TEXTURED,ID,x,y,u,v,w,h,sw,sh,iw,ih,InventoryFade.Client.applyHudOpacity((alpha<<24)|0xffffff));
        return true;
    }
    boolean draw(GuiGraphicsExtractor g,int left,int top,int w,int h){
        if(!enabled||opacity==0||!ready())return false;
        Rect r=bounds(w,h,iw,ih);
        g.enableScissor(left,top,left+w,top+h);
        try{
            g.blit(RenderPipelines.GUI_TEXTURED,ID,left+r.x,top+r.y,0,0,r.w,r.h,iw,ih,iw,ih,(opacity*255/100<<24)|0xffffff);
        }finally{g.disableScissor();}
        return true;
    }
    // Half-open rectangles in panel coordinates. Clip the artwork, never the game layer.
    static Rect[] regions(AbstractContainerScreen<?> screen,int w,int h){
        if(screen instanceof InventoryScreen)return new Rect[0]; // painted before the player model
        if(screen instanceof CreativeModeInventoryScreen creative)
            return creative.isInventoryOpen()
                ? new Rect[]{new Rect(5,54,w-10,h-59)}
                : new Rect[]{new Rect(5,17,w-27,h-22)};
        if(screen instanceof AbstractFurnaceScreen)
            return new Rect[]{new Rect(5,18,48,52),new Rect(145,18,w-150,52),
                new Rect(5,70,w-10,h-75)};
        if(screen instanceof ContainerScreen || screen instanceof ShulkerBoxScreen
                || screen instanceof HopperScreen || screen instanceof DispenserScreen)
            return new Rect[]{new Rect(5,17,w-10,h-22)};
        // Unknown workstations can have arbitrary controls above the player's inventory.
        int start=Math.max(17,h-83);
        return new Rect[]{new Rect(5,start,w-10,h-start-5)};
    }

    public boolean craftingTitle(GuiGraphicsExtractor g,InventoryScreen screen){
        if(!enabled||opacity==0||loaded.isEmpty()||!loaded.equals(file))return false;
        var font=Minecraft.getInstance().font;
        var title=screen.getTitle();
        int width=font.width(title);
        float scale=Math.min(.85f,70f/Math.max(1,width));
        g.pose().pushMatrix();
        try{
            g.pose().translate(116f,6f);
            g.pose().scale(scale,scale);
            g.text(font,title,-width/2,0,0xffe2e4e7,true);
        }finally{g.pose().popMatrix();}
        return true;
    }

    public void playerBackground(GuiGraphicsExtractor g,InventoryScreen screen){
        if(!enabled||opacity==0||!ready())return;
        int l=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getLeftPos(),t=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getTopPos(),w=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getImageWidth(),h=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getImageHeight();
        // One texture below the model, equipment placeholders, labels and item stacks.
        g.fill(l,t,l+w,t+h,0xff000000|mix(tint,0x303540,48));
        draw(g,l+2,t+2,w-4,h-4);
        g.fill(l+25,t+7,l+76,t+79,0x66000000|dark);
        g.outline(l+25,t+7,51,72,0xcc000000|light);

        for(var slot:screen.getMenu().slots)
            if(slot.isActive())cell(g,l+slot.x,t+slot.y);
        // Contrasting crafting arrow between the grid and the result.
        for(int pass=0;pass<2;pass++){
            int x=l+134,y=t+34+pass,color=0xff000000|(pass==0?light:dark);
            g.fill(x,y-1,x+9,y+2,color);
            for(int i=0;i<5;i++)g.fill(x+7+i,y-4+i,x+8+i,y+5-i,color);
        }
        frame(g,l,t,w,h);
    }

    public void render(GuiGraphicsExtractor g,AbstractContainerScreen<?> screen){
        if(screen instanceof InventoryScreen)return;
        if(InventoryTools.custom()&&(screen instanceof ContainerScreen||screen instanceof ShulkerBoxScreen)){InventoryTools.background(g,screen);return;}
        if(!enabled||opacity==0||!ready())return;
        int l=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getLeftPos(),t=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getTopPos();
        int w=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getImageWidth(),h=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getImageHeight();
        if(w<=10||h<=10)return;
        for(Rect r:regions(screen,w,h)){
            if(r.w<=0||r.h<=0)continue;
            g.enableScissor(l+r.x,t+r.y,l+r.x+r.w,t+r.y+r.h);
            try{draw(g,l+5,t+5,w-10,h-10);}
            finally{g.disableScissor();}
        }
        for(var slot:screen.getMenu().slots)if(slot.isActive()&&slot.x>=0&&slot.y>=0
                &&slot.x+16<=w&&slot.y+16<=h){

            cell(g,l+slot.x,t+slot.y);
        }
        frame(g,l+1,t+1,w-2,h-2);
    }
}

















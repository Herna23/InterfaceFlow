package ru.codex.inventoryfade;

import java.nio.file.*;
import static ru.codex.inventoryfade.SideInventory.Option.*;
import java.util.Properties;
import net.minecraft.client.input.MouseButtonEvent;
import com.mojang.blaze3d.platform.InputConstants;
import static ru.codex.inventoryfade.InventoryFade.Client.*;

final class PreferenceCheck {
    static void run(String phase) throws Exception {
        Path path=Path.of("config","inventoryfade-client.properties");
        if("write".equals(phase)){
            switchProfile(0);
            mode=0; Themes.preset=1;
            Designer.cards.clear();dock.enabled=false; dock.zoom=120; timing.remove=0; timing.rate=200; side.set(COLUMNS,5);nx=29;ny=125;gridEnabled=true;lockedParts.clear();saveConfig();
            switchProfile(1);
            Designer.cards.clear();Designer.cards.add(new Designer.Card());dock.enabled=true; dock.zoom=165; dock.radius=3; dock.gap=4; dock.duration=240; dock.lift=5; timing.remove=375; timing.rate=100; timing.curve=0; timing.enabled=true; timing.close=180; side.set(COLUMNS,8);
            side.set(LINE,0xa5b6c7);
            side.set(POSITION,1);
            var box=side.layout(640,360,27);
            if(!side.begin(640,360,box.x()+4,box.y()+4))throw new AssertionError("drag start");
            side.move(640,360,4,4);
            side.end();
            nx=75;ny=93;gridEnabled=false;lockedParts.add(Part.HOTBAR);
            Themes.preset=3;
            var gear=new Properties();
            gear.setProperty("gear.format","2");
            ArmorHud.INSTANCE.read(gear);
            mode=2;order=5;reverse=true;slotMillis=350;dragMillis=65;
            var editor=new HudEditorScreen();
            editor.init(640,360);
            var selected=HudEditorScreen.class.getDeclaredField("selectedPart");
            selected.setAccessible(true);
            selected.set(editor,Part.CHAT);
            var action=HudEditorScreen.class.getDeclaredMethod("action",int.class);
            action.setAccessible(true);
            action.invoke(editor,7);
            if(layers.getLast()!=Part.CHAT)throw new AssertionError("order action");
            hideOwnArmor=true;
            editor.page=11;
            var pathImage=Path.of("test-art.png");
            javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(32,16,2),"png",pathImage.toFile());
            editor.onFilesDrop(java.util.List.of(pathImage));
            InventoryArt.INSTANCE.zoom=130;
            Properties inspect=new Properties();
            inspect.setProperty("inspect.border","123456");
            InspectHud.INSTANCE.read(inspect);
            favorites.add(2);inkRgb=0x123456;pins.add("p8");tint=3;ink=2;restock=false;groupStacks=false;
            saveConfig();
            if(activeSaveState==1)System.out.println("IFLOW CONFIG WRITTEN");
        }else{
            if(layers.getLast()!=Part.CHAT||!hideOwnArmor)throw new AssertionError("order persistence");
            System.out.println("IFLOW LAYER AND ARMOR CONFIG PASS");
            if(Themes.preset!=3||!ArmorHud.INSTANCE.format(1,363).equals("1%  1/363"))
                throw new AssertionError("gear/theme persistence");
            if(InspectHud.INSTANCE.get(InspectHud.Field.BORDER)!=123456)throw new AssertionError("inspect restore");
            var art=InventoryArt.INSTANCE;
            if(!art.enabled||art.zoom!=130||!art.file.endsWith("test-art.png")||
                InventoryArt.decode(InventoryArt.DIR.resolve(art.file))==null)throw new AssertionError("art restore");
            System.out.println("IFLOW ART CONFIG PASS");
            Properties before=read(path);
            if(!dock.enabled||dock.zoom!=165||dock.radius!=3||dock.gap!=4||dock.duration!=240||dock.lift!=5||timing.remove!=375||timing.rate!=100||side.get(COLUMNS)!=8||side.get(LINE)!=0xa5b6c7||side.get(POSITION)!=4||side.layout(320,180,27).x()!=0||activeProfile!=2||nx!=75||ny!=93||gridEnabled||!lockedParts.contains(Part.HOTBAR)||
                mode!=2||order!=5||!reverse||slotMillis!=350||dragMillis!=65||!pins.contains("p8")||
                !favorites.contains(2)||inkRgb!=0x123456||tint!=3||ink!=2||restock||groupStacks)throw new IllegalStateException("Preferences were lost");
            saveConfig();
            Properties after=read(path);
            if(!after.equals(before))throw new IllegalStateException("Round trip mismatch");
            switchProfile(0);
            if(mode!=0||Themes.preset!=1||dock.enabled||dock.zoom!=120||timing.remove!=0||timing.rate!=200||side.get(COLUMNS)!=5||nx!=29||ny!=125||!gridEnabled||!lockedParts.isEmpty())throw new IllegalStateException("Profile 1 mismatch");
            switchProfile(1);
            if(nx!=75||ny!=93||gridEnabled||!lockedParts.contains(Part.HOTBAR))throw new IllegalStateException("Profile 2 mismatch");
            if(side.get(COLUMNS)!=8)throw new AssertionError("P2 HUD");
            switchProfile(2);
            side.set(COLUMNS,11);
            switchProfile(1);
            if(side.get(COLUMNS)!=8)throw new AssertionError("P3 isolation");
            var sample=new java.awt.image.BufferedImage(30,30,2);
            for(int i=0;i<30;i++)for(int j=0;j<30;j++)sample.setRGB(i,j,i<25?0xff22cc44:0xff992222);
            int tint=InventoryArt.dominant(sample);
            if((tint>>8&255)<=(tint>>16&255))throw new AssertionError("dominant green");
            System.out.println("IFLOW COLOR PASS");
            var gearHUD=ArmorHud.INSTANCE;
            var originalGear=new Properties();
            gearHUD.write(originalGear);
            var splitGear=new Properties();
            splitGear.putAll(originalGear);
            splitGear.setProperty("gear.split","true");
            for(int i=0;i<4;i++){
                splitGear.setProperty("gear."+i+".x",""+(i*20));
                splitGear.setProperty("gear."+i+".scale",""+(75+i*15));
                splitGear.setProperty("gear."+i+".format",""+(i%3));
            }
            gearHUD.read(splitGear);
            var check=new Properties();
            gearHUD.write(check);
            if(!gearHUD.split||!check.equals(splitGear))throw new AssertionError("split armor settings");
            gearHUD.read(originalGear);
            System.out.println("IFLOW SPLIT PASS");
            testDock();
            testMotion();
            testSide();
            testEditor();
            System.out.println("IFLOW CONFIG PASS "+before.size());
        }
    }
    static void testDock(){
        HotbarDock d=new HotbarDock();
        if(d.enabled||!dock.enabled||dock.zoom!=165)throw new AssertionError("dock profile");
        d.zoom=200;d.gap=5;
        for(int n=1;n<=9;n++)for(int r=0;r<=4;r++)for(int focus=-1;focus<n;focus++){
            d.radius=r;
            d.reset();
            d.layout(n,focus,1);
            for(int i=0;i<n;i++){
                if(i==focus && d.scale(i)!=2)throw new AssertionError("magnification");
                if(Math.abs(i-focus)>r && d.scale(i)!=1)throw new AssertionError("radius");
                if(i>0 && d.center(i)-d.center(i-1)+.001f<10*(d.scale(i)+d.scale(i-1)))
                    throw new AssertionError("overlap");
            }
            if(Math.abs(d.center(0)-10*d.scale(0)+d.extent())>.001f)throw new AssertionError("bounds");
        }
        d.reset();
        d.layout(9,0,1);
        d.layout(9,8,10);
        d.layout(9,8,80000010);
        float mid=d.scale(0);
        d.layout(9,3,80000010);
        if(mid!=1.5f||mid!=d.scale(0))throw new AssertionError("interrupted transition");
        d.duration=0;
        d.layout(9,4,80000011);
        if(d.scale(4)!=2)throw new AssertionError("instant");
        System.out.println("IFLOW DOCK PASS");
    }
    static void testMotion(){
        MotionTiming test=new MotionTiming();
        for(int curve=0;curve<4;curve++){
            test.curve=curve;
            if(test.ease(0)!=0||test.ease(1)!=1)throw new AssertionError("endpoints");
            for(int i=1;i<=100;i++)if(test.ease(i/100f)<test.ease((i-1)/100f))throw new AssertionError("monotonicity");
        }
        test.rate=200;
        if(test.ms(200)!=100||test.elapsed(0,0)!=1)throw new AssertionError("rate");
        test.enabled=false;
        if(test.ms(300)!=0||test.notice(0,0,1000)!=1)throw new AssertionError("instant");
        Properties corrupt=new Properties();
        corrupt.setProperty("anim.rate","-100");
        corrupt.setProperty("anim.curve","invalid");
        test.read(corrupt);
        if(test.rate!=25||test.curve!=0)throw new AssertionError("invalid values");
        if(timing.remove!=375||slotMillis!=350||dragMillis!=65)throw new AssertionError("per-profile timing");
        System.out.println("IFLOW TIMING PASS");
    }
    static void testSide(){
        SideInventory hud=new SideInventory();
        hud.update(true,0);
        hud.animate(1);
        if(hud.animate(90000001)!=.5f)throw new AssertionError("opening");
        hud.update(false,0);
        if(hud.animate(180000001)!=0)throw new AssertionError("reverse");
        hud.set(ACTIVATION,1);
        hud.set(EFFECT,2);
        hud.update(false,1);
        hud.update(false,0);
        if(hud.animate(1)!=1)throw new AssertionError("toggle on");
        hud.update(false,1);
        if(hud.animate(2)!=0)throw new AssertionError("toggle off");
        hud.set(SCALE,200);
        for(int cols=1;cols<=12;cols++)for(int pos=0;pos<=4;pos++)for(int n=1;n<=41;n++){
            hud.set(COLUMNS,cols);
            hud.set(POSITION,pos);
            var b=hud.layout(320,180,n);
            if(b.x()<0||b.y()<0||b.x()+b.w()>320||b.y()+b.h()>180)throw new AssertionError("bounds");
        }
        System.out.println("IFLOW SIDE PASS");
    }
    static void testEditor() throws Exception {
            var left=new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0);
            var right=new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT,0);
            for(int w:new int[]{320,640,960}){
                int h=w*9/16, x=w/2-154, y=Math.max(2,h/2-80);
                HudEditorScreen editor=new HudEditorScreen();
                editor.init(w,h);
                int stride=editor.colorStride();
                if(w/2-2*stride<0||w/2+2*stride>w)throw new AssertionError("toolbar width");
                editor.mouseClicked(new MouseButtonEvent(20,10,left),false);
                if(editor.page!=0)throw new AssertionError("open");
                int panel=Math.min(w-8,510), height=Math.min(h-8,302);
                int l=(w-panel)/2,t=(h-height)/2, step=Math.min(17,(height-2)/17);
                int body=l+Math.min(134,panel/3)+4;
                java.util.function.BiConsumer<Integer,Integer> click=(cx,cy)->
                        editor.mouseClicked(new MouseButtonEvent(cx,cy,left),false);
                click.accept(body+15,t+(height>=245?135:94));
                if(editor.page!=1)throw new AssertionError("quick access");
                for(int i=0;i<9;i++){
                    click.accept(l+40,t+(height-step*17)/2+step/2+step*i);
                    if(editor.page!=i)throw new AssertionError("tab "+i);
                }
                if(!editor.visible().contains(2))throw new AssertionError("favorite");
                click.accept(l+40,t+(height-step*17)/2+step/2+step);
                int old=mode;
                for(int k=0;k<editor.visible().indexOf(70);k++)editor.mouseScrolled(0,0,0,-1);
                int row=editor.visible().indexOf(70)-editor.offset;
                if(row<0)throw new AssertionError("dock row");
                boolean wasEnabled=dock.enabled;
                click.accept(body+30,t+32+24*row);
                if(dock.enabled==wasEnabled)throw new AssertionError("dock toggle");
                click.accept(body+30,t+32+24*row);
                click.accept(l+40,t+(height-step*17)/2+step/2+step);
                click.accept(body+30,t+32);
                click.accept(w/2,h/2-41+29+18*((old+1)%3));
                if(mode==old)throw new AssertionError("choice");
                click.accept(body+30,t+height-14);
                if(mode!=old)throw new AssertionError("undo");
                click.accept(body+30,t+56);
                for(char c:"321".toCharArray()) editor.charTyped(new net.minecraft.client.input.CharacterEvent(c));
                click.accept(w/2+40,h/2+30);
                if(speed!=321)throw new AssertionError("number");
                click.accept(l+panel-12,t+56);
                if(speed!=321)throw new AssertionError("premature reset");
                click.accept(w/2+40,h/2+30);
                if(speed!=220)throw new AssertionError("reset");
                click.accept(body+19,t+40+24);
                editor.mouseDragged(new MouseButtonEvent(l+panel-67,t+64,left),100,0);
                editor.mouseReleased(new MouseButtonEvent(l+panel-67,t+64,left));
                if(speed!=500)throw new AssertionError("slider");
                click.accept(l+panel-40,t+height-14);
                click.accept(w/2+40,h/2+30);
                if(speed!=220||mode!=1)throw new AssertionError("section");
                click.accept(body+30,t+height-14);
                if(speed!=500||mode!=old)throw new AssertionError("section undo");
                click.accept(body+30,t+height-14);
                if(speed!=220)throw new AssertionError("slider undo");
                var beforeSearch=editor.visible();
                click.accept(body+25,t+10);
                for(int c:tr("speed").codePoints().toArray())editor.charTyped(new net.minecraft.client.input.CharacterEvent(c));
                if(!editor.visible().contains(2)||editor.visible().size()>5)throw new AssertionError("search");
                if(editor.visible().getFirst()!=2||editor.visible()!=editor.visible())throw new AssertionError("search rank/cache");
                if(!editor.isInputCaptured())throw new AssertionError("search focus");
                int clearX=l+panel-14;
                click.accept(clearX,t+10);
                if(!editor.visible().equals(beforeSearch)||editor.isInputCaptured())throw new AssertionError("clear filter");
                editor.keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_F,0,InputConstants.MOD_CONTROL));
                for(int c:"скорость".codePoints().toArray())editor.charTyped(new net.minecraft.client.input.CharacterEvent(c));
                if(!(editor.getFocused() instanceof net.minecraft.client.gui.components.EditBox box)||!box.getValue().equals("скорость"))throw new AssertionError("Cyrillic");
                click.accept(clearX,t+10);
                click.accept(clearX,t+10);
                if(editor.page!=-1)throw new AssertionError("exit search");
                editor.openSettings();
                if(!SettingsMenu.hint("Test","Test").isEmpty()||!SettingsMenu.hint("Test","flow.help404").isEmpty())throw new AssertionError("duplicate tooltip");
                if(SettingsMenu.hint(tr("extra14"),tr("help174")).isBlank())throw new AssertionError("missing food help");
                for(int top:new int[]{5,h/2,h-27})for(int mouse:new int[]{0,w/2,w}){
                    var pos=SettingsMenu.hintPosition(w,h,mouse,top,22,215,32);
                    if(pos.x<6||pos.x+215>w-6||pos.y<6||pos.y+32>h-6||
                            pos.y+32>top-6&&pos.y<top+28)throw new AssertionError("tooltip overlap");
                }
                System.out.println("IFLOW TOOLTIP PASS "+w);
                int originalCards=Designer.cards.size();editor.page=-1;
                click.accept(65,27);
                if(!Designer.open)throw new AssertionError("designer button");
                int dw=Math.min(w-8,420),dx=(w-dw)/2;
                click.accept(dx+35,10);
                if(Designer.selected==null)throw new AssertionError("new card");
                click.accept(dx+dw/2,28);
                if(!Designer.typing)throw new AssertionError("text button");
                click.accept(dx+dw-15,65);
                if(!editor.isInputCaptured())throw new AssertionError("panel input focus");
                click.accept(dx+15,12);
                for(int c:"Дом 12".codePoints().toArray())editor.charTyped(new net.minecraft.client.input.CharacterEvent(c));
                editor.keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_BACKSPACE,8,0));
                editor.keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_LEFT,1073741904,0));
                click.accept(dx+12,30);
                click.accept(dx+dw-30,109);
                if(!Designer.selected.text.equals("Дом {xyz}1"))throw new AssertionError("insert token "+Designer.selected.text);
                click.accept(dx+dw-12,28);
                if(Designer.selected.scale!=105)throw new AssertionError("size");
                click.accept(dx+dw-25,48);
                click.accept(dx+dw-25,34);
                if(Designer.cards.size()!=originalCards)throw new AssertionError("delete");
                var savedLayout=currentLayout();
                var movable=new Designer.Card();
                Designer.cards.add(movable);
                movable.left=w/2;movable.top=h/2;movable.w=62;movable.h=20;
                click.accept(w/2+3,h/2+4);
                if(Designer.drag!=movable||Designer.typing)throw new AssertionError("left drag");
                editor.mouseDragged(new MouseButtonEvent(14,h-26,left),0,0);
                editor.mouseReleased(new MouseButtonEvent(14,h-26,left));
                if(movable.x>=1000||movable.y<=6000)throw new AssertionError("card move");
                int oldCardX=movable.x,oldCardY=movable.y;
                movable.left=11;movable.top=h-30;
                click.accept(14,h-26);
                editor.mouseDragged(new MouseButtonEvent(w-25,85,left),0,0);
                editor.keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE,27,0));
                if(Designer.drag!=null||!Designer.open||movable.x!=oldCardX||movable.y!=oldCardY)throw new AssertionError("cancel drag");
                Extras.history=true;Extras.query="stone";Extras.typing=true;Extras.resetSearch();
                if(Extras.history||Extras.typing||!Extras.query.isEmpty())throw new AssertionError("history reset");
                var legacy=Designer.builtIns[0];
                Extras.v[14]=1;legacy.left=12;legacy.top=h/2;legacy.w=62;legacy.h=20;
                click.accept(15,h/2+4);
                editor.mouseDragged(new MouseButtonEvent(w-73,h-24,left),0,0);
                editor.mouseReleased(new MouseButtonEvent(w-73,h-24,left));
                if(Designer.selected!=legacy||Extras.v[18]<70||Extras.v[19]<70)throw new AssertionError("legacy move");
                click.accept(dx+dw-25,28);
                var rightClick=new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT,0);
                editor.mouseClicked(new MouseButtonEvent(dx+dw-25,34,rightClick),false);
                if(!Designer.deleting||Extras.v[14]==0)throw new AssertionError("right click removed panel");
                click.accept(dx+dw-25,34);
                if(Extras.v[14]!=0||!Designer.cards.contains(movable))throw new AssertionError("legacy remove");
                restoreProfile(savedLayout);Designer.start();
                System.out.println("IFLOW PANEL MOVE PASS "+w);
                click.accept(dx+dw-25,10);
                if(Designer.open)throw new AssertionError("back HUD");
                editor.openSettings();
                System.out.println("IFLOW DESIGN BUTTONS PASS "+w);
                System.out.println("IFLOW SEARCH PASS "+w);

                click.accept(l+40,t+(height-step*17)/2+step/2+step*6);
                editor.mouseScrolled(0,0,0,-1);
                if(w==320 && editor.offset!=1)throw new AssertionError("scroll");
                click.accept(l+40,t+(height-step*17)/2+step/2+step*5);
                click.accept(body+30,t+32+72);
                for(char c:"12aBef".toCharArray())editor.charTyped(new net.minecraft.client.input.CharacterEvent(c));
                click.accept(w/2+40,h/2+30);
                if(tintRgb!=0x12abef)throw new AssertionError("color");
                click.accept(l+40,t+(height-step*17)/2+step/2);
                click.accept(body+30,t+56);
                click.accept(w/2+40,h/2+30);
                if(!pins.isEmpty()||mode!=1)throw new AssertionError("all");
                click.accept(body+30,t+height-14);
                if(!pins.contains("p8")||mode!=old)throw new AssertionError("undo all");
                click.accept(l+40,t+(height-step*17)/2+step/2+step*9);
                if(editor.page!=9||editor.visible().size()!=30||!editor.visible().containsAll(java.util.List.of(174,175,176,177,178,179,192,193,194)))throw new AssertionError("side settings");
                click.accept(body+30,t+32);
                if(side.get(ENABLED)!=0)throw new AssertionError("disable");
                click.accept(body+30,t+32);
                click.accept(l+40,t+(height-step*17)/2+step/2+step*10);
                if(editor.page!=10||editor.visible().size()!=18||!editor.visible().containsAll(java.util.List.of(189,190,191)))throw new AssertionError("animation tab");
                click.accept(body+30,t+32);
                if(motionMillis()!=0||dragSmoothing()!=0||timing.enabled)throw new AssertionError("animation off");
                click.accept(body+30,t+32);
                click.accept(body+30,t+32+72);
                editor.charTyped(new net.minecraft.client.input.CharacterEvent('0'));
                click.accept(w/2+40,h/2+30);
                if(timing.remove!=0)throw new AssertionError("instant removal");
                click.accept(l+40,t+(height-step*17)/2+step/2+step*12);
                if(editor.page!=12||editor.visible().size()!=19)throw new AssertionError("inspect page");
                click.accept(body+30,t+32);
                if(InspectHud.INSTANCE.on(InspectHud.Field.ENABLED))throw new AssertionError("inspect toggle");
                click.accept(body+30,t+32);
                click.accept(l+40,t+(height-step*17)/2+step/2+step*13);
                if(editor.page!=13)throw new AssertionError("gear tab");
                click.accept(l+40,t+(height-step*17)/2+step/2+step*14);
                if(editor.page!=14)throw new AssertionError("themes tab");
                click.accept(l+40,t+(height-step*17)/2+step/2+step*15);
                if(editor.page!=15)throw new AssertionError("profiles tab");
                int id=activeProfile;
                click.accept(l+panel-30,t+45);
                editor.charTyped(new net.minecraft.client.input.CharacterEvent('Q'));
                click.accept(l+panel-30,t+75);
                if(activeProfile<4||!"Q".equals(profileNames[activeProfile-1]))throw new AssertionError("copy");
                click.accept(l+panel-30,t+68);
                click.accept(l+panel-30,t+75);
                if(activeProfile!=1)throw new AssertionError("delete");
                if(w==640){
                    click.accept(body+30,t+45);
                    editor.charTyped(new net.minecraft.client.input.CharacterEvent('N'));
                    click.accept(l+panel-30,t+75);
                    if(activeProfile<4||Themes.preset!=0)throw new AssertionError("create");
                    click.accept(body+30,t+68);
                    editor.charTyped(new net.minecraft.client.input.CharacterEvent('X'));
                    click.accept(l+panel-30,t+75);
                    if(!"NX".equals(profileNames[activeProfile-1]))throw new AssertionError("rename");
                    Themes.preset=4;
                    click.accept(body+30,t+92);
                    Path exported;
                    try(var stream=Files.list(Path.of("config","interfaceflow","profiles"))){
                        exported=stream.filter(f->f.toString().endsWith(".properties")).max(Path::compareTo).orElseThrow();
                    }
                    click.accept(l+panel-30,t+68);
                    click.accept(l+panel-30,t+75);
                    editor.onFilesDrop(java.util.List.of(exported));
                    if(activeProfile<4||Themes.preset!=4||!"NX".equals(profileNames[activeProfile-1]))
                        throw new AssertionError("import");
                    click.accept(l+panel-30,t+68);
                    click.accept(l+panel-30,t+75);
                    System.out.println("IFLOW PROFILE PASS");
                }
                switchProfile(id-1);
                click.accept(l+40,t+(height-step*17)/2+step/2+step*16);
                if(editor.page!=-1)throw new AssertionError("back");
                var tab=new net.minecraft.client.input.KeyEvent(InputConstants.KEY_TAB,0,0);
                editor.keyPressed(tab);
                if(!editor.folded)throw new AssertionError("fold");
                var savedMeters=currentLayout();
                gridEnabled=true;
                for(var meter:java.util.List.of(Part.FOOD,Part.ARMOR,Part.HEALTH)){
                    lockedParts.remove(meter);
                    var meterBox=editor.bounds(meter);
                    for(int leftHeight:new int[]{39,49,59,69}){
                        for(int rightHeight:new int[]{39,49}){
                            int baseline=meterBaseline(meter,h,leftHeight,rightHeight);
                            int vanilla=h-(meter==Part.FOOD?rightHeight:leftHeight);
                            float rendered=meterBox.y+(vanilla-baseline)*meterBox.scaleY;
                            if(rendered!=meterBox.y)throw new AssertionError("meter baseline "+meter);
                        }
                    }

                    int ax=meterBox.x+meterBox.width-3,ay=meterBox.y+meterBox.height-3;
                    click.accept(ax,ay);
                    editor.mouseReleased(new MouseButtonEvent(ax,ay,left));
                    var still=editor.bounds(meter);
                    if(still.x!=meterBox.x||still.y!=meterBox.y)throw new AssertionError("click moves "+meter);
                    click.accept(ax,ay);
                    var dest=new MouseButtonEvent(ax+9,ay-21,left);
                    editor.mouseDragged(dest,1,1);
                    editor.keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE,27,0));
                    if(editor.bounds(meter).x!=meterBox.x||editor.bounds(meter).y!=meterBox.y)throw new AssertionError("cancel meter");
                    click.accept(ax,ay);
                    editor.mouseDragged(dest,1,1);
                    editor.mouseReleased(dest);
                    var moved=editor.bounds(meter);
                    if(Math.abs(moved.x-meterBox.x-9)>1||Math.abs(moved.y-meterBox.y+21)>1||moved.width!=meterBox.width||moved.height!=meterBox.height)
                        throw new AssertionError("meter "+meter+" "+w+" "+(moved.x-meterBox.x)+" "+(moved.y-meterBox.y));
                    restoreProfile(savedMeters);
                }
                System.out.println("IFLOW METERS PASS "+w);
                click.accept(w-12,w>=408?9:27);
                if(editor.folded)throw new AssertionError("expand");
                var overlay=currentLayout();
                overlay.setProperty("armorY","10");
                overlay.setProperty("healthY","0");
                restoreProfile(overlay);
                lockedParts.remove(Part.ARMOR);lockedParts.add(Part.HEALTH);
                var fixed=editor.bounds(Part.HEALTH);
                var initialArmor=editor.bounds(Part.ARMOR);
                if(!HudEditorScreen.overlaps(initialArmor.x,initialArmor.y,initialArmor.width,initialArmor.height,fixed))throw new AssertionError("fixture overlap");
                click.accept(220,26);
                var separated=editor.bounds(Part.ARMOR);
                if(HudEditorScreen.overlaps(separated.x,separated.y,separated.width,separated.height,fixed)||editor.bounds(Part.HEALTH).y!=fixed.y)throw new AssertionError("auto arrange");
                editor.keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_Z,0,InputConstants.MOD_CONTROL));
                if(editor.bounds(Part.ARMOR).y!=initialArmor.y)throw new AssertionError("undo arrangement");
                restoreProfile(savedMeters);saveConfig();
                System.out.println("IFLOW ARRANGE PASS "+w);
                System.out.println("IFLOW MENU PASS "+w+"x"+h);
            }
    }
    static Properties read(Path path)throws Exception{
        Properties p=new Properties();
        try(var r=Files.newBufferedReader(path)){p.load(r);}
        return p;
    }
}


package ru.codex.inventoryfade;

import java.nio.file.Files;
import static ru.codex.inventoryfade.SideInventory.Option.*;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;






public final class Playtest {
    private static final boolean smoke=Boolean.getBoolean("interfaceflow.smoke");
    private static final String world=(smoke||Boolean.getBoolean("interfaceflow.cape")||Boolean.getBoolean("interfaceflow.grid")||Boolean.getBoolean("interfaceflow.slots")||Boolean.getBoolean("interfaceflow.art")||Boolean.getBoolean("interfaceflow.meters")||Boolean.getBoolean("interfaceflow.render")||Boolean.getBoolean("interfaceflow.buttons"))?"Smoke-"+System.currentTimeMillis():"InterfaceFlow-Lab";
    private static boolean started,issued;
    private static int elapsed;
    private static java.util.Properties beforeDesigner;
    private static boolean dockCheck, previousVertical, previousDock;
    private static double startX,startZ;
    private static boolean wasDown;
    private static final class Kits extends net.minecraft.client.gui.screens.Screen {
        private static final String[] ids={"hotbar","storage","transfer","sort","refill","pickup"};
        private static final String[] names={"Хотбар • 536 / 1 / 15","Контейнеры и печи","Перенос • 14 стаков","Сортировка","Автопополнение","Подбор • 32 блока"};
        Kits(){super(Component.literal("InterfaceFlow • F7"));}
        @Override protected void init(){
            for(int i=0;i<ids.length;i++){
                String command="function iflow:"+ids[i];
                addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal(names[i]), b->{
                    var mc=Minecraft.getInstance();
                    mc.gui.setScreen(null);
                    if(mc.player!=null&&mc.getSingleplayerServer()!=null&&world.equals(mc.getSingleplayerServer().getWorldData().getLevelName()))
                        mc.player.connection.sendCommand(command);
                }).bounds(width/2-100,height/2-66+22*i,200,20).build());
            }
        }
    }

    public static void tick(){
        Minecraft mc=Minecraft.getInstance();
        if(!mc.isGameLoadFinished())return;
        String prefs=System.getProperty("interfaceflow.preferences");
        if(prefs!=null){
            if(!started){
                started=true;
                try{PreferenceCheck.run(prefs);}catch(Exception ex){ex.printStackTrace();}
                mc.stop();
            }
            return;
        }
        if(!started&&Boolean.getBoolean("interfaceflow.cape")&&CapeAudit.title(mc))return;
        if(!started && mc.level==null && mc.gui.screen()!=null){
            started=true;
            var flows=mc.createWorldOpenFlows();
            if(Files.isRegularFile(Path.of("saves",world,"level.dat"))){
                flows.openWorld(world,()->mc.gui.setScreen(new TitleScreen()));
            }else{
                var settings=new LevelSettings(world,GameType.SURVIVAL,
                    new LevelSettings.DifficultySettings(Difficulty.PEACEFUL,false,false),true,WorldDataConfiguration.DEFAULT);
                flows.createFreshLevel(world,settings,new WorldOptions(113L,false,false),
                    WorldPresets::createTestWorldDimensions,mc.gui.screen());
            }
            return;
        }
        if(!started||mc.player==null||mc.getSingleplayerServer()==null||
            !world.equals(mc.getSingleplayerServer().getWorldData().getLevelName()))return;
        if(!smoke){
            boolean down=com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_F7);
            if(down&&!wasDown&&mc.gui.screen()==null)mc.gui.setScreen(new Kits());
            wasDown=down;
        }
        elapsed++; if(Boolean.getBoolean("interfaceflow.cape")){try{CapeAudit.tick(mc,elapsed);}catch(Exception ex){throw new AssertionError(ex);}return;}
        if(Boolean.getBoolean("interfaceflow.studio")){try{StudioAudit.tick(mc,elapsed);}catch(Exception ex){throw new AssertionError(ex);}return;} if(Boolean.getBoolean("interfaceflow.outline")){try{OutlineAudit.tick(mc,elapsed);}catch(Exception ex){throw new AssertionError(ex);}return;}
        if(Boolean.getBoolean("interfaceflow.grid")){try{GridAudit.tick(mc,elapsed);}catch(Exception ex){throw new AssertionError(ex);}return;}
        if(Boolean.getBoolean("interfaceflow.slots")){try{SlotAudit.tick(mc,elapsed);}catch(Exception ex){throw new AssertionError(ex);}return;}
        if(Boolean.getBoolean("interfaceflow.art")){try{ArtAudit.tick(mc,elapsed);}catch(Exception ex){throw new AssertionError(ex);}return;}
        if(Boolean.getBoolean("interfaceflow.meters")){MeterAudit.tick(mc,elapsed);return;}
        if(Boolean.getBoolean("interfaceflow.buttons")){ButtonAudit.tick(mc,elapsed);return;}
        if(Boolean.getBoolean("interfaceflow.render")){RenderAudit.tick(mc,elapsed);return;}
        if(smoke&&elapsed==25)net.minecraft.client.KeyMapping.click(InventoryFade.Client.toggleEditor.getDefaultKey());
        if(smoke&&elapsed==30&&mc.gui.screen()!=null){
            var editor=mc.gui.screen();
            var left=new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0);
            var inspectHud=InspectHud.INSTANCE;
            var original=new java.util.Properties();
            inspectHud.write(original);
            int x0=inspectHud.get(InspectHud.Field.X);
            int y0=inspectHud.get(InspectHud.Field.Y);
            boolean moved=false;
            for(int yy=0;yy<editor.height&&!moved;yy++){
                for(int xx=0;xx<editor.width;xx++){
                    if(!inspectHud.begin(xx,yy))continue;
                    inspectHud.drag(35,25);
                    inspectHud.end();
                    moved=inspectHud.get(InspectHud.Field.X)!=x0&&inspectHud.get(InspectHud.Field.Y)!=y0;
                    break;
                }
            }
            inspectHud.read(original);
            if(moved)System.out.println("IFLOW INSPECT DRAG PASS");
            int seen=0;
            for(int i=0;i<3;i++){
                editor.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(110,10,left),false);
                seen|=1<<InventoryFade.Client.mode;
            }
            if(seen==7){
                for(int n=0;n<3&&InventoryFade.Client.mode!=2;n++)editor.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(110,10,left),false);
                System.out.println("IFLOW MODE PASS");
            }
            int panel=Math.min(editor.width-8,510), height=Math.min(editor.height-8,302);
            int leftX=(editor.width-panel)/2,top=(editor.height-height)/2;
            int body=leftX+Math.min(134,panel/3)+4;
            java.util.function.BiConsumer<Integer,Integer> click=(cx,cy)->
                    editor.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(cx,cy,left),false);
            click.accept(20,10);
            click.accept(leftX+20,top+(height-17*Math.min(17,(height-2)/17))/2+2*Math.min(17,(height-2)/17)+5);
            int slot=InventoryFade.Client.motionMillis(),cursor=InventoryFade.Client.dragSmoothing();
            click.accept(body+30,top+56);
            for(char c:(slot==350?"250":"350").toCharArray())
                editor.charTyped(new net.minecraft.client.input.CharacterEvent(c));
            click.accept(editor.width/2+40,editor.height/2+30);
            boolean separate=InventoryFade.Client.motionMillis()!=slot&&InventoryFade.Client.dragSmoothing()==cursor;
            int after=InventoryFade.Client.motionMillis();
            click.accept(body+30,top+80);
            for(char c:(cursor==50?"35":"50").toCharArray())
                editor.charTyped(new net.minecraft.client.input.CharacterEvent(c));
            click.accept(editor.width/2+40,editor.height/2+30);
            int drag=InventoryFade.Client.dragSmoothing();
            editor.onClose();
            try(var reader=Files.newBufferedReader(Path.of("config","inventoryfade-client.properties"))){
                var props=new java.util.Properties();props.load(reader);
                if(separate&&drag!=cursor&&after==InventoryFade.Client.motionMillis()
                        &&Integer.toString(after).equals(props.getProperty("flow.slotMillis"))
                        &&Integer.toString(drag).equals(props.getProperty("flow.dragMillis")))
                    System.out.println("IFLOW SMOOTH PASS");
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
        }
        if(!issued&&elapsed>=40){
            issued=true;
            if(!smoke)mc.player.connection.sendCommand("function iflow:help");
            if(smoke){

                var kits=new Kits();
                mc.gui.setScreen(kits);
                kits.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(kits.width/2,kits.height/2-56,
                    new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0)),false);
            }
        }
        if(smoke&&elapsed==48){
            var helmet=new net.minecraft.world.item.ItemStack(Items.DIAMOND_HELMET);
            helmet.setDamageValue(helmet.getMaxDamage()-1);
            if(ArmorHud.INSTANCE.value(helmet).equals("1%"))System.out.println("IFLOW ARMOR PASS");
            var inspect=InspectHud.INSTANCE;
            var pos=mc.player.blockPosition().below();
            var target=new net.minecraft.world.phys.BlockHitResult(mc.player.position(),net.minecraft.core.Direction.UP,pos,false);
            var block=inspect.inspect(mc,target);
            var living=inspect.inspect(mc,new net.minecraft.world.phys.EntityHitResult(mc.player));
            if(block!=null&&!block.name().isEmpty()&&living!=null&&living.fraction()<0&&living.detail().contains("♥")&&inspect.inspect(mc,null)==null)
                System.out.println("IFLOW INSPECT PASS");
            var invScreen=new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player);
            for(var region:InventoryArt.regions(invScreen,176,166)){
                var rect=new java.awt.Rectangle(region.x(),region.y(),region.w(),region.h());
                if(rect.intersects(25,7,51,72)||rect.intersects(7,7,18,72)||rect.intersects(76,61,18,18))
                    throw new AssertionError("Background overlaps equipment");
            }
            System.out.println("IFLOW MODEL CLEAR");
            var art=InventoryArt.INSTANCE;
            try{
                Files.createDirectories(InventoryArt.DIR);
                var image=new java.awt.image.BufferedImage(80,40,java.awt.image.BufferedImage.TYPE_INT_RGB);
                for(int y=0;y<40;y++)for(int x=0;x<80;x++)
                    image.setRGB(x,y,0x30758a+x*0x010000+y*0x000102);
                for(String ext:new String[]{"jpg","png"}){
                    var file=InventoryArt.DIR.resolve("qa."+ext);
                    javax.imageio.ImageIO.write(image,ext,file.toFile());
                    if(InventoryArt.decode(file)==null)throw new AssertionError(ext);
                }
                var bad=InventoryArt.DIR.resolve("invalid.png");
                Files.writeString(bad,"invalid");
                if(InventoryArt.decode(bad)!=null)throw new AssertionError("bad image");
                art.file="qa.png";art.enabled=true;
                if(art.bounds(100,100,80,40).y()!=25)throw new AssertionError("fit");
            }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            var timing=InventoryFade.Client.timing;
            int old=timing.remove;
            var icon=new InventoryFade.Client.BarIcon(new net.minecraft.world.item.ItemStack(Items.RAW_IRON),0);
            long t=1_000_000_000L;
            icon.aim(10,1,t);
            timing.remove=400;
            icon.aim(10,0,t*2);
            long mid=t*2+200_000_000L;
            boolean ok=icon.scale(mid)==.5f && icon.scale(t*2+400_000_000L)==0;
            icon.aim(20,1,mid);
            ok &= icon.scale(mid)==.5f && icon.scale(t*3)==1 && icon.position(t*3)==20;
            timing.remove=0;
            icon.aim(20,0,t*3);
            if(ok&&icon.scale(t*3)==0)System.out.println("IFLOW REMOVE PASS");
            timing.remove=old;
        }
        if(smoke&&elapsed==50){
            previousVertical=InventoryFade.Client.hotbarVertical;
            previousDock=InventoryFade.Client.dock.enabled;
            InventoryFade.Client.dock.enabled=true;
            InventoryFade.Client.hotbarVertical=false;
            InventoryFade.Client.mode=0;
        }
        if(smoke&&elapsed==65){
            var dock=InventoryFade.Client.dock;
            dockCheck=dock.size()==9 && dock.focus()==mc.player.getInventory().getSelectedSlot();
            InventoryFade.Client.mode=1;
            InventoryFade.Client.hotbarVertical=true;
            dock.reset();
        }
        if(smoke&&elapsed==80){
            var dock=InventoryFade.Client.dock;
            dockCheck &= dock.size()==9 && dock.focus()==mc.player.getInventory().getSelectedSlot();
            InventoryFade.Client.hotbarVertical=false;
            InventoryFade.Client.mode=2;
            dock.reset();
        }
        if(smoke&&elapsed==120){
            var dock=InventoryFade.Client.dock;
            if(dockCheck && dock.size()==3 && dock.focus()>=0 && dock.scale(dock.focus())>1)
                System.out.println("IFLOW DOCK WORLD PASS");
            else System.out.println("IFLOW DOCK FAILURE "+dockCheck+" "+dock.size()+" "+dock.focus());
            dock.enabled=previousDock;
            InventoryFade.Client.hotbarVertical=previousVertical;
        }
        if(smoke&&elapsed==55){
            InventoryFade.Client.side.read(new java.util.Properties());
            InventoryFade.Client.sideKey.setDown(true);
            startX=mc.player.getX();
            startZ=mc.player.getZ();
            mc.options.keyUp.setDown(true);
        }
        if(smoke&&elapsed==75){
            double distance=Math.hypot(mc.player.getX()-startX,mc.player.getZ()-startZ);
            mc.options.keyUp.setDown(false);
            InventoryFade.Client.sideKey.setDown(false);
            if(InventoryFade.Client.side.visible() && mc.gui.screen()==null && distance>0.5)
                System.out.println("IFLOW SIDE WALK PASS "+distance);
            else System.out.println("IFLOW SIDE WALK FAILURE "+distance+" "+InventoryFade.Client.side.visible());
        }
        if(smoke&&elapsed==90){
            if(!InventoryFade.Client.side.visible())System.out.println("IFLOW SIDE RELEASE PASS");
            var panel=InventoryFade.Client.side;
            panel.read(new java.util.Properties());
            panel.set(BAR,1);
            panel.set(ARMOR,1);
            panel.set(HAND,1);
            panel.set(ACTIVATION,1);
            net.minecraft.client.KeyMapping.click(InventoryFade.Client.sideKey.getDefaultKey());
        }
        if(smoke&&elapsed==115){
            var panel=InventoryFade.Client.side;
            int full=panel.collect(mc,false);
            panel.set(EMPTY,0);
            int compact=panel.collect(mc,false);
            if(full==41 && compact==11 && panel.visible() && mc.gui.screen()==null)
                System.out.println("IFLOW SIDE WORLD PASS");
            else System.out.println("IFLOW SIDE FAILURE "+full+" "+compact+" "+panel.visible()+" "+mc.isWindowActive()+" "+mc.gui.screen());
            net.minecraft.client.KeyMapping.click(InventoryFade.Client.sideKey.getDefaultKey());
        }
        if(smoke&&elapsed==130){
            if(!InventoryFade.Client.side.visible())System.out.println("IFLOW SIDE HIDDEN");
            InventoryFade.Client.side.read(new java.util.Properties());
            int iron=0,apple=0,ore=0;
            for(int i=0;i<36;i++){
                var stack=mc.player.getInventory().getItem(i);
                if(stack.is(Items.RAW_IRON))iron+=stack.getCount();
                if(stack.is(Items.GOLDEN_APPLE))apple+=stack.getCount();
                if(stack.is(Items.DIAMOND_ORE))ore+=stack.getCount();
            }
            System.out.println("IFLOW WORLD "+iron+" "+apple+" "+ore);
            System.out.println("IFLOW ICONS "+InventoryFade.Client.visibleIcons.size());
            var server=mc.getSingleplayerServer();
            var uuid=mc.player.getUUID();
            server.execute(()->{
                var player=server.getPlayerList().getPlayer(uuid);
                if(player==null)return;
                var chest=new SimpleContainer(54);
                chest.setItem(7,new ItemStack(Items.COBBLESTONE,37));
                chest.setItem(12,new ItemStack(Items.COBBLESTONE,38));
                chest.setItem(14,new ItemStack(Items.RAW_IRON,9));
                chest.setItem(19,new ItemStack(Items.DIAMOND_ORE,3));
                chest.setItem(35,new ItemStack(Items.OAK_LOG,5));
                player.openMenu(new SimpleMenuProvider((id,inv,p)->ChestMenu.sixRows(id,inv,chest),Component.literal("InterfaceFlow QA")));
            });
        }
        if(!smoke)return;
        if(elapsed==160&&mc.gui.screen() instanceof ContainerScreen screen){
            InventoryFade.Client.order=0;
            InventoryFade.Client.reverse=false;
            InventoryFade.Client.excludeBar=false;
            InventoryFade.Client.sortScreen(screen);
        }
        if(elapsed==185){
            var snapshot=InventoryFade.Client.currentLayout();
            try{
                var stack=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE);
                stack.setDamageValue(stack.getMaxDamage()-2);
                Extras.v[6]=1;Extras.v[7]=2;
                if(!Extras.worn(stack))throw new AssertionError("tool guard");
                Extras.stars.add(Extras.id(stack));
                if(!Extras.favorite(stack.copy()))throw new AssertionError("favorite");
                Extras.custom[1][18]=73;Extras.custom[1][32]=1;
                var changed=InventoryFade.Client.currentLayout();
                Extras.custom[1][18]=2;
                InventoryFade.Client.restoreProfile(changed);
                if(Extras.custom[1][18]!=73||!Extras.favorite(stack))throw new AssertionError("new profile fields");
                var menu=mc.player.containerMenu;
                Extras.v[13]=1;
                InventoryFade.Client.pins.add(InventoryFade.Client.pinId(menu.slots.getFirst(),mc));
                if(!Extras.blockInput(menu.containerId,0,0,net.minecraft.world.inventory.ContainerInput.PICKUP,mc.player))
                    throw new AssertionError("lock");
                System.out.println("IFLOW EXTRAS PASS");
            }finally{InventoryFade.Client.restoreProfile(snapshot);}
            if(InventoryArt.INSTANCE.loaded.equals("qa.png"))System.out.println("IFLOW ART PASS");
            InventoryArt.INSTANCE.enabled=false;
            InventoryArt.INSTANCE.file="";
        }
        if(elapsed==185&&mc.gui.screen() instanceof ContainerScreen screen){
            var slots=screen.getMenu().slots;
            System.out.println("IFLOW MERGE "+slots.get(0).getItem().getCount()+" "+slots.get(1).getItem().getCount());
            InventoryFade.Client.transferMatches(screen,false,ItemStack.EMPTY);
        }
        if(elapsed==210){
            var server=mc.getSingleplayerServer();
            var uuid=mc.player.getUUID();
            server.execute(()->{
                var player=server.getPlayerList().getPlayer(uuid);
                if(player==null||!(player.containerMenu instanceof ChestMenu chest))return;
                var inv=player.getInventory();
                System.out.println("IFLOW SERVER "+inv.countItem(Items.RAW_IRON)+" "+inv.countItem(Items.DIAMOND_ORE)
                    +" "+chest.getContainer().countItem(Items.COBBLESTONE)+" "+chest.getContainer().countItem(Items.OAK_LOG)
                    +" "+chest.getCarried().isEmpty());
            });
        }
        if(elapsed==235&&mc.gui.screen() instanceof ContainerScreen screen){
            InventoryFade.Client.transferMatches(screen,true,new ItemStack(Items.RAW_IRON));
        }
        if(elapsed==255&&mc.gui.screen() instanceof ContainerScreen screen){
            System.out.println("IFLOW DEPOSIT "+((ChestMenu)screen.getMenu()).getContainer().countItem(Items.RAW_IRON));
            mc.player.closeContainer();
        }
        if(elapsed==258){
            beforeDesigner=InventoryFade.Client.currentLayout();
            var card=new Designer.Card();card.text="{name} | {xyz} {fps} {time}";card.scale=120;
            Designer.cards.add(card);InventoryFade.Client.skins[0]=1;Extras.v[38]=1;Extras.v[32]=1;
            var saved=InventoryFade.Client.currentLayout();
            InventoryFade.Client.restoreProfile(saved);
            if(Designer.cards.getLast().scale!=120||Extras.v[38]!=1)throw new AssertionError("designer");
            int target=InventoryFade.Client.activeProfile==12?11:12;
            var old=InventoryFade.Client.layoutProfiles[target-1];
            var battle=InventoryFade.Client.currentLayout();battle.setProperty("extra.32","0");
            InventoryFade.Client.layoutProfiles[target-1]=battle;
            Extras.v[8]=1;Extras.v[37]=target;Extras.combat=60;Extras.battle(true);
            if(Extras.v[32]!=0||Extras.peaceful==null)throw new AssertionError("combat");
            Extras.combat=0;Extras.battle(true);
            if(Extras.v[32]!=1||Extras.peaceful!=null)throw new AssertionError("return");
            InventoryFade.Client.layoutProfiles[target-1]=old;
        }
        if(elapsed==273){
            if(Designer.cards.getLast().w<=0)throw new AssertionError("render card");
            InventoryFade.Client.restoreProfile(beforeDesigner);
            System.out.println("IFLOW DESIGNER PASS");
        }
        if(elapsed==275)mc.player.connection.sendCommand("function iflow:pickup");
        if(elapsed==310){
            System.out.println("IFLOW PICKUP "+mc.player.getInventory().countItem(Items.COBBLESTONE)+" "+InventoryFade.Client.amount);
            mc.player.connection.sendCommand("item replace entity @s hotbar.1 with minecraft:snowball 1");
            mc.player.connection.sendCommand("item replace entity @s inventory.8 with minecraft:snowball 12");
        }
        if(elapsed==330){
            InventoryFade.Client.mode=0;
            mc.player.getInventory().setSelectedSlot(1);
            mc.player.setXRot(-70);
        }
        if(elapsed==340){
            net.minecraft.client.KeyMapping.click(mc.options.keyUse.getDefaultKey());
        }
        if(elapsed==365){
            var server=mc.getSingleplayerServer();
            var uuid=mc.player.getUUID();
            server.execute(()->{
                var player=server.getPlayerList().getPlayer(uuid);
                if(player!=null)System.out.println("IFLOW REFILL "+player.getInventory().getItem(1).getCount()
                    +" "+player.getInventory().countItem(Items.SNOWBALL));
            });
        }
        if(elapsed==375){
            InventoryFade.Client.mode=1;
            mc.player.connection.sendCommand("item replace entity @s hotbar.1 with minecraft:golden_apple 1");
            mc.player.connection.sendCommand("item replace entity @s inventory.8 with minecraft:golden_apple 7");
        }
        if(elapsed==395){
            mc.options.keyUse.setDown(true);
            net.minecraft.client.KeyMapping.click(mc.options.keyUse.getDefaultKey());
        }
        if(elapsed==430)mc.options.keyUse.setDown(false);
        if(elapsed==450){
            checkHand(mc,1,Items.GOLDEN_APPLE,"FOOD");
            InventoryFade.Client.mode=2;
            mc.player.connection.sendCommand("item replace entity @s hotbar.1 with minecraft:air");
            mc.player.connection.sendCommand("item replace entity @s inventory.8 with minecraft:snowball 8");
            mc.player.connection.sendCommand("item replace entity @s weapon.offhand with minecraft:snowball 1");
        }
        if(elapsed==470)net.minecraft.client.KeyMapping.click(mc.options.keyUse.getDefaultKey());
        if(elapsed==490){
            checkHand(mc,40,Items.SNOWBALL,"OFFHAND");
            mc.player.connection.sendCommand("item replace entity @s hotbar.1 with minecraft:dirt 1");
            mc.player.connection.sendCommand("item replace entity @s inventory.8 with minecraft:dirt 20");
            mc.player.setXRot(50);
        }
        if(elapsed==510)net.minecraft.client.KeyMapping.click(mc.options.keyUse.getDefaultKey());
        if(elapsed==535)checkHand(mc,1,Items.DIRT,"BLOCK");
        if(elapsed==536)mc.player.setXRot(86);
        if(elapsed==540){
            var uuid=mc.player.getUUID();
            var server=mc.getSingleplayerServer();
            server.execute(()->{
                var pl=server.getPlayerList().getPlayer(uuid);
                var pos=pl.blockPosition().below();
                pl.level().setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
                var barrel=(net.minecraft.world.Container)pl.level().getBlockEntity(pos);
                barrel.setItem(26,new net.minecraft.world.item.ItemStack(Items.EMERALD,17));
                if(ChestNetwork.snapshot(pl,pos).size()==27&&ChestNetwork.snapshot(pl,pos.above()).isEmpty())
                    System.out.println("IFLOW PEEK SERVER PASS");
            });
        }
        if(elapsed==550)mc.options.keyShift.setDown(true);
        if(elapsed==600){
            var list=ChestPreview.current();
            if(list.size()==27&&list.get(26).getCount()==17&&mc.gui.screen()==null)System.out.println("IFLOW PEEK LIVE PASS");
            else System.out.println("IFLOW PEEK FAIL "+list.size()+" "+mc.hitResult+" "+net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.canSend(ChestNetwork.Ask.TYPE.id()));
            mc.options.keyShift.setDown(false);
        }
        if(elapsed==610 && mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)
            mc.gameMode.useItemOn(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);
        if(elapsed==630&&mc.gui.screen()!=null)mc.player.closeContainer();
        if(elapsed==640&&mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit){
            var snap=ChestPreview.cached(ChestPreview.identify(mc,hit.getBlockPos()));
            if(snap!=null&&snap.items().get(26).getCount()==17)System.out.println("IFLOW CACHE PASS");
        }
        if(elapsed>=650)ContainerAudit.tick(mc,elapsed-650);
    }

    private static void checkHand(Minecraft mc,int target,net.minecraft.world.item.Item item,String label){
        var uuid=mc.player.getUUID();
        var server=mc.getSingleplayerServer();
        server.execute(()->{
            var player=server.getPlayerList().getPlayer(uuid);
            if(player==null)return;
            var stack=player.getInventory().getItem(target);
            System.out.println("IFLOW "+label+" "+(stack.is(item)?stack.getCount():0));
        });
    }
}















package ru.codex.inventoryfade;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import static ru.codex.inventoryfade.FlowFabric.*;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.Slot;

















import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class InventoryFade {
    public static final String MOD_ID = "inventoryfade";

    public InventoryFade() {
        // The HUD editor is client-only; all client classes live in the client subscriber below.
    }

    public static final class ModBusEvents {
        public static void registerKeys() {
            Client.registerKeys();
        }

        public static void registerHudLayers() {
            
            HudElementRegistry.attachElementAfter(VanillaHudElements.INFO_BAR_FOREGROUND,
                    Identifier.fromNamespaceAndPath(MOD_ID, "durability"), Client::renderDurabilityBar);
            HudElementRegistry.attachElementAfter(Identifier.fromNamespaceAndPath(MOD_ID, "durability"),
                    Identifier.fromNamespaceAndPath(MOD_ID, "held_item"), Client::renderHeldItem);
            HudElementRegistry.replaceElement(VanillaHudElements.INFO_BAR, layer -> Client.wrapExperienceLayer(layer, Client.ExperiencePart.BACKGROUND));
            HudElementRegistry.replaceElement(VanillaHudElements.EXPERIENCE_LEVEL, layer -> Client.wrapExperienceLayer(layer, Client.ExperiencePart.LEVEL));
            HudElementRegistry.replaceElement(VanillaHudElements.INFO_BAR_FOREGROUND, layer -> Client.wrapExperienceLayer(layer, Client.ExperiencePart.BAR));
            HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, layer -> (g,d)->{
                var mc=Minecraft.getInstance();
                if(Extras.on(20)&&mc.options.getCameraType().isFirstPerson()&&mc.player!=null&&!mc.player.isSpectator()&&!mc.gui.hud.isHidden())Extras.cross(g);
                else layer.extractRenderState(g,d);
            });
            HudElementRegistry.replaceElement(VanillaHudElements.HEALTH_BAR, Client::wrapHealthLayer);
            HudElementRegistry.replaceElement(VanillaHudElements.ARMOR_BAR, Client::wrapArmorLayer);
            HudElementRegistry.replaceElement(VanillaHudElements.FOOD_BAR, Client::wrapFoodLayer);
            HudElementRegistry.replaceElement(VanillaHudElements.CHAT, layer -> (g, d) -> {
                if (!Client.isVisible(Client.Part.CHAT)) return;
                float previousOpacity = Client.pushHudOpacity(Client.Part.CHAT);
                try {
                    Client.renderTransformedLayer(Client.Part.CHAT, layer, g, d, Client.chatX, Client.chatY,
                            Client.chatScaleX, Client.chatScaleY, 0, g.guiHeight() - 40);
                } finally { Client.restoreHudOpacity(previousOpacity); }
            });
            HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS, layer -> (g, d) -> {
                if (!Client.isVisible(Client.Part.EFFECTS)) return;
                float previousOpacity = Client.pushHudOpacity(Client.Part.EFFECTS);
                try {
                    Client.renderTransformedLayer(Client.Part.EFFECTS, layer, g, d, Client.effectsX, Client.effectsY,
                            1.0f, 1.0f, g.guiWidth(), 0);
                } finally { Client.restoreHudOpacity(previousOpacity); }
            });
        }

        public static void containerPressed(FlowEvent event) { Client.containerPressed(event); }

        public static void containerDragged(FlowEvent event) { Client.containerDragged(event); }

        public static void containerScrolled(FlowEvent event) { Client.containerScrolled(event); }

        public static void containerReleased(FlowEvent event) { Client.containerReleased(event); }

        public static void sortKeyPressed(FlowEvent event) { Client.sortKeyPressed(event); }

        public static void renderContainerExtras(FlowEvent event) { Client.renderContainerExtras(event); }

        public static void itemTooltip(FlowEvent event) { Client.appendInventoryTotal(event); }

        public static void hudEditorPressed(FlowEvent event) { Client.hudEditorPressed(event); }

        public static void hudEditorDragged(FlowEvent event) { Client.hudEditorDragged(event); }

        public static void hudEditorReleased(FlowEvent event) { Client.hudEditorReleased(event); }

    }

    public static final class Client {
        public static boolean hideOwnArmor;
        enum Part { HOTBAR, DURABILITY, ITEM, XP, HEALTH, ARMOR, FOOD, CHAT, EFFECTS }

        private static final long DEFAULT_IDLE_DELAY_MS = 4_000;
        private static final long DEFAULT_FADE_DURATION_MS = 1_000;
        private static final Path CONFIG = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("inventoryfade-client.properties");
        private static final Identifier ARMOR_EMPTY_SPRITE = Identifier.withDefaultNamespace("hud/armor_empty");
        private static final Identifier ARMOR_HALF_SPRITE = Identifier.withDefaultNamespace("hud/armor_half");
        private static final Identifier ARMOR_FULL_SPRITE = Identifier.withDefaultNamespace("hud/armor_full");
        private static final Identifier FOOD_EMPTY_SPRITE = Identifier.withDefaultNamespace("hud/food_empty");
        private static final Identifier FOOD_HALF_SPRITE = Identifier.withDefaultNamespace("hud/food_half");
        private static final Identifier FOOD_FULL_SPRITE = Identifier.withDefaultNamespace("hud/food_full");
        private static final Identifier FOOD_EMPTY_HUNGER_SPRITE = Identifier.withDefaultNamespace("hud/food_empty_hunger");
        private static final Identifier FOOD_HALF_HUNGER_SPRITE = Identifier.withDefaultNamespace("hud/food_half_hunger");
        private static final Identifier FOOD_FULL_HUNGER_SPRITE = Identifier.withDefaultNamespace("hud/food_full_hunger");
        private static final int SORT_BUTTON_SIZE = 14;
        private static final int SORT_BUTTON_MARGIN = 4;
        private static final int[] HUD_COLORS = {
                0xFFFFD46A, 0xFF55DDEE, 0xFF55D889, 0xFFB17CFF,
                0xFFFF5C5C, 0xFFEAEAEA, 0xFFFF941F, 0xFFFF72AD
        };
        private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "controls"));
        static KeyMapping toggleEditor, sideKey, wardrobeKey;
        static final SideInventory side = new SideInventory();
        static final MotionTiming timing = new MotionTiming();
        static final HotbarDock dock = new HotbarDock();
        private static KeyMapping sortKey;
        private static int sortButtonOffsetX;
        private static int sortButtonOffsetY;
        private static int xOffset;
        private static int yOffset;
        private static int durabilityX;
        private static int durabilityY;
        private static int itemX = 100;
        private static int itemY = -20;
        private static int xpX;
        private static int xpY;
        private static int healthX, healthY;
        private static int armorX, armorY;
        private static int foodX, foodY;
        private static int chatX, chatY;
        private static int effectsX, effectsY;
        private static float hotbarScaleX = 1f, hotbarScaleY = 1f;
        private static float durabilityScaleX = 1f, durabilityScaleY = 1f;
        private static float itemScaleX = 1f, itemScaleY = 1f;
        private static float xpScaleX = 1f, xpScaleY = 1f;
        private static float healthScaleX = 1f, healthScaleY = 1f;
        private static float armorScaleX = 1f, armorScaleY = 1f;
        private static float foodScaleX = 1f, foodScaleY = 1f;
        private static float chatScaleX = 1f, chatScaleY = 1f;
        static boolean hotbarVertical;
        private static boolean xpVertical;
        private static boolean healthVertical;
        private static boolean armorVertical;
        private static boolean foodVertical;
        private static boolean autoScaleHud = true;
        private static int interfaceColorIndex;
        private static int healthColorIndex = 4;
        private static int xpColorIndex = 2;
        private static int durabilityColorIndex = 6;
        private static boolean mouseTweaksLmbCollect = true;
        private static boolean mouseTweaksRmbPlace = true;
        private static boolean mouseTweaksWheel = true;
        private static final boolean[] partVisible = {true, true, true, true, true, true, true, true, true};
        private static final float[] partOpacity = {1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f};
        // Horizontal anchors: left=0, center=1, right=2. Vertical anchors: top=0, center=1, bottom=2.
        private static final int[] partAnchorX = {1, 1, 1, 1, 1, 1, 1, 0, 2};
        private static final int[] partAnchorY = {2, 2, 2, 2, 2, 2, 2, 2, 0};
        static final ThreadLocal<Float> activeHudOpacity = ThreadLocal.withInitial(() -> 1.0f);
        private static final ThreadLocal<Part> activeHudPart = new ThreadLocal<>();
        private static final ThreadLocal<Float> activeItemOpacity = ThreadLocal.withInitial(() -> 1.0f);
        private static final Map<GuiItemRenderState, Float> itemOpacityByState = java.util.Collections.synchronizedMap(new WeakHashMap<>());
        static final int PROFILE_COUNT = 12;
        static final String[] profileNames=new String[PROFILE_COUNT];
        static Properties defaults;
        static final Properties[] layoutProfiles = new Properties[PROFILE_COUNT];
        static int activeProfile = 1;
        private static long idleDelayMs = DEFAULT_IDLE_DELAY_MS;
        private static long fadeDurationMs = DEFAULT_FADE_DURATION_MS;
        private static boolean editing;
        private static long lastActivity = System.currentTimeMillis();
        private static int previousSelectedSlot = -1;
        private static boolean transformPushed;
        private static float previousHotbarOpacity = 1.0f;
        private static AbstractContainerScreen<?> dragScreen;
        private static AbstractContainerScreen<?> sortButtonScreen;
        private static double sortButtonPressX, sortButtonPressY;
        private static double sortButtonPointerOffsetX, sortButtonPointerOffsetY;
        private static boolean sortButtonMoved;
        static final Set<Integer> draggedSlots = new HashSet<>();
        private static double dragLastX, dragLastY;
        private static AbstractContainerScreen<?> lmbCollectScreen;
        private static boolean lmbCollectArmed;
        private static final Set<Integer> lmbCollectedSlots = new HashSet<>();
        private static double lmbLastX, lmbLastY;
        private static AbstractContainerScreen<?> rmbPlaceScreen;
        private static final Set<Integer> rmbPlacedSlots = new HashSet<>();
        private static double rmbLastX, rmbLastY;
        private static int wheelLastSlot = -1;
        private static int wheelDirection;
        private static double wheelRemainder;
        private static AbstractContainerScreen<?> wheelScreen;
        private static double previousMouseX = Double.NaN;
        private static double previousMouseY = Double.NaN;



        
        static Part mapped(Identifier id){
            if(id.equals(VanillaHudElements.HOTBAR))return Part.HOTBAR;
            if(id.equals(VanillaHudElements.HEALTH_BAR))return Part.HEALTH;
            if(id.equals(VanillaHudElements.FOOD_BAR))return Part.FOOD;
            if(id.equals(VanillaHudElements.ARMOR_BAR))return Part.ARMOR;
            if(id.equals(VanillaHudElements.CHAT))return Part.CHAT;
            if(id.equals(VanillaHudElements.MOB_EFFECTS))return Part.EFFECTS;
            if(id.equals(VanillaHudElements.INFO_BAR_FOREGROUND)||id.equals(VanillaHudElements.INFO_BAR)||id.equals(VanillaHudElements.EXPERIENCE_LEVEL))return Part.XP;
            if(id.getNamespace().equals(MOD_ID)){
                if(id.getPath().equals("durability"))return Part.DURABILITY;
                if(id.getPath().equals("held_item"))return Part.ITEM;
            }
            return null;
        }
        
        static final int[] skins=new int[9],partMotion=new int[9];
        private static final float[] shiftX=new float[9],shiftY=new float[9];
        private static final int[] prevX=new int[9],prevY=new int[9];
        private static final long[] lastFrame=new long[9];
        public static void framePart(FlowEvent e){
            Part part=mapped(e.getName());
            if(part==null||part==Part.XP&&!e.getName().equals(VanillaHudElements.INFO_BAR))return;
            var mc=Minecraft.getInstance();int i=part.ordinal();
            var g=e.getGuiGraphics();
            boolean editor=mc.gui.screen() instanceof HudEditorScreen;
            long now=System.nanoTime();
            float dx=shiftX[i],dy=shiftY[i];
            shiftX[i]=shiftY[i]=0;
            if(mc.player==null||editor||mc.gui.hud.isHidden()||!Extras.on(29)&&skins[i]==0){lastFrame[i]=0;return;}
            var box=HudEditorScreen.geometry(part,g.guiWidth(),g.guiHeight());
            if(Extras.on(29)&&timing.enabled&&partMotion[i]==0&&lastFrame[i]!=0){
                float factor=(float)Math.exp(-(now-lastFrame[i])/85000000.0);
                shiftX[i]=(dx+prevX[i]-box.x)*factor;
                shiftY[i]=(dy+prevY[i]-box.y)*factor;
                if(Math.abs(shiftX[i])<.1)shiftX[i]=0;
                if(Math.abs(shiftY[i])<.1)shiftY[i]=0;
            }
            prevX[i]=box.x;prevY[i]=box.y;lastFrame[i]=now;
            int skin=skins[i];
            if(skin==0||!partVisible[i]||Extras.alpha[i]<=0)return;
            if(part==Part.EFFECTS&&mc.player.getActiveEffects().isEmpty()||part==Part.ARMOR&&mc.player.getArmorValue()==0||
               part==Part.ITEM&&mc.player.getMainHandItem().isEmpty()||part==Part.DURABILITY&&!mc.player.getMainHandItem().isDamageableItem())return;
            int[] v=skin==1?Extras.v:Extras.custom[skin-2];
            int x=box.x+Math.round(shiftX[i])-2,y=box.y+Math.round(shiftY[i])-2,w=box.width+4,h=box.height+4;
            float old=activeHudOpacity.get();
            activeHudOpacity.set(old*Extras.alpha[i]*partOpacity[i]);
            try{
                if(v[38]!=0&&Extras.alpha[i]>=1)Glass.draw(g,x,y,w,h,Math.min(v[26],Math.min(h,w)/2));
                Extras.panel(g,x,y,w,h,v);
            }finally{activeHudOpacity.set(old);}
        }
        static final int[] groupsHud=new int[9],conditions=new int[9];
        static final java.util.List<Part> layers=new java.util.ArrayList<>(java.util.List.of(Part.CHAT,Part.ARMOR,Part.HEALTH,Part.FOOD,Part.DURABILITY,Part.XP,Part.HOTBAR,Part.ITEM,Part.EFFECTS));
        private static boolean isVisible(Part part) {
            if(!partVisible[part.ordinal()])return false;
            var mc=Minecraft.getInstance();
            var player=mc.player;
            if(player==null||mc.gui.screen() instanceof HudEditorScreen)return true;
            boolean important=Extras.combat()&&(part==Part.HEALTH||part==Part.FOOD||part==Part.ARMOR);
            boolean smart=(!Extras.on(2)||mc.gui.screen()==null)
                &&(part!=Part.HEALTH||!Extras.on(0)||player.getHealth()<player.getMaxHealth()||player.getAbsorptionAmount()>0)
                &&(part!=Part.FOOD||!Extras.on(1)||player.getFoodData().getFoodLevel()<20);
            return Extras.visible(part,important||smart&&switch(conditions[part.ordinal()]){
                case 1->mc.gui.screen()==null;
                case 2->player.getHealth()<player.getMaxHealth();
                case 3->player.isShiftKeyDown();
                case 4->!player.getMainHandItem().isEmpty();
                default->true;
            });
        }
        private static float opacity(Part part) { return partOpacity[part.ordinal()]; }

        private static float pushHudOpacity(Part part) {
            float previous = activeHudOpacity.get();
            activeHudOpacity.set(previous * opacity(part) * (Minecraft.getInstance().gui.screen() instanceof HudEditorScreen?1:Extras.alpha[part.ordinal()]));
            activeHudPart.set(part);
            return previous;
        }

        private static void restoreHudOpacity(float previous) {
            activeHudOpacity.set(previous);
            activeHudPart.remove();
        }

        private static int hudColor(int index) { return HUD_COLORS[Math.floorMod(index, HUD_COLORS.length)]; }

        private static int colorWithAlpha(int color, int alpha) { return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24); }

        private static int lighter(int color) {
            int red = Math.min(255, ((color >>> 16) & 0xFF) + 40);
            int green = Math.min(255, ((color >>> 8) & 0xFF) + 40);
            int blue = Math.min(255, (color & 0xFF) + 40);
            return (color & 0xFF000000) | (red << 16) | (green << 8) | blue;
        }

        /** Used by the HUD draw mixin to fade text, sprites, and filled shapes in the active element. */
        public static int applyHudOpacity(int color) {
            Part part = activeHudPart.get();
            if (part == Part.XP && (color & 0x00FFFFFF) == 0x80C342) {
                color = (color & 0xFF000000) | (hudColor(xpColorIndex) & 0x00FFFFFF);
            }
            return applyOpacity(color, activeHudOpacity.get());
        }

        public static void captureItemOpacity(GuiItemRenderState state) {
            float opacity = activeHudOpacity.get();
            if (opacity < 0.999f) itemOpacityByState.put(state, opacity);
            else itemOpacityByState.remove(state);
        }

        public static void beginItemOpacity(GuiItemRenderState state) {
            activeItemOpacity.set(itemOpacityByState.getOrDefault(state, 1.0f));
        }

        public static int applyItemOpacity(int color) {
            return applyOpacity(color, activeItemOpacity.get());
        }

        private static int applyOpacity(int color, float opacity) {
            int alpha = (color >>> 24) & 0xFF;
            int adjustedAlpha = Math.round(alpha * opacity);
            return (color & 0x00FFFFFF) | (adjustedAlpha << 24);
        }

        private static int defaultAnchorX(Part part) {
            return switch (part) { case CHAT -> 0; case EFFECTS -> 2; default -> 1; };
        }

        private static int defaultAnchorY(Part part) { return part == Part.EFFECTS ? 0 : 2; }

        private static float anchorPoint(int anchor, int screenSize, float elementSize) {
            return switch (anchor) {
                case 0 -> 0.0f;
                case 2 -> screenSize - elementSize;
                default -> (screenSize - elementSize) / 2.0f;
            };
        }

        private static float anchorShiftX(Part part, int screenWidth, float elementWidth) {
            return shiftX[part.ordinal()]+anchorPoint(partAnchorX[part.ordinal()], screenWidth, elementWidth)
                    - anchorPoint(defaultAnchorX(part), screenWidth, elementWidth);
        }

        private static float anchorShiftY(Part part, int screenHeight, float elementHeight) {
            return shiftY[part.ordinal()]+anchorPoint(partAnchorY[part.ordinal()], screenHeight, elementHeight)
                    - anchorPoint(defaultAnchorY(part), screenHeight, elementHeight);
        }

        private static float hudWidth(Part part, int screenWidth, int screenHeight) {
            float fit = autoScaleFactor(screenWidth, screenHeight);
            float scale = switch (part) {
                case HOTBAR -> hotbarScaleX; case DURABILITY -> durabilityScaleX; case ITEM -> itemScaleX;
                case XP -> xpScaleX; case HEALTH -> healthScaleX; case ARMOR -> armorScaleX;
                case FOOD -> foodScaleX; case CHAT -> chatScaleX; case EFFECTS -> 1.0f;
            };
            float width = switch (part) {
                case HOTBAR -> hotbarVertical ? 24 : 182;
                case DURABILITY -> 182; case ITEM -> 23;
                case XP -> xpVertical ? 40 : 182;
                case HEALTH -> healthVertical ? 15 : 81;
                case ARMOR -> armorVertical ? 12 : 81;
                case FOOD -> foodVertical ? 12 : 81;
                case CHAT -> 174; case EFFECTS -> 100;
            };
            return width * scale * fit;
        }

        private static float hudHeight(Part part, int screenWidth, int screenHeight) {
            float fit = autoScaleFactor(screenWidth, screenHeight);
            float scale = switch (part) {
                case HOTBAR -> hotbarScaleY; case DURABILITY -> durabilityScaleY; case ITEM -> itemScaleY;
                case XP -> xpScaleY; case HEALTH -> healthScaleY; case ARMOR -> armorScaleY;
                case FOOD -> foodScaleY; case CHAT -> chatScaleY; case EFFECTS -> 1.0f;
            };
            float height = switch (part) {
                case HOTBAR -> hotbarVertical ? 206 : 24;
                case DURABILITY -> 18; case ITEM -> 23;
                case XP -> xpVertical ? 182 : 19;
                case HEALTH -> healthVertical ? 100 : 10;
                case ARMOR -> armorVertical ? 100 : 10;
                case FOOD -> foodVertical ? 100 : 10;
                case CHAT -> 44; case EFFECTS -> 56;
            };
            return height * scale * fit;
        }

        private static void changeOffsetX(Part part, int amount) {
            switch (part) {
                case HOTBAR -> xOffset += amount; case DURABILITY -> durabilityX += amount; case ITEM -> itemX += amount;
                case XP -> xpX += amount; case HEALTH -> healthX += amount; case ARMOR -> armorX += amount;
                case FOOD -> foodX += amount; case CHAT -> chatX += amount; case EFFECTS -> effectsX += amount;
            }
        }

        private static void changeOffsetY(Part part, int amount) {
            switch (part) {
                case HOTBAR -> yOffset += amount; case DURABILITY -> durabilityY += amount; case ITEM -> itemY += amount;
                case XP -> xpY += amount; case HEALTH -> healthY += amount; case ARMOR -> armorY += amount;
                case FOOD -> foodY += amount; case CHAT -> chatY += amount; case EFFECTS -> effectsY += amount;
            }
        }

        private static void registerKeys() {
            
            toggleEditor = new KeyMapping("key.inventoryfade.editor", InputConstants.KEY_F8, CATEGORY);
            net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(toggleEditor);
            wardrobeKey = new KeyMapping("key.inventoryfade.wardrobe", InputConstants.KEY_K, CATEGORY);
            net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(wardrobeKey);
            sideKey = new KeyMapping("key.inventoryfade.side", InputConstants.KEY_LALT, CATEGORY);
            net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(sideKey);
            ChestPreview.key=new KeyMapping("key.inventoryfade.peek",InputConstants.UNKNOWN.getValue(),CATEGORY);
            net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(ChestPreview.key);
            sortKey = new KeyMapping("key.inventoryfade.sort", InputConstants.KEY_R, CATEGORY);
            net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(sortKey);
            net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(deposit=new KeyMapping("key.inventoryfade.deposit",InputConstants.KEY_G,CATEGORY));
            net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(withdraw=new KeyMapping("key.inventoryfade.withdraw",InputConstants.KEY_H,CATEGORY));
            net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(pin=new KeyMapping("key.inventoryfade.pin",InputConstants.KEY_P,CATEGORY));
        }

        static boolean isSupportedContainer(Screen screen) {
            if(!(screen instanceof AbstractContainerScreen<?> container))return false;
            var menu=container.getMenu();
            // Custom screens can use the same storage menu. Never infer storage from slot count.
            return menu instanceof net.minecraft.world.inventory.ChestMenu
                    || menu instanceof net.minecraft.world.inventory.HopperMenu
                    || menu instanceof net.minecraft.world.inventory.ShulkerBoxMenu
                    || menu instanceof net.minecraft.world.inventory.DispenserMenu;
        }

        private static boolean isSortableScreen(Screen screen) {
            return isSupportedContainer(screen) || screen instanceof InventoryScreen;
        }

        static int searchRight(AbstractContainerScreen<?> screen,int right,int y){
            var win=Minecraft.getInstance().getWindow();
            if(Math.abs(sortButtonTop(screen)-y)<14)right=Math.min(right,sortButtonLeft(screen)-2);
            for(Arrow a:arrows)if(Math.abs(a.y(screen,win.getGuiScaledHeight())-y)<14)
                right=Math.min(right,a.x(screen,win.getGuiScaledWidth())-2);
            return right;
        }
        static int sortButtonLeft(AbstractContainerScreen<?> screen) {
            int base = ((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getLeftPos() + ((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getImageWidth() - SORT_BUTTON_SIZE - SORT_BUTTON_MARGIN;
            int maximum = Minecraft.getInstance().getWindow().getGuiScaledWidth() - SORT_BUTTON_SIZE;
            return Math.max(0, Math.min(maximum, base + sortButtonOffsetX));
        }

        static int sortButtonTop(AbstractContainerScreen<?> screen) {
            int base = ((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getTopPos() + SORT_BUTTON_MARGIN;
            int maximum = Minecraft.getInstance().getWindow().getGuiScaledHeight() - SORT_BUTTON_SIZE;
            return Math.max(0, Math.min(maximum, base + sortButtonOffsetY));
        }

        private static boolean shiftDown(MouseButtonEvent event) {
            return (event.modifiers() & 0x0001) != 0
                    || InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
                    || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
        }

        private static void containerPressed(FlowEvent event) {
            Screen screen = event.getScreen();
            MouseButtonEvent mouse = event.getMouseButtonEvent();
            if(screen instanceof AbstractContainerScreen<?> open&&(Extras.locked(((ru.codex.inventoryfade.mixin.ContainerAccess)open).flow$getHoveredSlot()))){
                event.setCanceled(true);return;
            }
            if (isSortableScreen(screen) && event.getButton() == InputConstants.MOUSE_BUTTON_LEFT && !shiftDown(mouse)) {
                AbstractContainerScreen<?> containerScreen = (AbstractContainerScreen<?>) screen;
                if(CompactButtons.active(containerScreen)){
                    int button=CompactButtons.hit(containerScreen,mouse.x(),mouse.y());
                    if(button>=0){
                        CompactButtons.press(containerScreen,button);
                        event.setCanceled(true);
                        return;
                    }
                }else{
                    Arrow action=arrowAt(containerScreen,event.getMouseX(),event.getMouseY());
                    if(isSupportedContainer(screen)&&action!=null){
                        event.setCanceled(true);
                        pressed=action;
                        arrowScreen=containerScreen;
                        pressX=event.getMouseX();pressY=event.getMouseY();
                        var win=Minecraft.getInstance().getWindow();
                        startX=action.x(containerScreen,win.getGuiScaledWidth());
                        startY=action.y(containerScreen,win.getGuiScaledHeight());
                        oldFx=action.fx;oldFy=action.fy;movedArrow=false;
                        return;
                    }
                    int bx = sortButtonLeft(containerScreen);
                    int by = sortButtonTop(containerScreen);
                    if (event.getMouseX() >= bx && event.getMouseX() < bx + SORT_BUTTON_SIZE
                            && event.getMouseY() >= by && event.getMouseY() < by + SORT_BUTTON_SIZE) {
                        sortButtonScreen = containerScreen;
                        sortButtonPressX = event.getMouseX();
                        sortButtonPressY = event.getMouseY();
                        sortButtonPointerOffsetX = sortButtonPressX - bx;
                        sortButtonPointerOffsetY = sortButtonPressY - by;
                        sortButtonMoved = false;
                        event.setCanceled(true);
                        return;
                    }
                }
            }
            if (!(screen instanceof AbstractContainerScreen<?> containerScreen)
                    || Minecraft.getInstance().player == null
                    || screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen
                    || containerScreen.getMenu()!=Minecraft.getInstance().player.containerMenu) return;
            if (event.getButton() == InputConstants.MOUSE_BUTTON_LEFT && !shiftDown(mouse)) {
                lmbCollectScreen = containerScreen;
                lmbCollectArmed = mouseTweaksLmbCollect && containerScreen.getMenu().getCarried().isEmpty();
                lmbCollectedSlots.clear();
                lmbLastX = event.getMouseX();
                lmbLastY = event.getMouseY();
                int startingSlot = slotIndexAt(containerScreen, lmbLastX, lmbLastY);
                if (startingSlot >= 0) lmbCollectedSlots.add(startingSlot);
                return;
            }
            if (event.getButton() == InputConstants.MOUSE_BUTTON_RIGHT && mouseTweaksRmbPlace
                    && !containerScreen.getMenu().getCarried().isEmpty()) {
                rmbPlaceScreen = containerScreen;
                rmbPlacedSlots.clear();
                rmbLastX = event.getMouseX();
                rmbLastY = event.getMouseY();
                event.setCanceled(true);
                placeOneUnderMouse(containerScreen, rmbLastX, rmbLastY);
                return;
            }
            if (!sweep || screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen
                    || !containerScreen.getMenu().getCarried().isEmpty() || event.getButton() != InputConstants.MOUSE_BUTTON_LEFT || !shiftDown(mouse)) return;
            int start=slotIndexAt(containerScreen,event.getMouseX(),event.getMouseY());
            if(start<0||containerScreen.getMenu()!=Minecraft.getInstance().player.containerMenu)return;
            dragScreen = containerScreen;
            draggedSlots.clear();
            dragLastX = event.getMouseX();
            dragLastY = event.getMouseY();
            event.setCanceled(true);
            moveHoveredStack(dragScreen, event.getMouseX(), event.getMouseY());
        }

        private static void containerDragged(FlowEvent event) {
            if(CompactButtons.tracking(event.getScreen(),event.getMouseButton())){event.setCanceled(true);return;}
            if(pressed!=null&&event.getScreen()==arrowScreen&&event.getMouseButton()==InputConstants.MOUSE_BUTTON_LEFT){
                event.setCanceled(true);
                moveArrow(event.getMouseX(),event.getMouseY());
                return;
            }
            if (sortButtonScreen != null && event.getScreen() == sortButtonScreen
                    && event.getMouseButton() == InputConstants.MOUSE_BUTTON_LEFT) {
                event.setCanceled(true);
                double dx = event.getMouseX() - sortButtonPressX;
                double dy = event.getMouseY() - sortButtonPressY;
                if (!sortButtonMoved && Math.hypot(dx, dy) < 3.0) return;
                sortButtonMoved = true;

                int baseLeft = ((ru.codex.inventoryfade.mixin.ContainerAccess)sortButtonScreen).flow$getLeftPos() + ((ru.codex.inventoryfade.mixin.ContainerAccess)sortButtonScreen).flow$getImageWidth() - SORT_BUTTON_SIZE - SORT_BUTTON_MARGIN;
                int baseTop = ((ru.codex.inventoryfade.mixin.ContainerAccess)sortButtonScreen).flow$getTopPos() + SORT_BUTTON_MARGIN;
                Minecraft mc = Minecraft.getInstance();
                int guiWidth = mc.getWindow().getGuiScaledWidth();
                int guiHeight = mc.getWindow().getGuiScaledHeight();
                int desiredLeft = (int) Math.round(event.getMouseX() - sortButtonPointerOffsetX);
                int desiredTop = (int) Math.round(event.getMouseY() - sortButtonPointerOffsetY);
                desiredLeft = Math.max(0, Math.min(guiWidth - SORT_BUTTON_SIZE, desiredLeft));
                desiredTop = Math.max(0, Math.min(guiHeight - SORT_BUTTON_SIZE, desiredTop));
                sortButtonOffsetX = desiredLeft - baseLeft;
                sortButtonOffsetY = desiredTop - baseTop;
                return;
            }
            if (rmbPlaceScreen == event.getScreen() && event.getMouseButton() == InputConstants.MOUSE_BUTTON_RIGHT) {
                event.setCanceled(true);
                double mouseX = event.getMouseX();
                double mouseY = event.getMouseY();
                moveRmbAlongPath(rmbPlaceScreen, rmbLastX, rmbLastY, mouseX, mouseY);
                rmbLastX = mouseX;
                rmbLastY = mouseY;
                return;
            }
            if (lmbCollectArmed && lmbCollectScreen == event.getScreen()
                    && event.getMouseButton() == InputConstants.MOUSE_BUTTON_LEFT) {
                event.setCanceled(true);
                double mouseX = event.getMouseX();
                double mouseY = event.getMouseY();
                if (!shiftDown(event.getMouseButtonEvent())
                        && !lmbCollectScreen.getMenu().getCarried().isEmpty()) {
                    collectAlongPath(lmbCollectScreen, lmbLastX, lmbLastY, mouseX, mouseY);
                }
                lmbLastX = mouseX;
                lmbLastY = mouseY;
                return;
            }
            if (dragScreen == null || event.getScreen() != dragScreen || event.getMouseButton() != InputConstants.MOUSE_BUTTON_LEFT) return;
            event.setCanceled(true);
            double mouseX = event.getMouseX();
            double mouseY = event.getMouseY();
            if (shiftDown(event.getMouseButtonEvent())) {
                moveAlongDragPath(dragScreen, dragLastX, dragLastY, mouseX, mouseY);
            }
            dragLastX = mouseX;
            dragLastY = mouseY;
        }

        private static void containerReleased(FlowEvent event) {
            if(CompactButtons.tracking(event.getScreen(),event.getButton())){
                event.setCanceled(true);
                CompactButtons.release(event.getMouseX(),event.getMouseY());
                return;
            }
            if(pressed!=null&&event.getScreen()==arrowScreen&&event.getButton()==InputConstants.MOUSE_BUTTON_LEFT){
                event.setCanceled(true);
                moveArrow(event.getMouseX(),event.getMouseY());
                if(movedArrow)finishArrow();
                else if(pressed.hit(arrowScreen,event.getMouseX(),event.getMouseY()))
                    transferMatches(arrowScreen,pressed.send,ItemStack.EMPTY);
                pressed=null;arrowScreen=null;
                return;
            }
            if (sortButtonScreen != null && event.getScreen() == sortButtonScreen
                    && event.getButton() == InputConstants.MOUSE_BUTTON_LEFT) {
                event.setCanceled(true);
                AbstractContainerScreen<?> screen = sortButtonScreen;
                boolean moved = sortButtonMoved;
                sortButtonScreen = null;
                sortButtonMoved = false;
                if (moved) saveConfig();
                else sortScreen(screen);
                return;
            }
            if (rmbPlaceScreen == event.getScreen() && event.getButton() == InputConstants.MOUSE_BUTTON_RIGHT) {
                event.setCanceled(true);
                rmbPlaceScreen = null;
                rmbPlacedSlots.clear();
                rmbLastX = Double.NaN;
                rmbLastY = Double.NaN;
                return;
            }
            if (lmbCollectScreen == event.getScreen() && event.getButton() == InputConstants.MOUSE_BUTTON_LEFT) {
                lmbCollectScreen = null;
                lmbCollectArmed = false;
                lmbCollectedSlots.clear();
                lmbLastX = Double.NaN;
                lmbLastY = Double.NaN;
            }
            if (dragScreen != null && event.getScreen() == dragScreen && event.getButton() == InputConstants.MOUSE_BUTTON_LEFT) {
                event.setCanceled(true);
                dragScreen = null;
                if(dragCounts.length>512)dragCounts=new int[0];
                draggedSlots.clear();
                dragLastX = Double.NaN;
                dragLastY = Double.NaN;
            }
        }

        static KeyMapping deposit, withdraw, pin;
        static boolean compactButtons;
        static boolean reverse, excludeBar, sweep=true, glow=true, strict=true;
        static int order, tint, intensity=60, ramp=150;
        static int highlightStyle=2;
        static long hoverStart;

        private static void highlight(GuiGraphicsExtractor g,int x,int y,float progress,float pulse){
            if(progress<=0)return;
            int base=tintRgb < 0 ? hudColor(tint) : 0xff000000 | tintRgb;
            int wash=Math.round(intensity*progress);
            if(highlightStyle==0){
                g.fill(x,y,x+16,y+10,colorWithAlpha(base,wash));
                return;
            }
            // Leave the bottom of the stack clear for durability and count.
            g.fillGradient(x,y,x+16,y+11,colorWithAlpha(base,wash),colorWithAlpha(base,0));
            int opacity=Math.round((150+intensity*.75f)*progress*pulse);
            int edge=colorWithAlpha(lighter(base),opacity);
            int halo=colorWithAlpha(base,opacity/3);
            int shadow=colorWithAlpha(0x151321,opacity*3/4);
            int len=2+Math.round(4*progress);
            for(int i=0;i<4;i++){
                boolean right=(i&1)!=0,bottom=i>=2;
                int cx=right?x+16:x-1, cy=bottom?y+16:y-1;
                int hx=right?cx+1-len:cx, vy=bottom?cy+1-len:cy;
                int ix=right?cx-1:cx+1,iy=bottom?cy-1:cy+1;
                g.fill(hx,iy,hx+len,iy+1,shadow);
                g.fill(ix,vy,ix+1,vy+len,halo);
                g.fill(hx,cy,hx+len,cy+1,edge);
                g.fill(cx,vy,cx+1,vy+len,edge);
                g.fill(cx,cy,cx+1,cy+1,colorWithAlpha(0xffffff,opacity));
            }
        }
        static ItemStack lastSample=ItemStack.EMPTY;
        static int tintRgb = -1, inkRgb = -1;
        static final Set<Integer> favorites = new HashSet<>();

        static final Set<String> pins=new HashSet<>();
        static String pinId(Slot slot,Minecraft mc){
            return (slot.container==mc.player.getInventory()?"p":"c")+slot.getContainerSlot();
        }
        static void quick(AbstractContainerMenu menu,int i,Minecraft mc){
            if(mc.player.containerMenu!=menu||!menu.getCarried().isEmpty())return;
            if(Extras.locked(menu.slots.get(i)))return;
            Extras.fly(menu,i);
            mc.gameMode.handleContainerInput(menu.containerId,i,0,ContainerInput.QUICK_MOVE,mc.player);
        }
        public static void closing(FlowEvent e){
            CompactButtons.close(e.getScreen());
            if(e.getScreen() instanceof AbstractContainerScreen<?> screen)Extras.capture(screen);
        }
        public static void typed(FlowEvent e){
            if(Extras.typing&&e.getScreen()==Extras.searchScreen){
                var c=e.getCharacterEvent();
                if(!Extras.history&&ChestSearch.field!=null)ChestSearch.field.charTyped(c);
                else if(c.isAllowedChatCharacter()&&Extras.query.length()<40){ChestPreview.page=0;Extras.query+=c.codepointAsString().toLowerCase(Locale.ROOT);}
                e.setCanceled(true);
            }
        }
        private static void sortKeyPressed(FlowEvent event) {
            if(event.getScreen() instanceof AbstractContainerScreen<?> open&&!(open.getFocused() instanceof net.minecraft.client.gui.components.EditBox)
                &&Extras.key(open,event.getKeyEvent())){event.setCanceled(true);return;}
            if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen) || !isSortableScreen(screen)
                    || screen.getFocused() instanceof net.minecraft.client.gui.components.EditBox) return;
            Minecraft mc=Minecraft.getInstance();
            var menu=screen.getMenu();
            if(mc.player==null || mc.gameMode==null || !menu.getCarried().isEmpty())return;
            KeyEvent key=event.getKeyEvent();
            if(sortKey.matches(key)){event.setCanceled(true);sortScreen(screen);return;}
            if(key.hasShiftDown()&&isSupportedContainer(screen)&&(deposit.matches(key)||withdraw.matches(key))){
                event.setCanceled(true);
                transferMatches(screen,deposit.matches(key),ItemStack.EMPTY);
                return;
            }
            Slot hovered=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getHoveredSlot();
            if(hovered==null)return;
            if(pin.matches(key)){
                String id=pinId(hovered,mc);
                if(!pins.remove(id))pins.add(id);
                saveConfig();event.setCanceled(true);return;
            }
            boolean send=deposit.matches(key);
            if(!isSupportedContainer(screen)||(!send&&!withdraw.matches(key))||!hovered.hasItem())return;
            event.setCanceled(true);
            ItemStack sample=hovered.getItem().copy();
            transferMatches(screen,send,sample);
        }

        private static final class Arrow {
            final boolean send;
            final String key;
            int fx=-1,fy=-1;
            Arrow(boolean send){this.send=send;key=send?"flow.up.":"flow.down.";}
            int x(AbstractContainerScreen<?> screen,int width){
                int base=sortButtonLeft(screen);
                if(fx<0)return base+(base>=32?-16:16)*(send?1:2);
                return Math.round(fx*(width-14)/10000f);
            }
            int y(AbstractContainerScreen<?> screen,int height){
                return fy<0?sortButtonTop(screen):Math.round(fy*(height-14)/10000f);
            }
            boolean hit(AbstractContainerScreen<?> screen,double mx,double my){
                var window=Minecraft.getInstance().getWindow();
                double dx=mx-x(screen,window.getGuiScaledWidth());
                double dy=my-y(screen,window.getGuiScaledHeight());
                return dx>=0&&dx<14&&dy>=0&&dy<14;
            }
            void read(Properties props){
                try{
                    fx=Math.clamp(Integer.parseInt(props.getProperty(key+"x","-1")),-1,10000);
                    fy=Math.clamp(Integer.parseInt(props.getProperty(key+"y","-1")),-1,10000);
                }catch(NumberFormatException ignored){fx=fy=-1;}
            }
            void write(Properties props){
                props.setProperty(key+"x",Integer.toString(fx));
                props.setProperty(key+"y",Integer.toString(fy));
            }
        }
        static final Arrow[] arrows={new Arrow(true),new Arrow(false)};
        static Arrow pressed;
        static AbstractContainerScreen<?> arrowScreen;
        static double pressX,pressY;
        static int startX,startY,oldFx,oldFy;
        static boolean movedArrow;
        static Arrow arrowAt(AbstractContainerScreen<?> screen,double x,double y){
            for(Arrow a:arrows)if(a.hit(screen,x,y))return a;
            return null;
        }
        static void moveArrow(double x,double y){
            if(!movedArrow&&Math.hypot(x-pressX,y-pressY)<3)return;
            movedArrow=true;
            var win=Minecraft.getInstance().getWindow();
            pressed.fx=Math.clamp((int)Math.round((startX+x-pressX)*10000/Math.max(1,win.getGuiScaledWidth()-14)),0,10000);
            pressed.fy=Math.clamp((int)Math.round((startY+y-pressY)*10000/Math.max(1,win.getGuiScaledHeight()-14)),0,10000);
        }
        static void finishArrow(){
            var win=Minecraft.getInstance().getWindow();
            int w=win.getGuiScaledWidth(),h=win.getGuiScaledHeight();
            int x=pressed.x(arrowScreen,w),y=pressed.y(arrowScreen,h);
            boolean overlap=Math.abs(x-sortButtonLeft(arrowScreen))<14&&Math.abs(y-sortButtonTop(arrowScreen))<14;
            for(Arrow other:arrows)if(other!=pressed&&Math.abs(x-other.x(arrowScreen,w))<14&&Math.abs(y-other.y(arrowScreen,h))<14)overlap=true;
            if(overlap){pressed.fx=oldFx;pressed.fy=oldFy;}
            else saveConfig();
        }

        static boolean sameKind(ItemStack a,ItemStack b){
            return !a.isEmpty()&&!b.isEmpty()&&ItemStack.isSameItemSameComponents(a,b);
        }
        static void transferMatches(AbstractContainerScreen<?> screen,boolean send,ItemStack sample){
            Minecraft mc=Minecraft.getInstance();
            var menu=screen.getMenu();
            if(mc.player==null||mc.gameMode==null||mc.player.containerMenu!=menu||
                !menu.getCarried().isEmpty()||!isSupportedContainer(screen))return;
            // Arrow clicks use the receiver's original contents. Key bindings supply a single sample.
            List<ItemStack> types=new ArrayList<>();
            List<Slot> receivers=new ArrayList<>();
            if(!sample.isEmpty())types.add(sample);
            for(Slot slot:menu.slots){
                if(!slot.isActive()||(slot.container==mc.player.getInventory())==send)continue;
                receivers.add(slot);
                if(sample.isEmpty()&&slot.hasItem()&&types.stream().noneMatch(t->sameKind(t,slot.getItem())))
                    types.add(slot.getItem().copy());
            }
            if(types.isEmpty())return;
            for(int i=0;i<menu.slots.size();i++){
                Slot slot=menu.slots.get(i);
                if((slot.container==mc.player.getInventory())!=send||!slot.isActive()||!slot.hasItem()||!slot.mayPickup(mc.player))continue;
                ItemStack stack=slot.getItem();
                if(types.stream().noneMatch(t->sameKind(t,stack)))continue;
                // A full stack of one type must not block partial stacks of other types.
                for(Slot dest:receivers){
                    if(!dest.mayPlace(stack))continue;
                    if(dest.hasItem()&&(!sameKind(stack,dest.getItem())||dest.getItem().getCount()>=dest.getMaxStackSize(stack)))continue;
                    quick(menu,i,mc);
                    if(!menu.getCarried().isEmpty()||mc.player.containerMenu!=menu)return;
                    break;
                }
            }
        }

        // Scratch counts contain no references to the menu, player or item components.
        private static int[] dragCounts=new int[0];
        private static void moveHoveredStack(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.gameMode == null) return;
            AbstractContainerMenu menu = screen.getMenu();
            for (int index = 0; index < menu.slots.size(); index++) {
                Slot slot = menu.slots.get(index);
                int x = ((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getLeftPos() + slot.x;
                int y = ((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getTopPos() + slot.y;
                if (mouseX < x || mouseX >= x + 16 || mouseY < y || mouseY >= y + 16) continue;
                if(!slot.isActive()||slot.isFake())continue;
                if (menu.getCarried().isEmpty() && draggedSlots.add(index) && slot.hasItem() && slot.mayPickup(mc.player)) {
                    int size=menu.slots.size();
                    if(dragCounts.length<size)dragCounts=new int[size];
                    for(int j=0;j<size;j++)dragCounts[j]=menu.slots.get(j).getItem().getCount();
                    quick(menu,index,mc);
                    if(mc.player.containerMenu!=menu||menu.slots.size()!=size)return;
                    for(int j=0;j<size;j++)
                        if(dragCounts[j]!=menu.slots.get(j).getItem().getCount())draggedSlots.add(j);
                }
                return;
            }
        }

        static void moveAlongDragPath(AbstractContainerScreen<?> screen, double fromX, double fromY,
                                              double toX, double toY) {
            if (!Double.isFinite(fromX) || !Double.isFinite(fromY)) {
                moveHoveredStack(screen, toX, toY);
                return;
            }
            double distance = Math.hypot(toX - fromX, toY - fromY);
            int steps = Math.max(1, (int) Math.ceil(distance / 4.0));
            for (int step = 1; step <= steps; step++) {
                double progress = (double) step / steps;
                moveHoveredStack(screen, fromX + (toX - fromX) * progress,
                        fromY + (toY - fromY) * progress);
            }
        }

        private static int slotIndexAt(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
            for (int i = 0; i < screen.getMenu().slots.size(); i++) {
                Slot slot = screen.getMenu().slots.get(i);
                int x = ((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getLeftPos() + slot.x;
                int y = ((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getTopPos() + slot.y;
                if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16 && slot.isActive()&&!slot.isFake()) return i;
            }
            return -1;
        }

        private static void collectAlongPath(AbstractContainerScreen<?> screen, double fromX, double fromY,
                                             double toX, double toY) {
            double distance = Math.hypot(toX - fromX, toY - fromY);
            int steps = Math.max(1, (int) Math.ceil(distance / 4.0));
            for (int step = 1; step <= steps; step++) {
                double progress = (double) step / steps;
                collectStackAt(screen, fromX + (toX - fromX) * progress,
                        fromY + (toY - fromY) * progress);
            }
        }

        private static void collectStackAt(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.gameMode == null) return;
            AbstractContainerMenu menu = screen.getMenu();
            int index = slotIndexAt(screen, mouseX, mouseY);
            if (index < 0 || !lmbCollectedSlots.add(index)) return;
            Slot slot = menu.slots.get(index);
            ItemStack carried = menu.getCarried();
            ItemStack target = slot.getItem();
            if (carried.isEmpty() || target.isEmpty() || !slot.mayPickup(mc.player) || !slot.mayPlace(carried)
                    || !ItemStack.isSameItemSameComponents(carried, target)
                    || carried.getCount() + target.getCount() > slot.getMaxStackSize(carried)) return;
            clickMenuSlot(menu, index, 0);
            clickMenuSlot(menu, index, 0);
        }

        private static void moveRmbAlongPath(AbstractContainerScreen<?> screen, double fromX, double fromY,
                                             double toX, double toY) {
            double distance = Math.hypot(toX - fromX, toY - fromY);
            int steps = Math.max(1, (int) Math.ceil(distance / 4.0));
            for (int step = 1; step <= steps; step++) {
                double progress = (double) step / steps;
                placeOneUnderMouse(screen, fromX + (toX - fromX) * progress,
                        fromY + (toY - fromY) * progress);
            }
        }

        private static void placeOneUnderMouse(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.gameMode == null) return;
            AbstractContainerMenu menu = screen.getMenu();
            int index = slotIndexAt(screen, mouseX, mouseY);
            if (index < 0 || !rmbPlacedSlots.add(index)) return;
            Slot slot = menu.slots.get(index);
            ItemStack carried = menu.getCarried();
            ItemStack target = slot.getItem();
            if (carried.isEmpty() || !slot.mayPlace(carried)) return;
            if (!target.isEmpty() && (!ItemStack.isSameItemSameComponents(carried, target)
                    || target.getCount() >= slot.getMaxStackSize(carried))) return;
            clickMenuSlot(menu, index, 1);
        }

        private static void clickMenuSlot(AbstractContainerMenu menu, int slotIndex, int button) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.gameMode == null) return;
            if(mc.player.containerMenu!=menu||!menu.slots.get(slotIndex).isActive())return;
            mc.gameMode.handleContainerInput(menu.containerId, slotIndex, button, ContainerInput.PICKUP, mc.player);
        }

        private static void containerScrolled(FlowEvent event) {
            if(event.getScreen() instanceof AbstractContainerScreen<?> container&&isSortableScreen(container)
                    &&event.getScrollDeltaY()!=0){
                double dx=event.getMouseX()-sortButtonLeft(container),dy=event.getMouseY()-sortButtonTop(container);
                if(CompactButtons.active(container) ? CompactButtons.hit(container,event.getMouseX(),event.getMouseY())==0 : dx>=0&&dx<14&&dy>=0&&dy<14){
                    event.setCanceled(true);
                    if(wheelScreen!=container||wheelLastSlot!=-2)wheelRemainder=0;
                    wheelScreen=container;wheelLastSlot=-2;
                    wheelRemainder+=event.getScrollDeltaY();
                    int steps=(int)wheelRemainder;
                    wheelRemainder-=steps;
                    if(steps!=0){order=Math.floorMod(order-steps,7);saveConfig();}
                    return;
                }
            }
            if (!mouseTweaksWheel || !(event.getScreen() instanceof AbstractContainerScreen<?> screen)
                    || !isSupportedContainer(screen) || event.getScrollDeltaY() == 0.0) return;
            int index = slotIndexAt(screen, event.getMouseX(), event.getMouseY());
            if (index < 0) return;
            event.setCanceled(true);
            int direction = event.getScrollDeltaY() < 0.0 ? -1 : 1;
            if (wheelScreen != screen || wheelLastSlot != index || wheelDirection != direction) wheelRemainder = 0.0;
            wheelScreen = screen;
            wheelLastSlot = index;
            wheelDirection = direction;
            wheelRemainder += event.getScrollDeltaY();
            int steps = (int) wheelRemainder;
            wheelRemainder -= steps;
            if (steps == 0) return;

            Slot hovered = screen.getMenu().slots.get(index);
            if (hovered.getItem().isEmpty() || !screen.getMenu().getCarried().isEmpty()) return;
            boolean pullIntoHovered = steps < 0;
            for (int i = 0; i < Math.abs(steps); i++) {
                if (!transferOneItem(screen, hovered, pullIntoHovered)) break;
            }
        }

        private static boolean transferOneItem(AbstractContainerScreen<?> screen, Slot hovered, boolean pullIntoHovered) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.gameMode == null || !mc.player.containerMenu.getCarried().isEmpty()) return false;
            AbstractContainerMenu menu = screen.getMenu();
            Inventory inventory = mc.player.getInventory();
            ItemStack reference = hovered.getItem().copy();
            if (reference.isEmpty()) return false;
            Slot source;
            Slot destination;
            if (pullIntoHovered) {
                source = findOppositeStack(menu, inventory, hovered, reference);
                destination = hovered;
                if (source == null || !destination.mayPlace(source.getItem())
                        || destination.getItem().getCount() >= destination.getMaxStackSize(source.getItem())) return false;
            } else {
                source = hovered;
                destination = findOppositeDestination(menu, inventory, hovered, reference);
                if (destination == null || !source.mayPickup(mc.player)) return false;
            }
            int sourceIndex = menu.slots.indexOf(source);
            int destinationIndex = menu.slots.indexOf(destination);
            if (sourceIndex < 0 || destinationIndex < 0) return false;
            clickMenuSlot(menu, sourceIndex, 0);
            if(menu.getCarried().isEmpty()||!ItemStack.isSameItemSameComponents(menu.getCarried(),reference))return false;
            clickMenuSlot(menu, destinationIndex, 1);
            if (!menu.getCarried().isEmpty()) clickMenuSlot(menu, sourceIndex, 0);
            return true;
        }

        private static Slot findOppositeStack(AbstractContainerMenu menu, Inventory inventory, Slot hovered, ItemStack reference) {
            boolean hoveredPlayerSide = hovered.container == inventory;
            for (Slot slot : menu.slots) {
                if (!slot.isActive()||slot.isFake()||(slot.container == inventory) == hoveredPlayerSide || !slot.hasItem() || !slot.mayPickup(Minecraft.getInstance().player)) continue;
                if (ItemStack.isSameItemSameComponents(reference, slot.getItem())) return slot;
            }
            return null;
        }

        private static Slot findOppositeDestination(AbstractContainerMenu menu, Inventory inventory, Slot hovered, ItemStack reference) {
            boolean hoveredPlayerSide = hovered.container == inventory;
            Slot firstEmpty = null;
            for (Slot slot : menu.slots) {
                if (!slot.isActive()||slot.isFake()||(slot.container == inventory) == hoveredPlayerSide || !slot.mayPlace(reference)) continue;
                ItemStack stack = slot.getItem();
                if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(reference, stack)
                        && stack.getCount() < slot.getMaxStackSize(reference)) return slot;
                if (firstEmpty == null && stack.isEmpty()) firstEmpty = slot;
            }
            return firstEmpty;
        }

        private static void renderContainerExtras(FlowEvent event) {
            if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            GuiGraphicsExtractor g = event.getGuiGraphics();
            // Foreground runs after slot rendering but before the carried stack and deferred tooltip.
            Slot target=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getHoveredSlot();
            ItemStack sample=target==null?ItemStack.EMPTY:target.getItem();
            long now=System.nanoTime();
            if(!ItemStack.isSameItemSameComponents(sample,lastSample)){
                lastSample=sample.copy(); hoverStart=now;
            }
            float progress=timing.elapsed((now-hoverStart)/1e6f,ramp);
            Extras.inventory(screen,g,progress);
            if(Extras.history)return;
            float pulse=timing.enabled&&highlightStyle==2&&!sample.isEmpty()?0.86f+0.14f*(float)Math.cos((now-hoverStart)/270000000.0*timing.rate/100):1;
            boolean showPins=!pins.isEmpty()&&isSortableScreen(screen);
            if(glow&&!sample.isEmpty()||showPins)for(Slot slot:screen.getMenu().slots){
                if(!slot.isActive())continue;
                int x=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getLeftPos()+slot.x,y=((ru.codex.inventoryfade.mixin.ContainerAccess)screen).flow$getTopPos()+slot.y;
                if(glow&&!sample.isEmpty()&&(strict?ItemStack.isSameItemSameComponents(sample,slot.getItem()):ItemStack.isSameItem(sample,slot.getItem())))
                    highlight(g,x,y,progress,pulse);
                if(showPins&&pins.contains(pinId(slot,mc)))g.fill(x,y,x+4,y+3,0xffffcc44);
            }
            if (!isSortableScreen(screen)) return;
            if(CompactButtons.active(screen)){
                CompactButtons.draw(screen,g,event.getMouseX(),event.getMouseY());
                return;
            }
            int bx = sortButtonLeft(screen);
            int by = sortButtonTop(screen);
            boolean overSort = event.getMouseX() >= bx && event.getMouseX() < bx + SORT_BUTTON_SIZE
                    && event.getMouseY() >= by && event.getMouseY() < by + SORT_BUTTON_SIZE;
            int accent = Themes.accent(hudColor(interfaceColorIndex));
            int icon=actionFrame(g,bx,by,accent,overSort||sortButtonScreen==screen);
            for(int row=0;row<3;row++){
                int len=reverse?4+row*2:8-row*2;
                g.fill(bx+3,by+3+3*row,bx+3+len,by+5+3*row,icon);
            }
            if(isSupportedContainer(screen)){
                Arrow hover=arrowAt(screen,event.getMouseX(),event.getMouseY());
                for(Arrow a:arrows){
                    int x=a.x(screen,g.guiWidth()),y=a.y(screen,g.guiHeight());
                    boolean active=a==pressed||pressed==null&&hover==a;
                    int c=actionFrame(g,x,y,accent,active);
                    int tip=y+(a.send?3:10),dir=a.send?1:-1;
                    g.fill(x+6,y+3,x+8,y+11,c);
                    for(int k=1;k<=3;k++){
                        int row=tip+k*dir;
                        g.fill(x+6-k,row,x+8-k,row+1,c);
                        g.fill(x+6+k,row,x+8+k,row+1,c);
                    }
                }
                if(hover!=null&&pressed==null){
                    actionHint(g,mc,hover.x(screen,g.guiWidth()),hover.y(screen,g.guiHeight()),
                            tr(hover.send?"up":"down"),shortcut(hover.send?deposit:withdraw),tr("move"));
                }
            }
            if(overSort&&pressed==null&&sortButtonScreen==null)
                actionHint(g,mc,bx,by,tr("sort")+" • "+tr("order"+order),
                        sortKey.getTranslatedKeyMessage().getString(),tr("wheelOrder"));
        }

        static String shortcut(KeyMapping key){return "Shift + "+key.getTranslatedKeyMessage().getString();}
        static int actionFrame(GuiGraphicsExtractor g,int x,int y,int accent,boolean active){
            return InventoryTools.control(g,x,y,14,14,active);
        }
        static void actionHint(GuiGraphicsExtractor g,Minecraft mc,int bx,int by,String title,String key,String hint){
            int w=Math.min(g.guiWidth(),Math.max(mc.font.width(title),Math.max(mc.font.width(key),mc.font.width(hint)))+10);
            int x=Math.clamp(bx-w/2,0,g.guiWidth()-w),y=by>=40?by-40:by+16;
            g.fill(x,y,x+w,y+38,0xfa13141b);
            g.text(mc.font,title,x+5,y+4,lighter(Themes.accent(hudColor(interfaceColorIndex))));
            g.text(mc.font,key,x+5,y+15,0xffffffff);
            g.text(mc.font,hint,x+5,y+26,0xffc9c9d5);
        }

        private static void appendInventoryTotal(FlowEvent event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            ItemStack target = event.getItemStack();
            if (target.isEmpty()) return;

            Inventory inventory = mc.player.getInventory();
            long total = countInInventory(inventory, target);
            event.getToolTip().add(Component.literal(tr("bagCount")+" "+total).withColor(0xb8dbff));
        }

        private static long countInInventory(Inventory inventory, ItemStack target) {
            long total = 0;
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(target, stack)) total += stack.getCount();
            }
            return total;
        }

        private static void hudEditorPressed(FlowEvent event) {
            if (!(event.getScreen() instanceof HudEditorScreen editor)||editor.page>=0||Designer.open) return;
            if (event.getButton() == InputConstants.MOUSE_BUTTON_LEFT && editor.beginDrag(event.getMouseX(), event.getMouseY())) {
                event.setCanceled(true);
            } else if (event.getButton() == InputConstants.MOUSE_BUTTON_RIGHT
                    && editor.toggleVisibilityAt(event.getMouseX(), event.getMouseY())) {
                event.setCanceled(true);
            }
        }

        private static void hudEditorDragged(FlowEvent event) {
            if(event.getScreen() instanceof HudEditorScreen ed&&Designer.open&&Designer.drag!=null){
                Designer.move(event.getMouseX(),event.getMouseY(),ed.width,ed.height);
                event.setCanceled(true);return;
            }
            if (!(event.getScreen() instanceof HudEditorScreen editor) || !editor.isDraggingElement()) return;
            if(editor.dragging!=null&&!editor.resizing)editor.moveTo(event.getMouseX(),event.getMouseY());
            else editor.dragBy(event.getDragX(), event.getDragY());
            event.setCanceled(true);
        }

        private static void hudEditorReleased(FlowEvent event) {
            if(event.getScreen() instanceof HudEditorScreen ed&&Designer.open&&Designer.drag!=null){
                if(event.getButton()!=InputConstants.MOUSE_BUTTON_LEFT)return;
                Designer.move(event.getMouseX(),event.getMouseY(),ed.width,ed.height);
                Designer.release(false);ed.setDragging(false);event.setCanceled(true);return;
            }
            if (!(event.getScreen() instanceof HudEditorScreen editor) || !editor.isDraggingElement()) return;
            if(event.getButton()!=InputConstants.MOUSE_BUTTON_LEFT)return;
            editor.moveTo(event.getMouseX(),event.getMouseY());
            editor.endDrag();
            event.setCanceled(true);
        }

        static void sortScreen(AbstractContainerScreen<?> screen) {
            if (screen instanceof InventoryScreen) sortPlayerInventory(screen);
            else if (isSupportedContainer(screen)) sortContainerContents(screen,0);
        }

        static void sortContainerContents(AbstractContainerScreen<?> screen,int layout) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.gameMode == null) return;
            AbstractContainerMenu menu = screen.getMenu();
            List<Integer> storage = new ArrayList<>();
            for (int i = 0; i < menu.slots.size(); i++) {
                Slot slot = menu.slots.get(i);
                if (slot.container != mc.player.getInventory()&&!slot.isFake()) storage.add(i);
            }
            Comparator<Integer> byStack = (a, b) -> compareStacks(menu.slots.get(a).getItem(), menu.slots.get(b).getItem());
            if(layout!=0) storage.sort(Comparator.comparingInt((Integer i)->layout==1?menu.slots.get(i).x:menu.slots.get(i).y)
                    .thenComparingInt(i->layout==1?menu.slots.get(i).y:menu.slots.get(i).x));
            sortSlots(menu, storage, byStack, mc);
        }

        private static void sortPlayerInventory(AbstractContainerScreen<?> screen) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.gameMode == null) return;
            AbstractContainerMenu menu = screen.getMenu();
            Inventory inventory = mc.player.getInventory();
            List<Integer> playerSlots = new ArrayList<>();
            for (int i = 0; i < menu.slots.size(); i++) {
                Slot slot = menu.slots.get(i);
                if (slot.container == inventory && slot.getContainerSlot() >= 0 && slot.getContainerSlot() < 36) {
                    playerSlots.add(i);
                }
            }
            Comparator<Integer> byStack = (a, b) -> compareStacks(menu.slots.get(a).getItem(), menu.slots.get(b).getItem());
            sortSlots(menu, playerSlots, byStack, mc);
        }

        private static void sortSlots(AbstractContainerMenu menu, List<Integer> indices, Comparator<Integer> comparator, Minecraft mc) {
            if(!menu.getCarried().isEmpty()||mc.player.containerMenu!=menu)return;
            indices.removeIf(i->{
                Slot slot=menu.slots.get(i);
                return !slot.isActive()||pins.contains(pinId(slot,mc))||
                    excludeBar&&slot.container==mc.player.getInventory()&&slot.getContainerSlot()<9;
            });
            for(int i=0;i<indices.size();i++){
                int dest=indices.get(i);
                Slot a=menu.slots.get(dest);
                for(int j=i+1;j<indices.size()&&a.hasItem()&&a.getItem().getCount()<a.getMaxStackSize(a.getItem());j++){
                    int src=indices.get(j);
                    Slot b=menu.slots.get(src);
                    if(!ItemStack.isSameItemSameComponents(a.getItem(),b.getItem())||!b.mayPickup(mc.player)||!a.mayPlace(b.getItem()))continue;
                    clickSlot(menu,src,mc);
                    if(menu.getCarried().isEmpty())return;
                    clickSlot(menu,dest,mc);
                    if(!menu.getCarried().isEmpty())clickSlot(menu,src,mc);
                    if(!menu.getCarried().isEmpty())return;
                }
            }
            // Sort references once, before the first swap mutates the live menu.
            List<Integer> planned=new ArrayList<>(indices);
            planned.sort(comparator);
            int[] location=new int[menu.slots.size()],origin=new int[menu.slots.size()];
            for(int index:indices)location[index]=origin[index]=index;
            for(int i=0;i<indices.size();i++){
                if(mc.player.containerMenu!=menu||!menu.getCarried().isEmpty())return;
                int dest=indices.get(i),src=location[planned.get(i)];
                if(src==dest)continue;
                Slot a=menu.slots.get(dest),b=menu.slots.get(src);
                if(!b.hasItem())break;
                if(!ItemStack.matches(a.getItem(),b.getItem())){
                    ItemStack before=a.getItem().copy(),incoming=b.getItem().copy();
                    swapSlots(menu,dest,src,mc);
                    if(!menu.getCarried().isEmpty()||!ItemStack.matches(incoming,a.getItem())
                            ||!ItemStack.matches(before,b.getItem()))return;
                }
                int displaced=origin[dest];
                origin[dest]=origin[src];origin[src]=displaced;
                location[displaced]=src;location[origin[dest]]=dest;
            }
        }

        private static int compareStacks(ItemStack a, ItemStack b) {
            if (a.isEmpty()) return b.isEmpty() ? 0 : 1;
            if (b.isEmpty()) return -1;
            if(reverse){ItemStack tmp=a;a=b;b=tmp;}
            var ia=BuiltInRegistries.ITEM.getKey(a.getItem());
            var ib=BuiltInRegistries.ITEM.getKey(b.getItem());
            int primary=switch(order){
                case 1 -> Integer.compare(b.getCount(),a.getCount());
                case 2 -> category(a).compareTo(category(b));
                case 3 -> ia.toString().compareTo(ib.toString());
                case 4 -> Integer.compare(b.getMaxDamage()-b.getDamageValue(),a.getMaxDamage()-a.getDamageValue());
                case 5 -> b.getRarity().compareTo(a.getRarity());
                case 6 -> ia.getNamespace().compareTo(ib.getNamespace());
                default -> 0;
            };
            if(primary!=0)return primary;
            int name = a.getHoverName().getString().toLowerCase(Locale.ROOT)
                    .compareTo(b.getHoverName().getString().toLowerCase(Locale.ROOT));
            if (name != 0) return name;
            int item = BuiltInRegistries.ITEM.getKey(a.getItem()).toString()
                    .compareTo(BuiltInRegistries.ITEM.getKey(b.getItem()).toString());
            if (item != 0) return item;
            return Integer.compare(b.getCount(), a.getCount());
        }

        static String category(ItemStack a){
            if(a.getItem() instanceof net.minecraft.world.item.BlockItem)return "block";
            if(a.has(net.minecraft.core.component.DataComponents.FOOD))return "food";
            if(a.has(net.minecraft.core.component.DataComponents.EQUIPPABLE))return "gear";
            return a.isDamageableItem()?"tool":"misc";
        }

        private static void swapSlots(AbstractContainerMenu menu, int first, int second, Minecraft mc) {
            Slot a = menu.slots.get(first), b = menu.slots.get(second);
            if (!a.mayPickup(mc.player) || !b.mayPickup(mc.player)) return;
            ItemStack firstStack = a.getItem(), secondStack = b.getItem();
            if (!firstStack.isEmpty() && (!b.mayPlace(firstStack)||b.getMaxStackSize(firstStack)<firstStack.getCount())) return;
            if (!secondStack.isEmpty() && (!a.mayPlace(secondStack)||a.getMaxStackSize(secondStack)<secondStack.getCount())) return;
            // Consolidation leaves at most one partial stack per component set.
            // Pick up the full stack first so the remainder goes back to its slot.
            boolean same=ItemStack.isSameItemSameComponents(firstStack,secondStack);
            if(firstStack.isEmpty() || same && firstStack.getCount()<secondStack.getCount()){
                int tmp=first;first=second;second=tmp;
            }
            clickSlot(menu,first,mc);
            if(menu.getCarried().isEmpty())return;
            clickSlot(menu,second,mc);
            if(!menu.getCarried().isEmpty())clickSlot(menu,first,mc);
        }

        private static void clickSlot(AbstractContainerMenu menu, int index, Minecraft mc) {
            if(mc.player.containerMenu!=menu||!menu.slots.get(index).isActive())return;
            mc.gameMode.handleContainerInput(menu.containerId, index, 0, ContainerInput.PICKUP, mc.player);
        }

        private static void renderDurabilityBar(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.gui.hud.isHidden() || !isVisible(Part.DURABILITY)) return;

            ItemStack held = mc.player.getMainHandItem();
            if (held.isEmpty() || !held.isDamageableItem()) return;

            int maximum = held.getMaxDamage();
            if (maximum <= 0) return;
            int remaining = Math.max(0, maximum - held.getDamageValue());
            float ratio = (float) remaining / maximum;

            float fit = autoScaleFactor(graphics.guiWidth(), graphics.guiHeight());

            int width = 182;
            int height = 5;
            int leftEdge = Math.round((graphics.guiWidth() - width) / 2.0f + durabilityX * fit);
            int barY = Math.round(graphics.guiHeight() - 43 + durabilityY * fit);
            int fillWidth = Math.round(width * ratio);

            float previousOpacity = pushHudOpacity(Part.DURABILITY);
            graphics.pose().pushMatrix();
            graphics.pose().translate(leftEdge + anchorShiftX(Part.DURABILITY, graphics.guiWidth(), hudWidth(Part.DURABILITY, graphics.guiWidth(), graphics.guiHeight())),
                    barY + anchorShiftY(Part.DURABILITY, graphics.guiHeight(), hudHeight(Part.DURABILITY, graphics.guiWidth(), graphics.guiHeight())));
            graphics.pose().scale(durabilityScaleX * fit, durabilityScaleY * fit);
            graphics.fill(0, 0, width, height, 0xAA1A120B);
            if (fillWidth > 0) {
                graphics.fill(0, 0, fillWidth, height, hudColor(durabilityColorIndex));
                graphics.fill(0, 0, fillWidth, 1, lighter(hudColor(durabilityColorIndex)));
            }

            String durabilityText = remaining + " / " + maximum;
            graphics.centeredText(mc.font, durabilityText, width / 2, -11, 0xFFFFFFFF);
            graphics.pose().popMatrix();
            restoreHudOpacity(previousOpacity);
        }

        private static void renderHeldItem(GuiGraphicsExtractor graphics, DeltaTracker delta) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.gui.hud.isHidden() || !isVisible(Part.ITEM)) return;
            ItemStack stack = mc.player.getMainHandItem();
            if (stack.isEmpty()) return;
            float fit = autoScaleFactor(graphics.guiWidth(), graphics.guiHeight());
            int x = Math.round(graphics.guiWidth() / 2.0f + itemX * fit);
            int y = Math.round(graphics.guiHeight() - 22 + itemY * fit);
            float previousOpacity = pushHudOpacity(Part.ITEM);
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + anchorShiftX(Part.ITEM, graphics.guiWidth(), hudWidth(Part.ITEM, graphics.guiWidth(), graphics.guiHeight())),
                    y + anchorShiftY(Part.ITEM, graphics.guiHeight(), hudHeight(Part.ITEM, graphics.guiWidth(), graphics.guiHeight())));
            graphics.pose().scale(itemScaleX * fit, itemScaleY * fit);
            graphics.item(stack, 0, 0);
            long total = countInInventory(mc.player.getInventory(), stack);
            if (total > 1) {
                ItemStack countDisplay = stack.copy();
                countDisplay.setCount((int) Math.min(Integer.MAX_VALUE, total));
                graphics.itemDecorations(mc.font, countDisplay, 0, 0);
            }
            graphics.pose().popMatrix();
            restoreHudOpacity(previousOpacity);
        }

        static int mode=1, speed=220, nx=8, ny=170, size=100, alpha=100, duration=4, ink;
        static boolean notices=true, background=true, totals=true;
        static ItemStack picked=ItemStack.EMPTY;
        static ItemStack previewStack=ItemStack.EMPTY;
        static long pickupTotal;
        static int totalTick=-1;
        static int amount;
        static long born, renewed;
        static float fade;
        static long fadeFrame;


        public static void pickup(ItemStack stack,int count){
            if(!notices||count<=0||stack.isEmpty())return;
            long now=System.currentTimeMillis();
            if(now-renewed>=duration*1000 || !ItemStack.isSameItemSameComponents(stack,picked)){
                amount=0;born=now;picked=stack.copy();
            }
            totalTick=-1;amount+=count;
            renewed=now;
            markActivity();
        }

        static void notice(GuiGraphicsExtractor g,boolean preview){
            Minecraft mc=Minecraft.getInstance();
            long now=System.currentTimeMillis(), left=duration*1000-(now-renewed);
            if(mc.player==null||!notices||!preview&&(left<=0||picked.isEmpty()||mc.gui.hud.isHidden()||mc.gui.screen() instanceof HudEditorScreen))return;
            if(preview&&previewStack.isEmpty())previewStack=new ItemStack(net.minecraft.world.item.Items.COBBLESTONE);
            ItemStack stack=preview?previewStack:picked;
            if(totals&&!preview&&totalTick!=mc.player.tickCount){
                totalTick=mc.player.tickCount;
                pickupTotal=countInInventory(mc.player.getInventory(),stack);
            }
            String tail=" ×"+(preview?32:amount)+(totals?" ("+(preview?448:pickupTotal)+")":"");
            float scale=size/100f;
            String label=mc.font.plainSubstrByWidth(stack.getHoverName().getString(),Math.max(1,(int)(g.guiWidth()/scale)-30-mc.font.width(tail)))+tail;
            int w=mc.font.width(label)+28;
            int x=Math.min(nx,Math.max(0,g.guiWidth()-(int)(w*scale)));
            int y=Math.min(ny,Math.max(0,g.guiHeight()-(int)(22*scale)));
            if(preview){previewX=x;previewY=y;previewW=(int)(w*scale);}
            float old=activeHudOpacity.get();
            activeHudOpacity.set(old*alpha/100f*(preview?1:timing.notice(now-born,left,duration*1000)));
            g.pose().pushMatrix();
            try{
                g.pose().translate(x,y);g.pose().scale(scale,scale);
                if(background)g.fill(0,0,w,22,0xb0181820);
                g.item(stack,3,3);
                g.text(mc.font,label,23,7,inkRgb < 0 ? hudColor(ink) : 0xff000000 | inkRgb);
            }finally{g.pose().popMatrix();restoreHudOpacity(old);}
        }
        static int previewX,previewY,previewW;

        static boolean restock=true,groupStacks=true,motion=true;
        static int slotMillis=200,dragMillis=35;
        public static int motionMillis(){return motion?timing.ms(slotMillis):0;}
        public static int dragSmoothing(){return motion?timing.ms(dragMillis):0;}

        static final class BarIcon {
            ItemStack stack;
            int slot,amount;
            float from,target,initialScale,goal;
            long start;
            boolean used;
            BarIcon(ItemStack stack,int slot){
                this.stack=stack.copy();
                this.slot=slot;
            }
            float progress(long now){
                return timing.elapsed((now-start)/1e6f,goal==0?timing.remove:speed);
            }
            float position(long now){return from+(target-from)*progress(now);}
            float scale(long now){return initialScale+(goal-initialScale)*progress(now);}
            void aim(float next,float size,long now){
                if(start==0)from=target=next;
                if(target==next&&goal==size)return;
                from=position(now);initialScale=scale(now);
                target=next;goal=size;start=now;
            }
        }
        static final List<BarIcon> icons=new ArrayList<>();
        static final List<BarIcon> visibleIcons=new ArrayList<>();
        static BarIcon selectedIcon;
        static long barTick=-1;
        static Object barOwner;

        static void layoutBar(Inventory inv,long now){
            icons.removeIf(icon->icon.goal==0&&icon.scale(now)<=0);
            for(BarIcon icon:icons)icon.used=false;
            visibleIcons.clear();
            selectedIcon=null;
            for(int i=0;i<9;i++){
                ItemStack stack=inv.getItem(i);
                if(stack.isEmpty())continue;
                BarIcon current=null;
                if(groupStacks)for(BarIcon icon:visibleIcons)if(sameKind(stack,icon.stack)){current=icon;break;}
                if(current==null){
                    for(BarIcon icon:icons){
                        if(icon.used||!sameKind(stack,icon.stack))continue;
                        current=icon;
                        if(icon.slot==i)break;
                    }
                    if(current==null){current=new BarIcon(stack,i);icons.add(current);}
                    current.slot=i;current.used=true;current.amount=stack.getCount();
                    current.stack.setCount(stack.getCount());
                    if(groupStacks){
                        current.amount=0;
                        for(int n=0;n<36;n++){
                            ItemStack other=inv.getItem(n);
                            if(sameKind(stack,other))current.amount+=other.getCount();
                        }
                    }
                    visibleIcons.add(current);
                }
                if(i==inv.getSelectedSlot())selectedIcon=current;
            }
            for(int i=0;i<visibleIcons.size();i++)visibleIcons.get(i).aim((2*i+1-visibleIcons.size())*10,1,now);
            for(BarIcon icon:icons)if(!icon.used)icon.aim(icon.target,0,now);
        }

        static void drawIcon(GuiGraphicsExtractor g,Minecraft mc,ItemStack stack,int count,float pos,float k,boolean selected,int slot){
            if(k<=0.01f)return;
            g.pose().pushMatrix();
            g.pose().translate(hotbarVertical?0:pos,hotbarVertical?pos:0);
            g.pose().scale(k,k);
            BarStyle.cell(g,-10,-10,slot,selected,selected?Themes.accent(hudColor(interfaceColorIndex)):0x99888888,0xe0181818);
            if(stack.isEmpty()){g.pose().popMatrix();return;}
            g.item(stack,-8,-8);
            String label=count>1||mode==2&&groupStacks&&stack.getMaxStackSize()>1?Integer.toString(count):null;
            if(label!=null&&mc.font.width(label)>18){
                g.itemDecorations(mc.font,stack,-8,-8,"");
                float factor=18f/mc.font.width(label);
                g.pose().translate(9,9);
                g.pose().scale(factor,factor);
                g.text(mc.font,label,-mc.font.width(label),-9,0xffffffff);
            }else g.itemDecorations(mc.font,stack,-8,-8,label);
            g.pose().popMatrix();
        }

        static void compact(GuiGraphicsExtractor g,Minecraft mc){
            long now=System.nanoTime();
            var inv=mc.player.getInventory();
            if(barOwner!=inv){icons.clear();barTick=-1;barOwner=inv;}
            if(barTick!=mc.player.tickCount){
                layoutBar(inv,now);
                barTick=mc.player.tickCount;
            }
            if(dock.enabled){renderDock(g,mc,now,true);return;}
            float total=0;
            for(BarIcon icon:icons)total=Math.max(total,2*(Math.abs(icon.position(now))+10)*icon.scale(now));
            float fit=autoScaleFactor(g.guiWidth(),g.guiHeight());
            boolean left=mc.player.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT;

            g.pose().pushMatrix();
            float old=pushHudOpacity(Part.HOTBAR);
            try{
                g.pose().translate(g.guiWidth()/2f+xOffset*fit+anchorShiftX(Part.HOTBAR,g.guiWidth(),hudWidth(Part.HOTBAR,g.guiWidth(),g.guiHeight())),
                    (hotbarVertical?g.guiHeight()/2f:g.guiHeight()-11f)+yOffset*fit+anchorShiftY(Part.HOTBAR,g.guiHeight(),hudHeight(Part.HOTBAR,g.guiWidth(),g.guiHeight())));
                g.pose().scale(hotbarScaleX*fit,hotbarScaleY*fit);
                for(BarIcon icon:icons)if(icon!=selectedIcon)
                    drawIcon(g,mc,icon.stack,icon.amount,icon.position(now),icon.scale(now),false,icon.slot);
                if(selectedIcon!=null)drawIcon(g,mc,selectedIcon.stack,selectedIcon.amount,
                        selectedIcon.position(now),selectedIcon.scale(now),true,inv.getSelectedSlot());
                ItemStack off=mc.player.getOffhandItem();
                if(!off.isEmpty())drawIcon(g,mc,off,off.getCount(),(left?-1:1)*(total/2+14),1,false,-1);
                float strength=mc.player.getAttackStrengthScale(0);
                if(total>0&&strength<1&&mc.options.attackIndicator().get()==net.minecraft.client.AttackIndicatorStatus.HOTBAR){
                    int pos=(left?1:-1)*(int)(total/2+12);
                    int x=hotbarVertical?0:pos,y=hotbarVertical?pos:0;
                    g.fill(x-3,y-9,x+3,y+9,0xbb111111);
                    g.fill(x-2,y+9-(int)(18*strength),x+2,y+9,0xffffffff);
                }
            }finally{restoreHudOpacity(old);g.pose().popMatrix();}
        }

        static void clearDynamic(){
            dock.reset();
            barOwner=null;barTick=-1;selectedIcon=null;icons.clear();visibleIcons.clear();
            for(Refill request:refills)request.clear();
        }

        // Only arm on a use action. Moving stacks in a menu or pressing Q never arms a refill.
        private static final class Refill {
            ItemStack sample=ItemStack.EMPTY;
            Inventory owner;
            int target,expires;
            void clear(){sample=ItemStack.EMPTY;owner=null;}
            void arm(Minecraft mc,net.minecraft.world.InteractionHand hand){
                var player=mc.player;
                ItemStack item=player.getItemInHand(hand);
                if(item.isEmpty()||item.getCount()!=1)return;
                owner=player.getInventory();
                target=hand==net.minecraft.world.InteractionHand.MAIN_HAND?owner.getSelectedSlot():40;
                if(!sameKind(item,sample))sample=item.copy();
                expires=player.tickCount+8;
            }
            void update(Minecraft mc){
                if(owner==null)return;
                var player=mc.player;
                var menu=player.inventoryMenu;
                if(owner!=player.getInventory()||player.tickCount>expires||target!=40&&owner.getSelectedSlot()!=target
                        ||player.containerMenu!=menu||!menu.getCarried().isEmpty()){clear();return;}
                ItemStack current=owner.getItem(target);
                if(!current.isEmpty()){
                    if(!sameKind(sample,current))clear();
                    return;
                }
                // Prefer reserve inventory, then another hotbar stack. Never touch armor.
                for(int n=0;n<36;n++){
                    int index=(n+9)%36;
                    if(index==target||!sameKind(sample,owner.getItem(index)))continue;
                    for(Slot source:menu.slots){
                        if(source.container!=owner||source.getContainerSlot()!=index||!source.isActive()||!source.mayPickup(player))continue;
                        mc.gameMode.handleContainerInput(menu.containerId,source.index,target,ContainerInput.SWAP,player);
                        clear();return;
                    }
                }
                clear();
            }
        }
        static final Refill[] refills={new Refill(),new Refill()};
        static boolean canRefill(Minecraft mc){
            return restock&&mc.player!=null&&mc.gameMode!=null&&mc.gui.screen()==null
                &&mc.player.isAlive()&&!mc.player.isSpectator()&&!mc.player.getAbilities().instabuild
                &&!mc.options.keyDrop.isDown()&&!mc.options.keySwapOffhand.isDown();
        }
        public static void armUse(FlowEvent event){
            Minecraft mc=Minecraft.getInstance();
            if(mc.player!=null&&(event.isAttack()||event.isUseItem())&&Extras.worn(event.isAttack()?mc.player.getMainHandItem():mc.player.getItemInHand(event.getHand()))){
                event.setCanceled(true);return;
            }
            if(event.isUseItem()&&canRefill(mc))refills[event.getHand().ordinal()].arm(mc,event.getHand());
        }

        private static int slideOffset(Minecraft mc, int screenWidth) {
            int hotbarCenterX = screenWidth / 2 + xOffset;
            int direction = hotbarCenterX >= screenWidth / 2 ? 1 : -1;
            return Math.round(48 * direction * idleProgress(mc));
        }

        private static float visibleFactor(Minecraft mc) { return 1.0f - idleProgress(mc); }

        private static HudElement wrapExperienceLayer(HudElement layer) {
            return wrapExperienceLayer(layer, ExperiencePart.BAR);
        }

        private enum ExperiencePart { BACKGROUND, LEVEL, BAR }

        private static HudElement wrapExperienceLayer(HudElement layer, ExperiencePart part) {
            return (graphics, delta) -> {
                Minecraft mc = Minecraft.getInstance();
                if (!isVisible(Part.XP)) return;
                float previousOpacity = pushHudOpacity(Part.XP);
                try {
                if (xpVertical) {
                    if (part == ExperiencePart.LEVEL) renderVerticalExperienceLevel(graphics, mc);
                    else if (part == ExperiencePart.BAR) renderVerticalExperienceBar(graphics, mc);
                    return;
                }
                float fit = autoScaleFactor(graphics.guiWidth(), graphics.guiHeight());
                float centerX = graphics.guiWidth() / 2.0f;
                float centerY = graphics.guiHeight() - 32.0f;
                graphics.pose().pushMatrix();
                graphics.pose().translate(centerX + xpX * fit + anchorShiftX(Part.XP, graphics.guiWidth(), hudWidth(Part.XP, graphics.guiWidth(), graphics.guiHeight())),
                        centerY + xpY * fit + anchorShiftY(Part.XP, graphics.guiHeight(), hudHeight(Part.XP, graphics.guiWidth(), graphics.guiHeight())));
                graphics.pose().scale(xpScaleX * fit, xpScaleY * fit);
                graphics.pose().translate(-centerX, -centerY);
                layer.extractRenderState(graphics, delta);
                graphics.pose().popMatrix();
                } finally { restoreHudOpacity(previousOpacity); }
            };
        }

        private static void renderVerticalExperienceLevel(GuiGraphicsExtractor graphics, Minecraft mc) {
            if (mc.player == null || mc.gameMode == null || !mc.gameMode.hasExperience() || mc.player.experienceLevel <= 0) return;
            float fit = autoScaleFactor(graphics.guiWidth(), graphics.guiHeight());
            float centerX = graphics.guiWidth() / 2.0f + xpX * fit
                    + anchorShiftX(Part.XP, graphics.guiWidth(), hudWidth(Part.XP, graphics.guiWidth(), graphics.guiHeight()));
            float bottomY = graphics.guiHeight() - 32.0f + xpY * fit
                    + anchorShiftY(Part.XP, graphics.guiHeight(), hudHeight(Part.XP, graphics.guiWidth(), graphics.guiHeight()));
            graphics.pose().pushMatrix();
            graphics.pose().translate(centerX, bottomY);
            graphics.pose().scale(xpScaleX * fit, xpScaleY * fit);
            graphics.pose().translate(-20, -182);
            graphics.centeredText(mc.font, Integer.toString(mc.player.experienceLevel), 20, 7, hudColor(xpColorIndex));
            graphics.pose().popMatrix();
        }

        private static void renderVerticalExperienceBar(GuiGraphicsExtractor graphics, Minecraft mc) {
            if (mc.player == null || mc.gameMode == null || !mc.gameMode.hasExperience()) return;
            float fit = autoScaleFactor(graphics.guiWidth(), graphics.guiHeight());
            float centerX = graphics.guiWidth() / 2.0f + xpX * fit
                    + anchorShiftX(Part.XP, graphics.guiWidth(), hudWidth(Part.XP, graphics.guiWidth(), graphics.guiHeight()));
            float bottomY = graphics.guiHeight() - 32.0f + xpY * fit
                    + anchorShiftY(Part.XP, graphics.guiHeight(), hudHeight(Part.XP, graphics.guiWidth(), graphics.guiHeight()));
            graphics.pose().pushMatrix();
            graphics.pose().translate(centerX, bottomY);
            graphics.pose().scale(xpScaleX * fit, xpScaleY * fit);
            graphics.pose().translate(-20, -182);
            graphics.fill(17, 20, 23, 182, 0xFF151515);
            int fillHeight = Math.round(162 * mc.player.experienceProgress);
            if (fillHeight > 0) graphics.fill(17, 182 - fillHeight, 23, 182, hudColor(xpColorIndex));
            graphics.pose().popMatrix();
        }

        private static boolean editingMeters(){
            return Minecraft.getInstance().gui.screen() instanceof HudEditorScreen ed&&ed.page<0&&!ed.previewOnly&&!Designer.open;
        }
        // NeoForge advances the left/right stacks in layer order. Map the actual
        // vanilla baseline to the same rounded rectangle used for editor hits.
        static int meterBaseline(Part part,int height,int left,int right){
            return height-(part==Part.FOOD?right:left);
        }
        private static void drawHorizontalMeter(Part part,HudElement layer,GuiGraphicsExtractor g,DeltaTracker delta){
            var hud=Minecraft.getInstance().gui.hud;
            int w=g.guiWidth(),h=g.guiHeight();
            var box=HudEditorScreen.geometry(part,w,h);
            int sourceX=w/2+(part==Part.FOOD?10:-91);
            int sourceY=h-39;
            if(part==Part.ARMOR){
                var p=Minecraft.getInstance().player;
                int rows=(int)Math.ceil((Math.max(p.getHealth(),p.getMaxHealth())+p.getAbsorptionAmount())/20.0);
                sourceY-=10+Math.max(3,12-rows)*(rows-1);
            }
            g.pose().pushMatrix();
            try{
                g.pose().translate(box.x,box.y);
                g.pose().scale(box.scaleX,box.scaleY);
                g.pose().translate(-sourceX,-sourceY);
                layer.extractRenderState(g,delta);
            }finally{g.pose().popMatrix();}
        }

        private static HudElement wrapHealthLayer(HudElement layer) {
            return (graphics, delta) -> {
                if (editingMeters()||!isVisible(Part.HEALTH)) return;
                float previousOpacity = pushHudOpacity(Part.HEALTH);
                try {
                    MeterColors.begin(Part.HEALTH,Minecraft.getInstance().player);
                    if (healthVertical) renderVerticalHealth(graphics);
                    else drawHorizontalMeter(Part.HEALTH,layer,graphics,delta);
                } finally { MeterColors.end(); restoreHudOpacity(previousOpacity); }
            };
        }

        private static HudElement wrapArmorLayer(HudElement layer) {
            return (graphics, delta) -> {
                if (editingMeters()||!isVisible(Part.ARMOR)) return;
                float previousOpacity = pushHudOpacity(Part.ARMOR);
                try {
                    MeterColors.begin(Part.ARMOR,Minecraft.getInstance().player);
                    if (armorVertical) renderVerticalArmor(graphics);
                    else drawHorizontalMeter(Part.ARMOR,layer,graphics,delta);
                } finally { MeterColors.end(); restoreHudOpacity(previousOpacity); }
            };
        }

        private static HudElement wrapFoodLayer(HudElement layer) {
            return (graphics, delta) -> {
                if (editingMeters()||!isVisible(Part.FOOD)) return;
                float previousOpacity = pushHudOpacity(Part.FOOD);
                try {
                    MeterColors.begin(Part.FOOD,Minecraft.getInstance().player);
                    if (foodVertical) renderVerticalFood(graphics);
                    else drawHorizontalMeter(Part.FOOD,layer,graphics,delta);
                } finally { MeterColors.end(); restoreHudOpacity(previousOpacity); }
            };
        }

        private static void renderVerticalHealth(GuiGraphicsExtractor graphics) {
            Minecraft mc = Minecraft.getInstance();
            Player player = mc.player;
            if (player == null) return;
            float fit = autoScaleFactor(graphics.guiWidth(), graphics.guiHeight());
            float anchorX = graphics.guiWidth() / 2.0f - 91 + healthX * fit
                    + anchorShiftX(Part.HEALTH, graphics.guiWidth(), hudWidth(Part.HEALTH, graphics.guiWidth(), graphics.guiHeight()));
            float anchorY = graphics.guiHeight() - 39 + healthY * fit
                    + anchorShiftY(Part.HEALTH, graphics.guiHeight(), hudHeight(Part.HEALTH, graphics.guiWidth(), graphics.guiHeight()));
            double maxHealth = Math.max(player.getMaxHealth(), player.getHealth());
            int healthHearts = Math.max(1, (int) Math.ceil(maxHealth / 2.0));
            int healthValue = (int) Math.ceil(player.getHealth());
            int absorptionValue = (int) Math.ceil(player.getAbsorptionAmount());
            int absorptionHearts = (int) Math.ceil(absorptionValue / 2.0);
            boolean hardcore = player.level().getLevelData().isHardcore();
            HeartIcon type = player.hasEffect(MobEffects.POISON) ? HeartIcon.POISIONED
                    : player.hasEffect(MobEffects.WITHER) ? HeartIcon.WITHERED
                    : player.isFullyFrozen() ? HeartIcon.FROZEN : HeartIcon.NORMAL;
            HeartIcon absorptionType = type == HeartIcon.WITHERED ? type : HeartIcon.ABSORBING;

            graphics.pose().pushMatrix();
            graphics.pose().translate(anchorX, anchorY);
            graphics.pose().scale(healthScaleX * fit, healthScaleY * fit);
            for (int i = 0; i < healthHearts + absorptionHearts; i++) {
                int y = -(i + 1) * 10;
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HeartIcon.CONTAINER.getSprite(hardcore, false, false), 0, y, 9, 9);
                if (i < healthHearts) {
                    if (i * 2 < healthValue) {
                        boolean half = i * 2 + 1 == healthValue;
                        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, type.getSprite(hardcore, half, false), 0, y, 9, 9);
                    }
                } else {
                    int absorptionHalf = i * 2 - healthHearts * 2;
                    if (absorptionHalf < absorptionValue) {
                        boolean half = absorptionHalf + 1 == absorptionValue;
                        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, absorptionType.getSprite(hardcore, half, false), 0, y, 9, 9);
                    }
                }
            }
            graphics.pose().popMatrix();
        }

        private static void renderVerticalArmor(GuiGraphicsExtractor graphics) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.player.getArmorValue() <= 0) return;
            float fit = autoScaleFactor(graphics.guiWidth(), graphics.guiHeight());
            float anchorX = graphics.guiWidth() / 2.0f - 74 + armorX * fit
                    + anchorShiftX(Part.ARMOR, graphics.guiWidth(), hudWidth(Part.ARMOR, graphics.guiWidth(), graphics.guiHeight()));
            float anchorY = graphics.guiHeight() - 49 + armorY * fit
                    + anchorShiftY(Part.ARMOR, graphics.guiHeight(), hudHeight(Part.ARMOR, graphics.guiWidth(), graphics.guiHeight()));
            int armor = mc.player.getArmorValue();
            graphics.pose().pushMatrix();
            graphics.pose().translate(anchorX, anchorY);
            graphics.pose().scale(armorScaleX * fit, armorScaleY * fit);
            for (int i = 0; i < 10; i++) {
                int y = -(i + 1) * 10;
                Identifier sprite = i * 2 + 1 < armor ? ARMOR_FULL_SPRITE
                        : i * 2 + 1 == armor ? ARMOR_HALF_SPRITE : ARMOR_EMPTY_SPRITE;
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, 0, y, 9, 9);
            }
            graphics.pose().popMatrix();
        }

        private static void renderVerticalFood(GuiGraphicsExtractor graphics) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            float fit = autoScaleFactor(graphics.guiWidth(), graphics.guiHeight());
            float anchorX = graphics.guiWidth() / 2.0f + 25 + foodX * fit
                    + anchorShiftX(Part.FOOD, graphics.guiWidth(), hudWidth(Part.FOOD, graphics.guiWidth(), graphics.guiHeight()));
            float anchorY = graphics.guiHeight() - 39 + foodY * fit
                    + anchorShiftY(Part.FOOD, graphics.guiHeight(), hudHeight(Part.FOOD, graphics.guiWidth(), graphics.guiHeight()));
            int food = mc.player.getFoodData().getFoodLevel();
            boolean hungry = mc.player.hasEffect(MobEffects.HUNGER);
            Identifier empty = hungry ? FOOD_EMPTY_HUNGER_SPRITE : FOOD_EMPTY_SPRITE;
            Identifier half = hungry ? FOOD_HALF_HUNGER_SPRITE : FOOD_HALF_SPRITE;
            Identifier full = hungry ? FOOD_FULL_HUNGER_SPRITE : FOOD_FULL_SPRITE;
            graphics.pose().pushMatrix();
            graphics.pose().translate(anchorX, anchorY);
            graphics.pose().scale(foodScaleX * fit, foodScaleY * fit);
            for (int i = 0; i < 10; i++) {
                int y = -(i + 1) * 10;
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, empty, 0, y, 9, 9);
                if (i * 2 + 1 < food) graphics.blitSprite(RenderPipelines.GUI_TEXTURED, full, 0, y, 9, 9);
                else if (i * 2 + 1 == food) graphics.blitSprite(RenderPipelines.GUI_TEXTURED, half, 0, y, 9, 9);
            }
            graphics.pose().popMatrix();
        }

        private static void renderTransformedLayer(Part part, HudElement layer, GuiGraphicsExtractor graphics, DeltaTracker delta,
                                                   int x, int y, float scaleX, float scaleY, int anchorX, int anchorY) {
            float fit = autoScaleFactor(graphics.guiWidth(), graphics.guiHeight());
            graphics.pose().pushMatrix();
            graphics.pose().translate(anchorX + x * fit + anchorShiftX(part, graphics.guiWidth(), hudWidth(part, graphics.guiWidth(), graphics.guiHeight())),
                    anchorY + y * fit + anchorShiftY(part, graphics.guiHeight(), hudHeight(part, graphics.guiWidth(), graphics.guiHeight())));
            graphics.pose().scale(scaleX * fit, scaleY * fit);
            graphics.pose().translate(-anchorX, -anchorY);
            layer.extractRenderState(graphics, delta);
            graphics.pose().popMatrix();
        }

        private static float idleProgress(Minecraft mc) {
            long now=System.currentTimeMillis();
            if(mode!=1||editing||mc.gui.screen()!=null){fade=0;lastActivity=fadeFrame=now;return 0;}
            long elapsed=Math.clamp(now-fadeFrame,0L,100L);
            fadeFrame=now;
            boolean idle=now-lastActivity>idleDelayMs;
            int ms=timing.ms(idle?(int)fadeDurationMs:speed);
            fade=ms==0?(idle?1:0):Math.clamp(fade+(idle?elapsed:-elapsed)/(float)ms,0f,1f);
            return timing.ease(fade);
        }

        public static void clientTick() {
            Minecraft mc = Minecraft.getInstance();
            Extras.tick(mc);
            side.tick(mc);
            ChestPreview.tick(mc);
            if(arrowScreen!=null&&mc.gui.screen()!=arrowScreen){
                if(pressed!=null){pressed.fx=oldFx;pressed.fy=oldFy;}
                pressed=null;arrowScreen=null;
            }
            if(!(mc.gui.screen() instanceof AbstractContainerScreen<?>))lastSample=ItemStack.EMPTY;
            if (sortButtonScreen != null && mc.gui.screen() != sortButtonScreen) {
                sortButtonScreen = null;
                sortButtonMoved = false;
            }
            if (dragScreen != null && mc.gui.screen() != dragScreen) {
                dragScreen = null;
                if(dragCounts.length>512)dragCounts=new int[0];
                draggedSlots.clear();
                dragLastX = Double.NaN;
                dragLastY = Double.NaN;
            }
            if (lmbCollectScreen != null && mc.gui.screen() != lmbCollectScreen) {
                lmbCollectScreen = null;
                lmbCollectArmed = false;
                lmbCollectedSlots.clear();
            }
            if (rmbPlaceScreen != null && mc.gui.screen() != rmbPlaceScreen) {
                rmbPlaceScreen = null;
                rmbPlacedSlots.clear();
            }
            if (wheelScreen != null && mc.gui.screen() != wheelScreen) {
                wheelScreen = null;
                wheelLastSlot = -1;
                wheelDirection = 0;
                wheelRemainder = 0.0;
            }
            if (mc.player == null) {
                picked=previewStack=ItemStack.EMPTY;lastSample=ItemStack.EMPTY;totalTick=-1;
                clearDynamic();
                return;
            }

            if(mode!=2&&barOwner!=null)clearDynamic();
            if(canRefill(mc)){
                if(mc.player.isUsingItem()){
                    var hand=mc.player.getUsedItemHand();
                    refills[hand.ordinal()].arm(mc,hand);
                }
                for(Refill r:refills)r.update(mc);
            }else for(Refill r:refills)r.clear();
            if(mc.gui.screen()!=null)markActivity();
            if(mc.options.keyAttack.isDown()||mc.options.keyUse.isDown()||mc.options.keyDrop.isDown())markActivity();
            int selectedSlot = mc.player.getInventory().getSelectedSlot();
            if (previousSelectedSlot != selectedSlot) {
                previousSelectedSlot = selectedSlot;
                markActivity();
            }
            while (wardrobeKey != null && wardrobeKey.consumeClick()) {
                if (mc.gui.screen() == null) OwnerCape.open();
            }
            if (toggleEditor != null && toggleEditor.consumeClick()) {
                    if (mc.gui.screen() instanceof HudEditorScreen) mc.gui.setScreen(null);
                else {Extras.battle(false);mc.setScreenAndShow(new HudEditorScreen());}
                markActivity();
            }
        }

        public static void onHotbarLayerPre(FlowEvent event) {
            if (!VanillaHudElements.HOTBAR.equals(event.getName())) return;
            Minecraft mc = Minecraft.getInstance();
            GuiGraphicsExtractor graphics = event.getGuiGraphics();
            if (!isVisible(Part.HOTBAR)) {
                event.setCanceled(true);
                return;
            }
            if(mc.player==null||mc.player.isSpectator())return;
            if(mode==2){event.setCanceled(true);compact(graphics,mc);return;}
            if(mode==1 && idleProgress(mc)>=1){event.setCanceled(true);return;}
            if(dock.enabled){
                event.setCanceled(true);
                renderDock(graphics,mc,System.nanoTime(),false);
                return;
            }
            if (hotbarVertical) {
                event.setCanceled(true);
                float previousOpacity = pushHudOpacity(Part.HOTBAR);
                activeHudOpacity.set(activeHudOpacity.get()*visibleFactor(mc));
                try { renderVerticalHotbar(graphics, mc); }
                finally { restoreHudOpacity(previousOpacity); }
                return;
            }
            int slide = slideOffset(mc, event.getGuiGraphics().guiWidth());

            graphics.pose().pushMatrix();
            transformPushed = true;
            float centerX = graphics.guiWidth() * 0.5f;
            float centerY = graphics.guiHeight() - 11.0f;
            float fit = autoScaleFactor(graphics.guiWidth(), graphics.guiHeight());
            graphics.pose().translate(centerX + (xOffset + slide) * fit
                            + anchorShiftX(Part.HOTBAR, graphics.guiWidth(), hudWidth(Part.HOTBAR, graphics.guiWidth(), graphics.guiHeight())),
                    centerY + yOffset * fit + anchorShiftY(Part.HOTBAR, graphics.guiHeight(), hudHeight(Part.HOTBAR, graphics.guiWidth(), graphics.guiHeight())));
            float visible = visibleFactor(mc);
            graphics.pose().scale(hotbarScaleX * fit * visible, hotbarScaleY * fit * visible);
            graphics.pose().translate(-centerX, -centerY);
            previousHotbarOpacity = pushHudOpacity(Part.HOTBAR);
            activeHudOpacity.set(activeHudOpacity.get()*visible);
        }

        private static void renderDock(GuiGraphicsExtractor g,Minecraft mc,long now,boolean dynamic){
            float visible=dynamic?1:visibleFactor(mc);
            if(visible<=.001f||mc.gui.hud.isHidden())return;
            int w=g.guiWidth(),h=g.guiHeight();
            float fit=autoScaleFactor(w,h);
            float cx=w/2f+(xOffset+(dynamic?0:slideOffset(mc,w)))*fit+anchorShiftX(Part.HOTBAR,w,hudWidth(Part.HOTBAR,w,h));
            float cy=(hotbarVertical?h/2f:h-11f)+yOffset*fit+anchorShiftY(Part.HOTBAR,h,hudHeight(Part.HOTBAR,w,h));
            float old=pushHudOpacity(Part.HOTBAR);
            activeHudOpacity.set(activeHudOpacity.get()*visible);
            try{
                dock.draw(g,mc,now,dynamic,hotbarVertical,cx,cy,hotbarScaleX*fit*visible,hotbarScaleY*fit*visible,
                        mc.player.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT);
            }finally{restoreHudOpacity(old);}
        }

        private static void renderVerticalHotbar(GuiGraphicsExtractor graphics, Minecraft mc) {
            if (mc.player == null || mc.gui.hud.isHidden()) return;
            float visible = visibleFactor(mc);
            if (visible <= 0.001f) return;
            float fit = autoScaleFactor(graphics.guiWidth(), graphics.guiHeight());
            float centerX = graphics.guiWidth() / 2.0f + xOffset * fit + slideOffset(mc, graphics.guiWidth()) * fit;
            float centerY = graphics.guiHeight() / 2.0f + yOffset * fit;
            centerX += anchorShiftX(Part.HOTBAR, graphics.guiWidth(), hudWidth(Part.HOTBAR, graphics.guiWidth(), graphics.guiHeight()));
            centerY += anchorShiftY(Part.HOTBAR, graphics.guiHeight(), hudHeight(Part.HOTBAR, graphics.guiWidth(), graphics.guiHeight()));
            graphics.pose().pushMatrix();
            graphics.pose().translate(centerX, centerY);
            graphics.pose().scale(hotbarScaleX * fit * visible, hotbarScaleY * fit * visible);
            graphics.pose().translate(-12, -103);
            for (int slot = 0; slot < 9; slot++) {
                int x = 2;
                int y = 1 + slot * 20;
                boolean selected = slot == mc.player.getInventory().getSelectedSlot();
                BarStyle.cell(graphics,x,y,slot,selected,selected?0xCC6B552E:0xAA161616,selected?0xCC6B552E:0xAA161616);
                ItemStack stack = mc.player.getInventory().getItem(slot);
                if (!stack.isEmpty()) {
                    graphics.item(stack, x + 2, y + 2);
                    if (stack.getCount() > 1) graphics.itemDecorations(mc.font, stack, x + 2, y + 2);
                }
            }
            int offhandY = 185;
            graphics.fill(2, offhandY, 22, offhandY + 20, 0xAA161616);
            ItemStack offhand = mc.player.getInventory().getItem(40);
            if (!offhand.isEmpty()) {
                graphics.item(offhand, 4, offhandY + 2);
                if (offhand.getCount() > 1) graphics.itemDecorations(mc.font, offhand, 4, offhandY + 2);
            }
            graphics.pose().popMatrix();
        }

        public static void onHotbarLayerPost(FlowEvent event) {
            if (!VanillaHudElements.HOTBAR.equals(event.getName()) || !transformPushed) return;
            GuiGraphicsExtractor graphics = event.getGuiGraphics();
            graphics.pose().popMatrix();
            restoreHudOpacity(previousHotbarOpacity);
            transformPushed = false;
        }

        public static void renderSideInventory(FlowEvent event) {
            side.render(event.getGuiGraphics());
            ArmorHud.INSTANCE.render(event.getGuiGraphics());
            InspectHud.INSTANCE.render(event.getGuiGraphics());
            ChestPreview.draw(event.getGuiGraphics());
            Extras.hud(event.getGuiGraphics());
        }

        private static void markActivity() { lastActivity = System.currentTimeMillis(); }

        static boolean gridEnabled=true;
        static final Set<Part> lockedParts=java.util.EnumSet.noneOf(Part.class);
        static int activeSaveState;
        static long savedAt;
        private static final System.Logger LOG=System.getLogger("InterfaceFlow");
        static {defaults=currentLayout();loadConfig();}

        private static int readNumber(Properties props,String key,int fallback){
            try{return Integer.parseInt(props.getProperty(key,"").trim());}
            catch(NumberFormatException invalid){return fallback;}
        }
        private static float bounded(Properties props,String key,float min,float max){
            try{
                float value=Float.parseFloat(props.getProperty(key,"1"));
                return Float.isFinite(value)?Math.clamp(value,min,max):1;
            }catch(NumberFormatException invalid){return 1;}
        }
        private static void loadConfig() {
            Properties properties = new Properties();
            if (Files.exists(CONFIG)) {
                try (Reader reader = Files.newBufferedReader(CONFIG)) {
                    properties.load(reader);
                }catch(IOException | IllegalArgumentException ex){
                    activeSaveState=-1;
                    LOG.log(System.Logger.Level.WARNING,"Cannot read "+CONFIG,ex);
                }
            }
            try {
                restoreProfile(properties);
                activeProfile = Math.max(1, Math.min(PROFILE_COUNT,
                        readNumber(properties,"activeProfile",1)));
                for (int i = 0; i < PROFILE_COUNT; i++) {
                    String prefix = "profile." + (i + 1) + ".";
                    Properties profile = new Properties();
                    for (String key : properties.stringPropertyNames()) {
                        if (key.startsWith(prefix)) profile.setProperty(key.substring(prefix.length()), properties.getProperty(key));
                    }
                    profileNames[i]=properties.getProperty("name."+(i+1),"P"+(i+1));
                    if (!profile.isEmpty()||i<3){
                        Properties merged=currentLayout();
                        merged.keySet().removeIf(key->key.toString().startsWith("card."));
                        merged.setProperty("cards","0");
                        merged.putAll(profile);
                        int count=Math.clamp(readNumber(merged,"cards",0),0,16);
                        merged.keySet().removeIf(key->{
                            String name=key.toString();
                            if(!name.startsWith("card."))return false;
                            int end=name.indexOf('.',5);
                            if(end<6)return true;
                            try{return Integer.parseInt(name.substring(5,end))>=count;}
                            catch(NumberFormatException invalid){return true;}
                        });
                        layoutProfiles[i]=merged;
                    }
                }
            } catch (NumberFormatException ignored) {
                idleDelayMs = DEFAULT_IDLE_DELAY_MS;
                fadeDurationMs = DEFAULT_FADE_DURATION_MS;
            }
            if (layoutProfiles[activeProfile - 1] == null) layoutProfiles[activeProfile - 1] = currentLayout();
        }

        static void restoreProfile(Properties properties) {
            Extras.read(properties);InventoryTools.load(properties);
            for(var part:Part.values()){
                skins[part.ordinal()]=Math.clamp(readNumber(properties,"skin."+part,0),0,4);
                partMotion[part.ordinal()]=Math.clamp(readNumber(properties,"motion."+part,0),0,2);
                groupsHud[part.ordinal()]=Math.clamp(readNumber(properties,"group."+part,0),0,99999);
                conditions[part.ordinal()]=Math.clamp(readNumber(properties,"rule."+part,0),0,4);
            }
            layers.sort(java.util.Comparator.comparingInt(part->readNumber(properties,"layer."+part,0)));
                String raw;
                tintRgb = Math.clamp(readNumber(properties,"flow.tintRgb",-1), -1, 0xffffff);
                inkRgb = Math.clamp(readNumber(properties,"flow.inkRgb",-1), -1, 0xffffff);
                favorites.clear();
                for (String token : properties.getProperty("flow.favorites","").split(",")) {
                    if (token.matches("[0-9]{1,4}")) favorites.add(Integer.parseInt(token));
                }
                pins.clear();
                for(String id:properties.getProperty("flow.pins","").split(","))if(!id.isEmpty())pins.add(id);
                raw=properties.getProperty("flow.sweep"); if(raw!=null)try{sweep=Boolean.parseBoolean(raw);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.mode"); if(raw!=null)try{mode=Math.clamp(Integer.parseInt(raw),0,2);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.speed"); if(raw!=null)try{speed=Math.clamp(Integer.parseInt(raw),0,500);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.order"); if(raw!=null)try{order=Math.clamp(Integer.parseInt(raw),0,6);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.reverse"); if(raw!=null)try{reverse=Boolean.parseBoolean(raw);}catch(NumberFormatException ignored){}
                compactButtons=Boolean.parseBoolean(properties.getProperty("flow.compactButtons","false"));
                raw=properties.getProperty("flow.excludeBar"); if(raw!=null)try{excludeBar=Boolean.parseBoolean(raw);}catch(NumberFormatException ignored){}
                groupStacks=Boolean.parseBoolean(properties.getProperty("flow.groupStacks","true"));
                restock=Boolean.parseBoolean(properties.getProperty("flow.restock","true"));
                motion=Boolean.parseBoolean(properties.getProperty("flow.motion","true"));
                try{slotMillis=Math.clamp(Integer.parseInt(properties.getProperty("flow.slotMillis","200")),0,500);}catch(NumberFormatException ignored){}
                try{dragMillis=Math.clamp(Integer.parseInt(properties.getProperty("flow.dragMillis","35")),0,100);}catch(NumberFormatException ignored){}
                for(Arrow a:arrows)a.read(properties);
                raw=properties.getProperty("flow.style");
                if(raw!=null)try{highlightStyle=Math.clamp(Integer.parseInt(raw),0,2);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.glow"); if(raw!=null)try{glow=Boolean.parseBoolean(raw);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.strict"); if(raw!=null)try{strict=Boolean.parseBoolean(raw);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.tint"); if(raw!=null)try{tint=Math.clamp(Integer.parseInt(raw),0,HUD_COLORS.length-1);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.intensity"); if(raw!=null)try{intensity=Math.clamp(Integer.parseInt(raw),20,140);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.ramp"); if(raw!=null)try{ramp=Math.clamp(Integer.parseInt(raw),0,500);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.notices"); if(raw!=null)try{notices=Boolean.parseBoolean(raw);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.size"); if(raw!=null)try{size=Math.clamp(Integer.parseInt(raw),50,200);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.alpha"); if(raw!=null)try{alpha=Math.clamp(Integer.parseInt(raw),10,100);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.duration"); if(raw!=null)try{duration=Math.clamp(Integer.parseInt(raw),1,10);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.ink"); if(raw!=null)try{ink=Math.clamp(Integer.parseInt(raw),0,HUD_COLORS.length-1);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.background"); if(raw!=null)try{background=Boolean.parseBoolean(raw);}catch(NumberFormatException ignored){}
                raw=properties.getProperty("flow.totals"); if(raw!=null)try{totals=Boolean.parseBoolean(raw);}catch(NumberFormatException ignored){}
                applyConfig(properties);
                sortButtonOffsetX = readNumber(properties,"sortButtonOffsetX",0);
                sortButtonOffsetY = readNumber(properties,"sortButtonOffsetY",0);
        }

        private static void applyConfig(Properties properties) {
                ArmorHud.INSTANCE.read(properties);
                MeterColors.load(properties); OwnerCape.load(properties);
                BarStyle.read(properties);
                hideOwnArmor = Boolean.parseBoolean(properties.getProperty("gear.hideOwnArmor", "false"));
                Themes.read(properties);
                side.read(properties);
                timing.read(properties);
                dock.read(properties);
                InventoryArt.INSTANCE.read(properties);
                InspectHud.INSTANCE.read(properties);
                ChestPreview.enabled=Boolean.parseBoolean(properties.getProperty("peek.enabled","true"));
                ChestPreview.scale=Math.clamp(readNumber(properties,"peek.scale",100),40,150);
                nx=Math.max(0,readNumber(properties,"notice.x",8));
                ny=Math.max(0,readNumber(properties,"notice.y",170));
                gridEnabled=Boolean.parseBoolean(properties.getProperty("hud.grid","true"));
                lockedParts.clear();
                for(Part part:Part.values())if(Boolean.parseBoolean(properties.getProperty("hud.lock."+part.name(),"false")))lockedParts.add(part);
                xOffset = readNumber(properties,"xOffset",0);
                yOffset = readNumber(properties,"yOffset",0);
                durabilityX = readNumber(properties,"durabilityX",0);
                durabilityY = readNumber(properties,"durabilityY",0);
                itemX = readNumber(properties,"itemX",100);
                itemY = readNumber(properties,"itemY",-20);
                xpX = readNumber(properties,"xpX",0);
                xpY = readNumber(properties,"xpY",0);
                healthX = readNumber(properties,"healthX",0);
                healthY = readNumber(properties,"healthY",0);
                armorX = readNumber(properties,"armorX",0);
                armorY = readNumber(properties,"armorY",0);
                foodX = readNumber(properties,"foodX",0);
                foodY = readNumber(properties,"foodY",0);
                chatX = readNumber(properties,"chatX",0);
                chatY = readNumber(properties,"chatY",0);
                effectsX = readNumber(properties,"effectsX",0);
                effectsY = readNumber(properties,"effectsY",0);
                hotbarScaleX = readScale(properties, "hotbarScaleX");
                hotbarScaleY = readScale(properties, "hotbarScaleY");
                durabilityScaleX = readScale(properties, "durabilityScaleX");
                durabilityScaleY = readScale(properties, "durabilityScaleY");
                itemScaleX = readScale(properties, "itemScaleX");
                itemScaleY = readScale(properties, "itemScaleY");
                xpScaleX = readScale(properties, "xpScaleX");
                xpScaleY = readScale(properties, "xpScaleY");
                healthScaleX = readScale(properties, "healthScaleX");
                healthScaleY = readScale(properties, "healthScaleY");
                armorScaleX = readScale(properties, "armorScaleX");
                armorScaleY = readScale(properties, "armorScaleY");
                foodScaleX = readScale(properties, "foodScaleX");
                foodScaleY = readScale(properties, "foodScaleY");
                chatScaleX = readScale(properties, "chatScaleX");
                chatScaleY = readScale(properties, "chatScaleY");
                idleDelayMs = Math.clamp(readNumber(properties,"idleDelaySeconds",4),0,3600) * 1_000L;
                fadeDurationMs = Math.clamp(readNumber(properties,"fadeDurationSeconds",1),1,3600) * 1_000L;
                hotbarVertical = Boolean.parseBoolean(properties.getProperty("hotbarVertical", "false"));
                xpVertical = Boolean.parseBoolean(properties.getProperty("xpVertical", "false"));
                healthVertical = Boolean.parseBoolean(properties.getProperty("healthVertical", "false"));
                armorVertical = Boolean.parseBoolean(properties.getProperty("armorVertical", "false"));
                foodVertical = Boolean.parseBoolean(properties.getProperty("foodVertical", "false"));
                autoScaleHud = Boolean.parseBoolean(properties.getProperty("autoScaleHud", "true"));
                interfaceColorIndex = readColorIndex(properties, "hud.interfaceColor", 0);
                healthColorIndex = readColorIndex(properties, "hud.healthColor", 4);
                xpColorIndex = readColorIndex(properties, "hud.xpColor", 2);
                durabilityColorIndex = readColorIndex(properties, "hud.durabilityColor", 6);
                if (properties.containsKey("mouseTweaks.lmbCollect")) {
                    mouseTweaksLmbCollect = Boolean.parseBoolean(properties.getProperty("mouseTweaks.lmbCollect"));
                }
                if (properties.containsKey("mouseTweaks.rmbPlace")) {
                    mouseTweaksRmbPlace = Boolean.parseBoolean(properties.getProperty("mouseTweaks.rmbPlace"));
                }
                if (properties.containsKey("mouseTweaks.wheelTransfer")) {
                    mouseTweaksWheel = Boolean.parseBoolean(properties.getProperty("mouseTweaks.wheelTransfer"));
                }
                for (Part part : Part.values()) {
                    int index = part.ordinal();
                    String key = "hud." + part.name().toLowerCase(Locale.ROOT) + ".";
                    partVisible[index] = Boolean.parseBoolean(properties.getProperty(key + "visible", "true"));
                    partOpacity[index] = readOpacity(properties, key + "opacity");
                    partAnchorX[index] = readAnchor(properties, key + "anchorX", defaultAnchorX(part));
                    partAnchorY[index] = readAnchor(properties, key + "anchorY", defaultAnchorY(part));
                }
        }

        private static float readScale(Properties properties, String key) {
            return bounded(properties,key,0.5f,3f);
        }

        private static float readOpacity(Properties properties, String key) {
            return bounded(properties,key,0.10f,1f);
        }

        private static int readAnchor(Properties properties, String key, int defaultValue) {
            return Math.max(0, Math.min(2, readNumber(properties,key,defaultValue)));
        }

        private static int readColorIndex(Properties properties, String key, int defaultValue) {
            return Math.floorMod(readNumber(properties,key,defaultValue), HUD_COLORS.length);
        }

        static void saveConfig() {
            if(Extras.peaceful!=null)return;
            if (activeProfile >= 1 && activeProfile <= PROFILE_COUNT) {
                layoutProfiles[activeProfile - 1] = currentLayout();
            }
            Properties properties = currentLayout();
            properties.setProperty("activeProfile", Integer.toString(activeProfile));
            for(int i=0;i<PROFILE_COUNT;i++)if(profileNames[i]!=null)
                properties.setProperty("name."+(i+1),profileNames[i]);
            for (int i = 0; i < PROFILE_COUNT; i++) {
                Properties profile = layoutProfiles[i];
                if (profile == null) continue;
                String prefix = "profile." + (i + 1) + ".";
                for (String key : profile.stringPropertyNames()) {
                    properties.setProperty(prefix + key, profile.getProperty(key));
                }
            }
            try {
                Files.createDirectories(CONFIG.getParent());
                Path pending=CONFIG.resolveSibling(CONFIG.getFileName()+".tmp");
                try (Writer writer = Files.newBufferedWriter(pending)) {
                    properties.store(writer, "InterfaceFlow client settings");
                }
                try{
                    Files.move(pending,CONFIG,java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }catch(java.nio.file.AtomicMoveNotSupportedException ex){
                    Files.move(pending,CONFIG,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                activeSaveState=1;savedAt=System.currentTimeMillis();
            }catch(IOException ex){
                activeSaveState=-1;
                LOG.log(System.Logger.Level.WARNING,"Unable to save "+CONFIG,ex);
            }
        }

        static Properties currentLayout() {
            Properties properties = new Properties();
            Extras.write(properties);InventoryTools.save(properties);
            for(var part:Part.values()){
                properties.setProperty("skin."+part,""+skins[part.ordinal()]);
                properties.setProperty("motion."+part,""+partMotion[part.ordinal()]);
                properties.setProperty("group."+part,""+groupsHud[part.ordinal()]);
                properties.setProperty("rule."+part,""+conditions[part.ordinal()]);
                properties.setProperty("layer."+part,""+layers.indexOf(part));
            }
            properties.setProperty("flow.tintRgb", Integer.toString(tintRgb));
            properties.setProperty("flow.inkRgb", Integer.toString(inkRgb));
            properties.setProperty("flow.favorites", favorites.stream().sorted().map(String::valueOf)
                    .collect(java.util.stream.Collectors.joining(",")));
            properties.setProperty("flow.pins",String.join(",",pins));
            properties.setProperty("flow.sweep",String.valueOf(sweep));
            properties.setProperty("flow.mode",String.valueOf(mode));
            properties.setProperty("flow.speed",String.valueOf(speed));
            properties.setProperty("flow.order",String.valueOf(order));
            properties.setProperty("flow.reverse",String.valueOf(reverse));
            properties.setProperty("flow.compactButtons",String.valueOf(compactButtons));
            properties.setProperty("flow.excludeBar",String.valueOf(excludeBar));
            properties.setProperty("flow.groupStacks",Boolean.toString(groupStacks));
            properties.setProperty("flow.restock",Boolean.toString(restock));
            properties.setProperty("flow.motion",Boolean.toString(motion));
            properties.setProperty("flow.slotMillis",Integer.toString(slotMillis));
            properties.setProperty("flow.dragMillis",Integer.toString(dragMillis));
            for(Arrow a:arrows)a.write(properties);
            properties.setProperty("flow.style",Integer.toString(highlightStyle));
            properties.setProperty("flow.glow",String.valueOf(glow));
            properties.setProperty("flow.strict",String.valueOf(strict));
            properties.setProperty("flow.tint",String.valueOf(tint));
            properties.setProperty("flow.intensity",String.valueOf(intensity));
            properties.setProperty("flow.ramp",String.valueOf(ramp));
            properties.setProperty("flow.notices",String.valueOf(notices));
            properties.setProperty("flow.size",String.valueOf(size));
            properties.setProperty("flow.alpha",String.valueOf(alpha));
            properties.setProperty("flow.duration",String.valueOf(duration));
            properties.setProperty("flow.ink",String.valueOf(ink));
            properties.setProperty("flow.background",String.valueOf(background));
            properties.setProperty("flow.totals",String.valueOf(totals));
            properties.setProperty("sortButtonOffsetX", Integer.toString(sortButtonOffsetX));
            properties.setProperty("sortButtonOffsetY", Integer.toString(sortButtonOffsetY));
            properties.setProperty("mouseTweaks.lmbCollect", Boolean.toString(mouseTweaksLmbCollect));
            properties.setProperty("mouseTweaks.rmbPlace", Boolean.toString(mouseTweaksRmbPlace));
            properties.setProperty("mouseTweaks.wheelTransfer", Boolean.toString(mouseTweaksWheel));
            ArmorHud.INSTANCE.write(properties);
            MeterColors.save(properties); OwnerCape.save(properties);
            BarStyle.write(properties);
            properties.setProperty("gear.hideOwnArmor", Boolean.toString(hideOwnArmor));
            Themes.write(properties);
            side.write(properties);
            timing.write(properties);
            dock.write(properties);
                InventoryArt.INSTANCE.write(properties);
                InspectHud.INSTANCE.write(properties);
            properties.setProperty("peek.enabled",""+ChestPreview.enabled);
            properties.setProperty("peek.scale",""+ChestPreview.scale);
            properties.setProperty("notice.x",Integer.toString(nx));
            properties.setProperty("notice.y",Integer.toString(ny));
            properties.setProperty("hud.grid",Boolean.toString(gridEnabled));
            for(Part part:Part.values())properties.setProperty("hud.lock."+part.name(),Boolean.toString(lockedParts.contains(part)));
            properties.setProperty("xOffset", Integer.toString(xOffset));
            properties.setProperty("yOffset", Integer.toString(yOffset));
            properties.setProperty("durabilityX", Integer.toString(durabilityX));
            properties.setProperty("durabilityY", Integer.toString(durabilityY));
            properties.setProperty("itemX", Integer.toString(itemX));
            properties.setProperty("itemY", Integer.toString(itemY));
            properties.setProperty("xpX", Integer.toString(xpX));
            properties.setProperty("xpY", Integer.toString(xpY));
            properties.setProperty("healthX", Integer.toString(healthX));
            properties.setProperty("healthY", Integer.toString(healthY));
            properties.setProperty("armorX", Integer.toString(armorX));
            properties.setProperty("armorY", Integer.toString(armorY));
            properties.setProperty("foodX", Integer.toString(foodX));
            properties.setProperty("foodY", Integer.toString(foodY));
            properties.setProperty("chatX", Integer.toString(chatX));
            properties.setProperty("chatY", Integer.toString(chatY));
            properties.setProperty("effectsX", Integer.toString(effectsX));
            properties.setProperty("effectsY", Integer.toString(effectsY));
            properties.setProperty("hotbarScaleX", Float.toString(hotbarScaleX));
            properties.setProperty("hotbarScaleY", Float.toString(hotbarScaleY));
            properties.setProperty("durabilityScaleX", Float.toString(durabilityScaleX));
            properties.setProperty("durabilityScaleY", Float.toString(durabilityScaleY));
            properties.setProperty("itemScaleX", Float.toString(itemScaleX));
            properties.setProperty("itemScaleY", Float.toString(itemScaleY));
            properties.setProperty("xpScaleX", Float.toString(xpScaleX));
            properties.setProperty("xpScaleY", Float.toString(xpScaleY));
            properties.setProperty("healthScaleX", Float.toString(healthScaleX));
            properties.setProperty("healthScaleY", Float.toString(healthScaleY));
            properties.setProperty("armorScaleX", Float.toString(armorScaleX));
            properties.setProperty("armorScaleY", Float.toString(armorScaleY));
            properties.setProperty("foodScaleX", Float.toString(foodScaleX));
            properties.setProperty("foodScaleY", Float.toString(foodScaleY));
            properties.setProperty("chatScaleX", Float.toString(chatScaleX));
            properties.setProperty("chatScaleY", Float.toString(chatScaleY));
            properties.setProperty("idleDelaySeconds", Long.toString(idleDelayMs / 1_000));
            properties.setProperty("fadeDurationSeconds", Long.toString(fadeDurationMs / 1_000));
            properties.setProperty("hotbarVertical", Boolean.toString(hotbarVertical));
            properties.setProperty("xpVertical", Boolean.toString(xpVertical));
            properties.setProperty("healthVertical", Boolean.toString(healthVertical));
            properties.setProperty("armorVertical", Boolean.toString(armorVertical));
            properties.setProperty("foodVertical", Boolean.toString(foodVertical));
            properties.setProperty("autoScaleHud", Boolean.toString(autoScaleHud));
            properties.setProperty("hud.interfaceColor", Integer.toString(interfaceColorIndex));
            properties.setProperty("hud.healthColor", Integer.toString(healthColorIndex));
            properties.setProperty("hud.xpColor", Integer.toString(xpColorIndex));
            properties.setProperty("hud.durabilityColor", Integer.toString(durabilityColorIndex));
            for (Part part : Part.values()) {
                int index = part.ordinal();
                String key = "hud." + part.name().toLowerCase(Locale.ROOT) + ".";
                properties.setProperty(key + "visible", Boolean.toString(partVisible[index]));
                properties.setProperty(key + "opacity", Float.toString(partOpacity[index]));
                properties.setProperty(key + "anchorX", Integer.toString(partAnchorX[index]));
                properties.setProperty(key + "anchorY", Integer.toString(partAnchorY[index]));
            }
            return properties;
        }

        static void switchProfile(int index) {
            if (index < 0 || index >= PROFILE_COUNT) return;
            layoutProfiles[activeProfile-1]=currentLayout();
            activeProfile = index + 1;
            Properties profile = layoutProfiles[index];
            if (profile != null) restoreProfile(profile);
            else layoutProfiles[index] = currentLayout();
            clearDynamic();markActivity();
            saveConfig();
        }

        private static void resetPositions() {
            xOffset = 0; yOffset = 0;
            durabilityX = 0; durabilityY = 0;
            itemX = 100; itemY = -20;
            xpX = 0; xpY = 0;
            healthX = 0; healthY = 0;
            armorX = 0; armorY = 0;
            foodX = 0; foodY = 0;
            chatX = 0; chatY = 0;
            effectsX = 0; effectsY = 0;
            for (Part part : Part.values()) {
                partAnchorX[part.ordinal()] = defaultAnchorX(part);
                partAnchorY[part.ordinal()] = defaultAnchorY(part);
            }
            nx=8;ny=170;
            sortButtonOffsetX = 0; sortButtonOffsetY = 0;
            saveConfig();
        }

        private static float autoScaleFactor(int screenWidth, int screenHeight) {
            if (!autoScaleHud) return 1.0f;
            Minecraft mc = Minecraft.getInstance();
            float fitX = mc.getWindow().getWidth() / 1280.0f;
            float fitY = mc.getWindow().getHeight() / 720.0f;
            return Math.max(0.25f, Math.min(1.0f, Math.min(fitX, fitY)));
        }

        static String tr(String key){return Component.translatable("flow."+key).getString();}
        static final class HudEditorScreen extends SettingsMenu {
            boolean movingNotice, folded;
            int pointerX,pointerY;
            private boolean compactTools(){return folded||isDraggingElement();}
            private int foldX(){return width>=408?width-88:width-23;}
            private int foldY(){return width>=408?2:20;}
            private boolean onFold(double mx,double my){
                return inside(mx,my,foldX(),foldY(),width>=408?84:20,16);
            }

            HudEditorScreen() {
                super(Component.literal(tr("hud9")), HUD_COLORS);
                side.bind(this);
                timing.bind(this);
                dock.bind(this);
                InventoryArt.INSTANCE.bind(this);
                InspectHud.INSTANCE.bind(this);
                info(115,()->tr("inspect.move"));
                ArmorHud.INSTANCE.bind(this);
                MeterColors.bind(this); OwnerCape.bind(this);
                BarStyle.bind(this);
                toggle(152, "gear.hideOwnArmor", false, () -> hideOwnArmor, n -> hideOwnArmor = n);
                Themes.bind(this);
                toggle(101,"peek.enabled",true,()->ChestPreview.enabled,n->ChestPreview.enabled=n);
                add(102,"peek.scale",40,150,100,()->ChestPreview.scale,n->ChestPreview.scale=n);
                Extras.register(this);info(2050,()->tr("studio"));
                add(2051,"bagTheme",0,5,0,()->InventoryTools.style,n->InventoryTools.style=n);
                toggle(2052,"bagSearch",true,()->InventoryTools.search,n->InventoryTools.search=n);
                toggle(2053,"bagSame",false,()->InventoryTools.same,n->InventoryTools.same=n);
                toggle(2054,"bagHistory",true,()->InventoryTools.historyEnabled,n->InventoryTools.historyEnabled=n);
                toggle(0, "sweep", true, () -> sweep, n -> sweep = n);
                add(1, "mode", 0, 2, 1, () -> mode, n -> { mode = n; clearDynamic(); markActivity(); });
                add(2, "speed", 0, 500, 220, () -> speed, n -> speed = n);
                add(3, "idleDelayMs", 0, 10, 4, () -> (int)(idleDelayMs / 1000), n -> idleDelayMs = n * 1000L);
                add(4, "fadeDurationMs", 1, 5, 1, () -> (int)(fadeDurationMs / 1000), n -> fadeDurationMs = n * 1000L);
                toggle(5, "mouseTweaksLmbCollect", true, () -> mouseTweaksLmbCollect, n -> mouseTweaksLmbCollect = n);
                toggle(6, "mouseTweaksRmbPlace", true, () -> mouseTweaksRmbPlace, n -> mouseTweaksRmbPlace = n);
                toggle(7, "mouseTweaksWheel", true, () -> mouseTweaksWheel, n -> mouseTweaksWheel = n);
                add(8, "order", 0, 6, 0, () -> order, n -> order = n);
                toggle(9, "reverse", false, () -> reverse, n -> reverse = n);
                toggle(153,"compactButtons",false,()->compactButtons,n->compactButtons=n);
                toggle(10, "excludeBar", false, () -> excludeBar, n -> excludeBar = n);
                toggle(11, "glow", true, () -> glow, n -> glow = n);
                toggle(12, "strict", true, () -> strict, n -> strict = n);
                color(13, "tint", () -> tintRgb >= 0 ? tintRgb : hudColor(tint) & 0xffffff, n -> tintRgb = n);
                add(14, "intensity", 20, 140, 60, () -> intensity, n -> intensity = n);
                add(15, "ramp", 0, 500, 150, () -> ramp, n -> ramp = n);
                toggle(16, "notices", true, () -> notices, n -> notices = n);
                add(17, "size", 50, 200, 100, () -> size, n -> size = n);
                add(18, "alpha", 10, 100, 100, () -> alpha, n -> alpha = n);
                add(19, "duration", 1, 10, 4, () -> duration, n -> duration = n);
                color(20, "ink", () -> inkRgb >= 0 ? inkRgb : hudColor(ink) & 0xffffff, n -> inkRgb = n);
                toggle(21, "background", true, () -> background, n -> background = n);
                toggle(22, "totals", true, () -> totals, n -> totals = n);
                toggle(23, "autoScaleHud", true, () -> autoScaleHud, n -> autoScaleHud = n);
                toggle(24, "hotbarVertical", false, () -> hotbarVertical, n -> hotbarVertical = n);
                info(25, () -> tr("reset"));
                info(26, () -> tr("opacity"));
                info(27, () -> tr("hint"));
                info(28, () -> Component.translatable(deposit.getName()).getString()+"  "+deposit.getTranslatedKeyMessage().getString());
                info(29, () -> Component.translatable(withdraw.getName()).getString()+"  "+withdraw.getTranslatedKeyMessage().getString());
                info(30, () -> Component.translatable(pin.getName()).getString()+"  "+pin.getTranslatedKeyMessage().getString());
                info(31, () -> Component.translatable(sortKey.getName()).getString()+"  "+sortKey.getTranslatedKeyMessage().getString());
                add(32, "style", 0, 2, 2, () -> highlightStyle, n -> highlightStyle = n);
                info(33, () -> tr("arrows"));
                info(34, () -> ("↑  "+shortcut(deposit)));
                info(35, () -> ("↓  "+shortcut(withdraw)));
                toggle(36, "groupStacks", true, () -> groupStacks, n -> groupStacks = n);
                toggle(37, "restock", true, () -> restock, n -> restock = n);
                toggle(38, "motion", true, () -> motion, n -> motion = n);
                add(39, "slotMillis", 0, 500, 200, () -> slotMillis, n -> slotMillis = n);
                add(40, "dragMillis", 0, 100, 35, () -> dragMillis, n -> dragMillis = n);
            }

            @Override Runnable resetMenuPositions(boolean all) {
                int x = nx, y = ny;
                var savedPins = Set.copyOf(pins);
                int[] coords = {arrows[0].fx, arrows[0].fy, arrows[1].fx, arrows[1].fy};
                for (Arrow arrow : arrows) arrow.fx = arrow.fy = -1;
                if (all) { nx = 8; ny = 170; pins.clear(); }
                return () -> {
                    for (int i = 0; i < arrows.length; i++) {
                        arrows[i].fx = coords[i*2];
                        arrows[i].fy = coords[i*2+1];
                    }
                    if (all) { nx = x; ny = y; pins.clear(); pins.addAll(savedPins); }
                };
            }

            private final Set<Part> selection=java.util.EnumSet.noneOf(Part.class);
private final java.util.Deque<Properties> back=new java.util.ArrayDeque<>(),forward=new java.util.ArrayDeque<>();
private float copiedX,copiedY,copiedAlpha;
private int copiedSkin,copiedMotion;
private boolean previewOnly;
private int menuX=-1,menuY;
private int historyProfile=-1;
private void remember(){
    if(historyProfile!=activeProfile){back.clear();forward.clear();selection.clear();historyProfile=activeProfile;}
    var now=currentLayout();
    if(!now.equals(back.peek()))back.push(now);
    if(back.size()>40)back.removeLast();
}
private void history(boolean redo){
    if(historyProfile!=activeProfile)return;
    var source=redo?forward:back;
    var now=currentLayout();
    while(now.equals(source.peek()))source.pop();
    if(source.isEmpty())return;
    (redo?back:forward).push(now);
    restoreProfile(source.pop());saveConfig();
}
private void select(Part part,boolean add){
    if(!add&&!selection.contains(part))selection.clear();
    int group=groupsHud[part.ordinal()];
    if(add&&selection.contains(part)){
        selection.removeIf(p->p==part||group>0&&groupsHud[p.ordinal()]==group);
        selectedPart=selection.stream().findFirst().orElse(null);return;
    }
    for(Part p:Part.values())if(p==part||group>0&&groupsHud[p.ordinal()]==group)selection.add(p);
    selectedPart=part;
}
private void move(Part part,int mx,int my){
    if(lockedParts.contains(part))return;
    switch(part) {
                    case HOTBAR -> { xOffset += mx; yOffset += my; }
                    case DURABILITY -> { durabilityX += mx; durabilityY += my; }
                    case ITEM -> { itemX += mx; itemY += my; }
                    case XP -> { xpX += mx; xpY += my; }
                    case HEALTH -> { healthX += mx; healthY += my; }
                    case ARMOR -> { armorX += mx; armorY += my; }
                    case FOOD -> { foodX += mx; foodY += my; }
                    case CHAT -> { chatX += mx; chatY += my; }
                    case EFFECTS -> { effectsX += mx; effectsY += my; }
                }
                
}
private void shiftSelection(int x,int y){
    for(var p:selection)move(p,x,y);
}
private void align(boolean horizontal){
    var base=bounds(selectedPart);
    float fit=autoScaleFactor(width,height);
    for(var p:selection){
        var b=bounds(p);
        move(p,horizontal?0:Math.round((base.x-b.x)/fit),horizontal?Math.round((base.y-b.y)/fit):0);
    }
}
private int magnet(boolean x){
    Box b=bounds(dragging);
    int from=x?b.x:b.y,len=x?b.width:b.height,best=5;
    for(var p:Part.values())if(!selection.contains(p)&&isVisible(p)){
        Box other=bounds(p);
        int to=x?other.x:other.y,size=x?other.width:other.height;
        for(int diff:new int[]{to-from,to+size-from-len,to-from-len-2,to+size+2-from})
            if(Math.abs(diff)<Math.abs(best))best=diff;
    }
    return best==5?0:Math.round(best/autoScaleFactor(width,height));
}
private void action(int index){
    if(selectedPart==null)return;
    remember();
    int i=selectedPart.ordinal();
    switch(index){
        case 0->partVisible[i]=!partVisible[i];
        case 1->{if(!lockedParts.add(selectedPart))lockedParts.remove(selectedPart);}
        case 2->{
            int id=1;
            for(int n:groupsHud)id=Math.max(id,n+1);
            boolean grouped=groupsHud[i]!=0&&selection.stream().allMatch(p->groupsHud[p.ordinal()]==groupsHud[i]);
            for(var p:selection)groupsHud[p.ordinal()]=grouped?0:id;
        }
        case 3,4->align(index==3);
        case 5->{copiedSkin=skins[i];copiedMotion=partMotion[i];copiedX=scaleX(selectedPart);copiedY=scaleY(selectedPart);copiedAlpha=opacity(selectedPart);return;}
        case 6->{if(copiedX>0)for(var p:selection)if(!lockedParts.contains(p)){
            setScale(p,copiedX,copiedY);partOpacity[p.ordinal()]=copiedAlpha;skins[p.ordinal()]=copiedSkin;partMotion[p.ordinal()]=copiedMotion;}}
        case 7->{layers.remove(selectedPart);layers.add(selectedPart);}
        case 9->skins[i]=(skins[i]+1)%5;
        case 10->partMotion[i]=(partMotion[i]+1)%3;
        case 8->conditions[i]=(conditions[i]+1)%5;
    }
    forward.clear();saveConfig();
}
private boolean shortcutHud(KeyEvent e){
    menuX=-1;
    int k=e.key();
    if(dragging!=null){
        if(k==InputConstants.KEY_ESCAPE){
            if(!back.isEmpty())restoreProfile(back.peek());
            dragging=null;resizing=false;setDragging(false);markActivity();
        }
        return true;
    }
    if(k==InputConstants.KEY_P){previewOnly=!previewOnly;return true;}
    if(previewOnly){previewOnly=false;return true;}
    if(isDraggingElement())return false;
    if(e.hasControlDown()){
        switch(k){
            case InputConstants.KEY_Z->history(false);
            case InputConstants.KEY_Y->history(true);
            case InputConstants.KEY_G->action(2);
            case InputConstants.KEY_C->action(5);
            case InputConstants.KEY_V->action(6);
            default->{return false;}
        }
        return true;
    }
    if(selectedPart==null)return false;
    int dx=k==InputConstants.KEY_LEFT?-1:k==InputConstants.KEY_RIGHT?1:0;
    int dy=k==InputConstants.KEY_UP?-1:k==InputConstants.KEY_DOWN?1:0;
    if(dx==0&&dy==0)return false;
    remember();forward.clear();shiftSelection(dx,dy);saveConfig();return true;
}
private void context(GuiGraphicsExtractor g){
    if(menuX<0||selectedPart==null)return;
    g.fill(menuX,menuY,menuX+156,menuY+165,0xfa101823);
    for(int i=0;i<11;i++){
        int y=menuY+i*15;
        boolean over=inside(pointerX,pointerY,menuX,y,156,14);
        if(over)g.fill(menuX,y,menuX+156,y+15,0xff334655);
        int part=selectedPart.ordinal();
        String label=tr("ctx"+i)+switch(i){
            case 8->tr("rule"+conditions[part]);
            case 9->skins[part]==0?tr("off"):""+skins[part];
            case 10->tr("anim"+partMotion[part]);
            default->"";
        };
        g.text(font,label,menuX+5,y+4,over?Themes.accent():0xffeeeeee);
    }
}
private Part dragging;
            private Part selectedPart;
            private boolean resizing;
            private double remainderX, remainderY;
            private double pressX,pressY;
            private int originX,originY;
            private boolean moved;
            private static boolean meter(Part p){
                return p==Part.HEALTH||p==Part.FOOD||p==Part.ARMOR;
            }
            private static final Part[] meters={Part.HEALTH,Part.FOOD,Part.ARMOR};
            private long feedbackUntil;
            private String feedback="";
            static boolean overlaps(int x,int y,int w,int h,Box b){
                return x<b.x+b.width+2&&x+w+2>b.x&&y<b.y+b.height+2&&y+h+2>b.y;
            }
            private boolean free(int x,int y,Box b,List<Box> taken){
                for(Box other:taken)if(overlaps(x,y,b.width,b.height,other))return false;
                return true;
            }
            private void separateMeters(){
                remember();
                float fit=autoScaleFactor(width,height);
                var taken=new ArrayList<Box>();
                for(Part p:meters)if(lockedParts.contains(p))taken.add(bounds(p));
                boolean changed=false,blocked=false;
                for(Part p:meters){
                    if(lockedParts.contains(p))continue;
                    Box b=bounds(p);
                    int maxX=width-b.width,maxY=height-b.height;
                    if(maxX>=0&&maxY>=0){
                        List<Integer> xs=new ArrayList<>(),ys=new ArrayList<>();
                        xs.add(Math.clamp(b.x,0,maxX));ys.add(Math.clamp(b.y,0,maxY));
                        xs.add(0);xs.add(maxX);ys.add(0);ys.add(maxY);
                        for(Box other:taken){
                            xs.add(other.x-b.width-2);xs.add(other.x+other.width+2);
                            ys.add(other.y-b.height-2);ys.add(other.y+other.height+2);
                        }
                        double best=Double.POSITIVE_INFINITY;
                        int dx=0,dy=0;
                        for(int x:xs)for(int y:ys){
                            if(x<0||x>maxX||y<0||y>maxY||!free(x,y,b,taken))continue;
                            double distance=Math.hypot(x-b.x,y-b.y);
                            if(distance<best){best=distance;dx=x-b.x;dy=y-b.y;}
                        }
                        if(dx!=0||dy!=0){
                            move(p,Math.round(dx/fit),Math.round(dy/fit));
                            changed=true;
                        }
                    }
                    taken.add(bounds(p));
                }
                for(int i=0;i<taken.size();i++){
                    Box b=taken.get(i);
                    blocked|=b.x<0||b.y<0||b.x+b.width>width||b.y+b.height>height||
                            !free(b.x,b.y,b,taken.subList(0,i));
                }
                if(changed){forward.clear();saveConfig();}
                feedback=tr(blocked?"meterBlocked":changed?"meterDone":"meterFine");
                feedbackUntil=System.nanoTime()+2200000000L;
            }
            private void moveTo(double x,double y){
                if(dragging==null||resizing)return;
                var b=bounds(dragging);
                float fit=autoScaleFactor(width,height);
                int dx=(int)Math.round(x-pressX),dy=(int)Math.round(y-pressY);
                if(!moved&&dx==0&&dy==0)return;
                moved=true;
                int tx=originX+dx,ty=originY+dy;
                if(meter(dragging)&&selection.size()==1){
                    tx=Math.clamp(tx,0,Math.max(0,width-b.width));
                    ty=Math.clamp(ty,0,Math.max(0,height-b.height));
                }
                shiftSelection(Math.round((tx-b.x)/fit),Math.round((ty-b.y)/fit));
                markActivity();
            }

            static final class Box {
                final int x, y, baseWidth, baseHeight, width, height;
                final float scaleX, scaleY;
                Box(int x, int y, int baseWidth, int baseHeight, float scaleX, float scaleY) {
                    this.x = x; this.y = y; this.baseWidth = baseWidth; this.baseHeight = baseHeight;
                    this.scaleX = scaleX; this.scaleY = scaleY;
                    this.width = Math.max(1, Math.round(baseWidth * scaleX));
                    this.height = Math.max(1, Math.round(baseHeight * scaleY));
                }
            }


            @Override public boolean isPauseScreen() { return false; }
            @Override public void onClose() { minecraft.gui.setScreen(null); }
            @Override public void removed(){cancelBar();Designer.finish();Designer.sync(this);InspectHud.INSTANCE.end();ArmorHud.INSTANCE.end();side.end();Client.saveConfig();super.removed();}
            private void saveFeedback(GuiGraphicsExtractor g){
                if(activeSaveState<0||activeSaveState>0&&System.currentTimeMillis()-savedAt<1600){
                    String label=tr(activeSaveState<0?"saveError":"saved");
                    int x=width-font.width(label)-6;
                    int y=height-11;
                    g.fill(x-3,y-2,width-2,y+10,0xe012151a);
                    g.text(font,label,x,y,activeSaveState<0?0xffff7474:0xff95ebac);
                }
            }

            private boolean beginDrag(double mouseX, double mouseY) {
                if(previewOnly){previewOnly=false;return true;}
                if(menuX>=0){
                    if(inside(mouseX,mouseY,menuX,menuY,155,164))action((int)(mouseY-menuY)/15);
                    menuX=-1;return true;
                }
                if(!folded&&inside(mouseX,mouseY,4,20,156,16))return false;
                if(page>=0||onFold(mouseX,mouseY)||!folded&&inside(mouseX,mouseY,4,2,312,16)||isToolbarAt(mouseX,mouseY))return false;
                remember();
                if(InspectHud.INSTANCE.begin(mouseX,mouseY))return true;
                if(!isToolbarAt(mouseX,mouseY)&&ArmorHud.INSTANCE.begin(mouseX,mouseY))return true;
                if(notices&&inside(mouseX,mouseY,previewX,previewY,previewW,22*size/100)){
                    movingNotice=true;nx=previewX;ny=previewY;return true;
                }
                if (isToolbarAt(mouseX, mouseY)) return false;
                Part clicked = pick(mouseX, mouseY);
                if (clicked == null) return false;
                boolean add=InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)||InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
                select(clicked,add);
                if(add)return true;
                if (lockedParts.contains(clicked)) return true;
                dragging = clicked;
                remainderX = remainderY = 0;
                Box box = bounds(dragging);
                pressX=mouseX;pressY=mouseY;originX=box.x;originY=box.y;moved=false;
                resizing = (!meter(dragging)||InputConstants.isKeyDown(InputConstants.KEY_LALT)||InputConstants.isKeyDown(InputConstants.KEY_RALT)) && dragging != Part.EFFECTS
                        && inside(mouseX, mouseY, box.x + box.width - 8, box.y + box.height - 8, 8, 8);
                setDragging(true);
                markActivity();
                return true;
            }

            private boolean isDraggingElement() { return InspectHud.INSTANCE.moving || ArmorHud.INSTANCE.dragging || movingNotice || dragging != null; }

            private void dragBy(double dx, double dy) {
                if(InspectHud.INSTANCE.moving){InspectHud.INSTANCE.drag(dx,dy);return;}
                if(ArmorHud.INSTANCE.dragging){ArmorHud.INSTANCE.drag(dx,dy);return;}
                if(movingNotice){nx=Math.clamp(nx+(int)Math.round(dx),0,Math.max(0,width-previewW));ny=Math.clamp(ny+(int)Math.round(dy),0,Math.max(0,height-22*size/100));return;}
                if (dragging == null) return;
                if (resizing) {
                    Box box = bounds(dragging);
                    float fit = autoScaleFactor(width, height);
                    setScale(dragging,
                            clampScale(scaleX(dragging) + (float) dx / (box.baseWidth * fit)),
                            clampScale(scaleY(dragging) + (float) dy / (box.baseHeight * fit)));
                    markActivity();
                    
                    return;
                }
                float fit = autoScaleFactor(width, height);
                remainderX += dx / fit;
                remainderY += dy / fit;
                int mx = (int) Math.round(remainderX);
                int my = (int) Math.round(remainderY);
                if (mx == 0 && my == 0) return;
                remainderX -= mx;
                remainderY -= my;
                shiftSelection(mx,my);
            markActivity();
                
            }

            private void endDrag() { movingNotice=false;
                if(InspectHud.INSTANCE.moving){InspectHud.INSTANCE.end();return;}
                if(ArmorHud.INSTANCE.dragging){ArmorHud.INSTANCE.end();return;}
                if(dragging!=null&&moved&&!resizing&&gridEnabled&&!meter(dragging)){
                    int dx=magnet(true),dy=magnet(false);
                    if(gridEnabled&&(dx!=0||dy!=0))shiftSelection(dx,dy);
                    else if(selection.size()==1)snapTowardAnchors(dragging);
                }
                if(!currentLayout().equals(back.peek()))forward.clear();
                dragging = null;
                resizing = false;
                setDragging(false);
                Client.saveConfig();
            }

            private void snapTowardAnchors(Part part) {
                float fit = autoScaleFactor(width, height);
                Box box = bounds(part);
                int[] xTargets = {0, (width - box.width) / 2, width - box.width};
                int xAnchor = nearestAnchor(box.x, xTargets, 9);
                if (xAnchor >= 0) {
                    partAnchorX[part.ordinal()] = xAnchor;
                    Box shifted = bounds(part);
                    changeOffsetX(part, Math.round((xTargets[xAnchor] - shifted.x) / fit));
                } else if (gridEnabled) {
                    int gridX = Math.round(box.x / 16.0f) * 16;
                    if (Math.abs(box.x - gridX) <= 4) changeOffsetX(part, Math.round((gridX - box.x) / fit));
                }

                box = bounds(part);
                int[] yTargets = {0, (height - box.height) / 2, height - box.height};
                int yAnchor = nearestAnchor(box.y, yTargets, 9);
                if (yAnchor >= 0) {
                    partAnchorY[part.ordinal()] = yAnchor;
                    Box shifted = bounds(part);
                    changeOffsetY(part, Math.round((yTargets[yAnchor] - shifted.y) / fit));
                } else if (gridEnabled) {
                    int gridY = Math.round(box.y / 16.0f) * 16;
                    if (Math.abs(box.y - gridY) <= 4) changeOffsetY(part, Math.round((gridY - box.y) / fit));
                }
            }

            private int nearestAnchor(int position, int[] targets, int threshold) {
                int candidate = -1;
                int distance = threshold + 1;
                for (int i = 0; i < targets.length; i++) {
                    int nextDistance = Math.abs(position - targets[i]);
                    if (nextDistance < distance) { candidate = i; distance = nextDistance; }
                }
                return candidate;
            }

            private boolean toggleVisibilityAt(double mouseX, double mouseY) {
                if (isToolbarAt(mouseX, mouseY)) return false;
                Part part = pick(mouseX, mouseY);
                if (part == null) return false;
                select(part,false);
                menuX=Math.clamp((int)mouseX,0,Math.max(0,width-156));
                menuY=Math.clamp((int)mouseY,0,Math.max(0,height-165));
                return true;
            }

            @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
                if(Designer.open){Designer.sync(this);if(Designer.drag!=null)Designer.move(mouseX,mouseY,width,height);Designer.draw(g,true);Designer.controls(g,mouseX,mouseY,width,height);return;}
                if(previewOnly&&page<0){Designer.draw(g,false);return;}
                super.extractRenderState(g, mouseX, mouseY, partialTick);
                if(page>=0){panel(g,mouseX,mouseY);if(activeSaveState<0)saveFeedback(g);return;}
                int w = g.guiWidth(), h = g.guiHeight();
                g.fill(0, 0, w, h, 0x66000000);
                pointerX=mouseX;pointerY=mouseY;
                drawSnapGrid(g);
                for(var part:layers)if(!meter(part))drawPart(g,part,partLabel(part));
                g.nextStratum();
                Part hover=isToolbarAt(mouseX,mouseY)?null:pick(mouseX,mouseY);
                Part front=meter(dragging)?dragging:meter(hover)?hover:meter(selectedPart)?selectedPart:null;
                for(var part:layers)if(meter(part)&&part!=front)drawPart(g,part,partLabel(part));
                if(front!=null){g.nextStratum();drawPart(g,front,partLabel(front));}
                drawSnapGuides(g);
                notice(g,true);
                ArmorHud.INSTANCE.edit(g,false);
                
                if(!isDraggingElement()||InspectHud.INSTANCE.moving)InspectHud.INSTANCE.edit(g,false);
                if(!compactTools()){
                    int panelWidth=Math.max(292,4*colorStride()+6);
                    int start=(w-panelWidth)/2;
                    g.fill(start,40,start+panelWidth,164,0xec000000|Themes.panel());
                    g.outline(start,40,panelWidth,124,Themes.shade(40));
                    drawToolbar(g);
                }
                if(!isDraggingElement()){
                    if(!folded){
                    drawButton(g,4,20,156,16,tr("design.open"),true);
                    drawButton(g,164,20,128,16,tr("meterArrange"),false);
                    drawButton(g,4,2,80,16,tr("settings"),false);
                    drawButton(g,88,2,166,16,tr("barMode")+" "+tr("mode"+mode),false);
                    drawButton(g,256,2,60,16,tr("side.short"),false);
                    }
                    drawButton(g,foldX(),foldY(),w>=408?84:20,16,
                            w>=408?tr(folded?"expand":"collapse"):(folded?"+":"−"),folded);
                }else if(dragging!=null){
                    Box live=bounds(dragging);
                    String coords=partLabel(dragging)+"   "+live.x+", "+live.y+"   "+live.width+" × "+live.height;
                    int cx=(w-font.width(coords))/2,cy=mouseY<30?h-18:4;
                    g.fill(cx-5,cy,cx+font.width(coords)+5,cy+14,0xee101723);
                    g.text(font,coords,cx,cy+3,Themes.accent());
                }
                if(!isDraggingElement()&&menuX<0&&meter(hover)){
                    var b=bounds(hover);
                    String tip=partLabel(hover)+"  ·  "+tr(lockedParts.contains(hover)?"meterLocked":"meterMove");
                    int tw=Math.min(width-4,font.width(tip)+12);
                    int tx=Math.clamp(mouseX-tw/2,2,Math.max(2,width-tw-2));
                    int ty=b.y>=32?b.y-29:Math.min(height-17,b.y+b.height+8);
                    g.nextStratum();
                    g.fill(tx,ty,tx+tw,ty+15,0xf0101924);
                    g.fill(tx,ty,tx+2,ty+15,Themes.accent());
                    g.text(font,font.plainSubstrByWidth(tip,tw-10),tx+6,ty+4,0xfff1f6ff);
                }
                if(!isDraggingElement()&&System.nanoTime()<feedbackUntil){
                    int tw=Math.min(width-4,font.width(feedback)+14);
                    g.nextStratum();
                    g.fill((width-tw)/2,height-20,(width+tw)/2,height-4,0xf0101924);
                    fitLabel(g,feedback,width/2,height-16,tw-6,Themes.accent());
                }else if(!isDraggingElement())saveFeedback(g);
                if(menuX>=0)g.nextStratum();
                context(g);
            }

            private void drawMeter(GuiGraphicsExtractor g,Part part,Box b){
                boolean vertical=switch(part){case HEALTH->healthVertical;case FOOD->foodVertical;default->armorVertical;};
                boolean focus=dragging==part||selection.contains(part)||(!isToolbarAt(pointerX,pointerY)&&pick(pointerX,pointerY)==part);
                int accent=switch(part){case HEALTH->0xffff727c;case FOOD->0xffffba58;default->0xff87caff;};
                if(!isVisible(part))accent=0xff818999;
                g.fill(b.x,b.y,b.x+b.width,b.y+b.height,0xe0101722);
                g.pose().pushMatrix();
                g.pose().translate(b.x,b.y);
                g.pose().scale(b.scaleX,b.scaleY);
                int units=minecraft.player==null?16:switch(part){
                        case HEALTH->(int)Math.ceil(minecraft.player.getHealth());
                        case FOOD->minecraft.player.getFoodData().getFoodLevel();
                        default->minecraft.player.getArmorValue();
                    };
                    boolean shown=isVisible(part);
                try{
                MeterColors.begin(part,minecraft.player);
                for(int i=0;i<10;i++){
                    int x=vertical?0:(part==Part.FOOD?9-i:i)*8;
                    int y=vertical?(9-i)*10:0;
                    boolean filled=shown&&i*2<units,half=units==2*i+1;
                    if(part==Part.HEALTH){
                        g.blitSprite(RenderPipelines.GUI_TEXTURED,HeartIcon.CONTAINER.getSprite(false,false,false),x,y,9,9);
                        if(filled)g.blitSprite(RenderPipelines.GUI_TEXTURED,HeartIcon.NORMAL.getSprite(false,half,false),x,y,9,9);
                    }else if(part==Part.FOOD){
                        g.blitSprite(RenderPipelines.GUI_TEXTURED,FOOD_EMPTY_SPRITE,x,y,9,9);
                        if(filled)g.blitSprite(RenderPipelines.GUI_TEXTURED,half?FOOD_HALF_SPRITE:FOOD_FULL_SPRITE,x,y,9,9);
                    }else g.blitSprite(RenderPipelines.GUI_TEXTURED,filled?(half?ARMOR_HALF_SPRITE:ARMOR_FULL_SPRITE):ARMOR_EMPTY_SPRITE,x,y,9,9);
                }
                }finally{MeterColors.end();}
                g.pose().popMatrix();
                if(focus){
                    g.outline(b.x-1,b.y-1,b.width+2,b.height+2,accent);
                    if(!lockedParts.contains(part)&&(resizing||InputConstants.isKeyDown(InputConstants.KEY_LALT)||InputConstants.isKeyDown(InputConstants.KEY_RALT))){
                        int x=b.x+b.width,y=b.y+b.height;
                        g.fill(x-6,y-2,x+1,y+1,accent);
                        g.fill(x-2,y-6,x+1,y+1,accent);
                    }
                }
                if(lockedParts.contains(part))g.fill(b.x,b.y,b.x+3,b.y+3,0xffffc853);
            }

            private void drawPart(GuiGraphicsExtractor g, Part part, String label) {
                Box box = bounds(part);
                if(skins[part.ordinal()]>0){
                    int skin=skins[part.ordinal()];
                    Extras.panel(g,box.x-2,box.y-2,box.width+4,box.height+4,skin==1?Extras.v:Extras.custom[skin-2]);
                }
                if(meter(part)){
                    drawMeter(g,part,box);
                    return;
                }
                boolean focused=selection.contains(part)||selectedPart==part||dragging==part||
                        (!isToolbarAt(pointerX,pointerY)&&inside(pointerX,pointerY,box.x,box.y,box.width,box.height));
                int color=focused?Themes.accent():0xff8599ae;
                g.fill(box.x, box.y, box.x + box.width, box.y + box.height, focused?0xaa16212d:0x66111a24);
                g.outline(box.x, box.y, box.width, box.height, color);
                if(focused){
                    int size=Math.min(6,Math.min(box.width,box.height)/2);
                    for(int i=0;i<2;i++)for(int j=0;j<2;j++){
                        int x=box.x+i*(box.width-size),y=box.y+j*(box.height-size);
                        g.fill(x,y+j*(size-2),x+size,y+j*(size-2)+2,color);
                        g.fill(x+i*(size-2),y,x+i*(size-2)+2,y+size,color);
                    }
                }
                if(focused||!compactTools()){
                    int tx=Math.clamp(box.x+2,1,Math.max(1,width-font.width(label)-2));
                    int ty=box.y>=12?box.y-10:Math.min(height-10,box.y+box.height+2);
                    g.fill(tx-1,ty-1,tx+font.width(label)+2,ty+9,0xb8111922);
                    g.text(font,label,tx,ty,focused?color:0xffedf3ff);
                }
                g.fill(box.x + box.width - 8, box.y, box.x + box.width, box.y + 8,
                        isVisible(part) ? 0xFF45C875 : 0xFFD84D4D);
                if (lockedParts.contains(part)) g.fill(box.x, box.y, box.x + 6, box.y + 6, 0xFFFFD46A);
                if (part != Part.EFFECTS) {
                    g.fill(box.x + box.width - 6, box.y + box.height - 6, box.x + box.width, box.y + box.height,
                            dragging == part && resizing ? 0xFFFFA333 : 0xFFD6D6D6);
                }
                g.pose().pushMatrix();
                g.pose().translate(box.x, box.y);
                g.pose().scale(box.scaleX, box.scaleY);
                float previousOpacity = activeHudOpacity.get();
                Part previousPart = activeHudPart.get();
                activeHudOpacity.set(previousOpacity * opacity(part) * (isVisible(part) ? 1.0f : 0.28f));
                activeHudPart.set(part);
                switch (part) {
                    case CHAT -> {
                        g.text(font, tr("hud21"), 5, 5, 0xFFE4E4E4);
                        g.text(font, tr("hud22"), 5, 20, 0xFFAAAAAA);
                        g.text(font, tr("hud23"), 5, 34, 0xFFBBBBBB);
                    }
                    case HOTBAR -> drawHotbar(g, 0, 0);
                    case DURABILITY -> drawDurabilityPreview(g);
                    case XP -> drawExperiencePreview(g);
                    case ITEM -> drawItemPreview(g);
                    case EFFECTS -> drawEffectsPreview(g);
                }
                activeHudOpacity.set(previousOpacity);
                if (previousPart == null) activeHudPart.remove(); else activeHudPart.set(previousPart);
                g.pose().popMatrix();
            }

            private void drawSnapGrid(GuiGraphicsExtractor g) {
                if (!gridEnabled) return;
                for (int x = 0; x < width; x += 16) g.fill(x, 0, x + 1, height, 0x1688BFFF);
                for (int y = 0; y < height; y += 16) g.fill(0, y, width, y + 1, 0x1688BFFF);
            }

            private void drawSnapGuides(GuiGraphicsExtractor g) {
                if (dragging == null) return;
                Box box = bounds(dragging);
                int[] xGuides = {0, width / 2, width};
                int[] yGuides = {0, height / 2, height};
                for (int x : xGuides) {
                    int elementX = x == 0 ? 0 : x == width ? width - box.width : (width - box.width) / 2;
                    if (Math.abs(box.x - elementX) <= 9) g.fill(x, 0, x + 1, height, 0xFFFFD46A);
                }
                for (int y : yGuides) {
                    int elementY = y == 0 ? 0 : y == height ? height - box.height : (height - box.height) / 2;
                    if (Math.abs(box.y - elementY) <= 9) g.fill(0, y, width, y + 1, 0xFFFFD46A);
                }
                if (gridEnabled) {
                    int gridX = Math.round(box.x / 16.0f) * 16;
                    int gridY = Math.round(box.y / 16.0f) * 16;
                    if (Math.abs(box.x - gridX) <= 4) g.fill(gridX, 0, gridX + 1, height, 0xFF67D8FF);
                    if (Math.abs(box.y - gridY) <= 4) g.fill(0, gridY, width, gridY + 1, 0xFF67D8FF);
                }
            }

            private void drawHotbar(GuiGraphicsExtractor g, int x, int y) {
                if (minecraft.player == null) return;
                BarStyle.preview(g,x,y,minecraft.player.getInventory().getSelectedSlot(),hotbarVertical);
                for (int slot = 0; slot < 9; slot++) {
                    int sx = hotbarVertical ? x + 2 : x + 1 + slot * 20;
                    int sy = hotbarVertical ? y + 1 + slot * 20 : y + 2;
                    ItemStack stack = minecraft.player.getInventory().getItem(slot);
                    if (!stack.isEmpty()) {
                        g.item(stack, sx + 2, sy + 2);
                        if (stack.getCount() > 1) g.itemDecorations(font, stack, sx + 2, sy + 2);
                    }
                }
                if (hotbarVertical) {
                    int sy = y + 185;
                    ItemStack offhand = minecraft.player.getInventory().getItem(40);
                    if (!offhand.isEmpty()) {
                        g.item(offhand, x + 4, sy + 2);
                        if (offhand.getCount() > 1) g.itemDecorations(font, offhand, x + 4, sy + 2);
                    }
                }
            }

            int colorStride(){return Math.min(100,(width-8)/4);}
            private void fitLabel(GuiGraphicsExtractor g,String label,int center,int y,int available,int color){
                int pixels=font.width(label);
                if(pixels<=available){g.centeredText(font,label,center,y,color);return;}
                float scale=(float)available/pixels;
                g.pose().pushMatrix();
                g.pose().translate(center,y+4*(1-scale));
                g.pose().scale(scale,scale);
                g.centeredText(font,label,0,0,color);
                g.pose().popMatrix();
            }

            private void drawToolbar(GuiGraphicsExtractor g) {
                int y = 44;
                int start = (width - 256) / 2;
                for (int i = 0; i < 3; i++) {
                    drawButton(g, start + i * 36, y, 32, 16, "P" + (i + 1), activeProfile == i + 1);
                }
                drawButton(g, start + 112, y, 72, 16, tr("hud24"), false);
                drawButton(g, start + 192, y, 64, 16, tr("hud25"), false);
                int secondStart = width / 2 - 108;
                drawButton(g, secondStart, 64, 106, 16, hotbarVertical ? tr("hud26") : tr("hud27"), hotbarVertical);
                drawButton(g, secondStart + 110, 64, 106, 16, autoScaleHud ? tr("hud28") : tr("hud29"), autoScaleHud);
                int statusStart = width / 2 - 142;
                drawButton(g, statusStart, 84, 68, 16, xpVertical ? tr("hud30") : tr("hud31"), xpVertical);
                drawButton(g, statusStart + 72, 84, 68, 16, healthVertical ? tr("hud32") : tr("hud33"), healthVertical);
                drawButton(g, statusStart + 144, 84, 68, 16, armorVertical ? tr("hud34") : tr("hud35"), armorVertical);
                drawButton(g, statusStart + 216, 84, 68, 16, foodVertical ? tr("hud36") : tr("hud37"), foodVertical);
                int toolsStart = width / 2 - 130;
                drawButton(g, toolsStart, 104, 124, 16, gridEnabled ? tr("hud38") : tr("hud39"), gridEnabled);
                String lockLabel = selectedPart == null ? tr("hud40") :
                        (lockedParts.contains(selectedPart) ? tr("hud41") : tr("hud42")) + partLabel(selectedPart);
                drawButton(g, toolsStart + 132, 104, 128, 16, lockLabel,
                        selectedPart != null && lockedParts.contains(selectedPart));
                String opacityLabel = selectedPart == null ? tr("hud43")
                        : "" + partLabel(selectedPart) + tr("hud44") + Math.round(opacity(selectedPart) * 100) + "%";
                fitLabel(g,opacityLabel,width/2,124,width-10,0xffe5e5e5);
                int stride=colorStride(),colorsStart=width/2-2*stride;
                drawColorButton(g, colorsStart+0*stride, 144, stride-4, "HUD", interfaceColorIndex);
                drawColorButton(g, colorsStart+1*stride, 144, stride-4, tr("hud45"), healthColorIndex);
                drawColorButton(g, colorsStart+2*stride, 144, stride-4, tr("hud15"), xpColorIndex);
                drawColorButton(g, colorsStart+3*stride, 144, stride-4, tr("hud46"), durabilityColorIndex);
            }

            private String partLabel(Part part) {
                return switch (part) {
                    case HOTBAR -> tr("hud47"); case DURABILITY -> tr("hud48"); case ITEM -> tr("hud49");
                    case XP -> tr("hud50"); case HEALTH -> tr("hud45"); case ARMOR -> tr("hud51");
                    case FOOD -> tr("hud52"); case CHAT -> tr("hud53"); case EFFECTS -> tr("hud54");
                };
            }

            private void drawButton(GuiGraphicsExtractor g, int x, int y, int buttonWidth, int buttonHeight, String label, boolean selected) {
                boolean hover=inside(pointerX,pointerY,x,y,buttonWidth,buttonHeight);
                int bg=Themes.panel();
                boolean light=((bg>>16)*3+((bg>>8)&255)*6+(bg&255))>1350;
                g.fill(x,y,x+buttonWidth,y+buttonHeight,Themes.shade(hover?42:selected?30:15));
                if(selected||hover)g.fill(x,y+buttonHeight-2,x+buttonWidth,y+buttonHeight,Themes.accent());
                fitLabel(g,label,x+buttonWidth/2,y+4,buttonWidth-6,light?0xff0f1921:0xffedf3ff);
            }

            private void drawColorButton(GuiGraphicsExtractor g, int x, int y, int buttonWidth, String role, int colorIndex) {
                int color = role.equals(tr("hud45"))&&MeterColors.customHealth?0xff000000|MeterColors.health:hudColor(colorIndex);
                g.fill(x, y, x + buttonWidth, y + 16, 0xDD252525);
                g.outline(x, y, buttonWidth, 16, color);
                g.fill(x + 4, y + 5, x + 11, y + 12, color);
                String label=color==hudColor(colorIndex)?role+" • "+tr("hud"+colorIndex):role;
                if(font.width(label)>buttonWidth-18)label=role;
                fitLabel(g,label,x+7+buttonWidth/2,y+4,buttonWidth-18,0xffffffff);
            }

            private void drawDurabilityPreview(GuiGraphicsExtractor g) {
                ItemStack held = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getMainHandItem();
                int fill = held.isDamageableItem() ? Math.round(182 * (1.0f - (float) held.getDamageValue() / held.getMaxDamage())) : 124;
                String label = held.isDamageableItem() ? (held.getMaxDamage() - held.getDamageValue()) + " / " + held.getMaxDamage() : "140 / 250";
                g.centeredText(font, label, 91, 0, 0xFFFFFFFF);
                g.fill(0, 13, 182, 18, 0xAA1A120B);
                g.fill(0, 13, fill, 18, hudColor(durabilityColorIndex));
            }

            private void drawExperiencePreview(GuiGraphicsExtractor g) {
                if (xpVertical) {
                    g.centeredText(font, minecraft.player == null ? "5" : Integer.toString(minecraft.player.experienceLevel), 20, 0, 0xFFFFFFFF);
                    g.fill(17, 12, 23, 182, 0xFF151515);
                    float progress = minecraft.player == null ? 0.45f : minecraft.player.experienceProgress;
                    int fill = Math.round(170 * progress);
                    if (fill > 0) g.fill(17, 182 - fill, 23, 182, hudColor(xpColorIndex));
                    return;
                }
                g.centeredText(font, minecraft.player == null ? tr("hud55") : tr("hud56") + minecraft.player.experienceLevel, 91, 0, 0xFFFFFFFF);
                g.fill(0, 11, 182, 16, 0xFF151515);
                float progress = minecraft.player == null ? 0.45f : minecraft.player.experienceProgress;
                g.fill(0, 11, Math.round(182 * progress), 16, hudColor(xpColorIndex));
            }

            private void drawItemPreview(GuiGraphicsExtractor g) {
                ItemStack held = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getMainHandItem();
                if (held.isEmpty()) held = new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE);
                g.item(held, 3, 3);
                if (held.getCount() > 1) g.itemDecorations(font, held, 3, 3);
            }

            private void drawEffectsPreview(GuiGraphicsExtractor g) {
                for (int i = 0; i < 3; i++) {
                    int x = 100 - (i + 1) * 25;
                    g.fill(x, 0, x + 24, 24, 0xFF292929);
                    g.fill(x + 6, 6, x + 18, 18, 0xFF74A84A);
                }
                for (int i = 0; i < 2; i++) {
                    int x = 100 - (i + 1) * 25;
                    g.fill(x, 26, x + 24, 50, 0xFF292929);
                    g.fill(x + 6, 32, x + 18, 44, 0xFFD05D53);
                }
            }

            private static float scaleX(Part part) {
                return switch (part) {
                    case HOTBAR -> hotbarScaleX; case DURABILITY -> durabilityScaleX; case ITEM -> itemScaleX;
                    case XP -> xpScaleX; case HEALTH -> healthScaleX; case ARMOR -> armorScaleX;
                    case FOOD -> foodScaleX; case CHAT -> chatScaleX;
                    case EFFECTS -> 1.0f;
                };
            }

            private static float scaleY(Part part) {
                return switch (part) {
                    case HOTBAR -> hotbarScaleY; case DURABILITY -> durabilityScaleY; case ITEM -> itemScaleY;
                    case XP -> xpScaleY; case HEALTH -> healthScaleY; case ARMOR -> armorScaleY;
                    case FOOD -> foodScaleY; case CHAT -> chatScaleY;
                    case EFFECTS -> 1.0f;
                };
            }

            private void setScale(Part part, float sx, float sy) {
                switch (part) {
                    case HOTBAR -> { hotbarScaleX=sx; hotbarScaleY=sy; }
                    case DURABILITY -> { durabilityScaleX=sx; durabilityScaleY=sy; }
                    case ITEM -> { itemScaleX=sx; itemScaleY=sy; }
                    case XP -> { xpScaleX=sx; xpScaleY=sy; }
                    case HEALTH -> { healthScaleX=sx; healthScaleY=sy; }
                    case ARMOR -> { armorScaleX=sx; armorScaleY=sy; }
                    case FOOD -> { foodScaleX=sx; foodScaleY=sy; }
                    case CHAT -> { chatScaleX=sx; chatScaleY=sy; }
                    case EFFECTS -> { }
                }
            }

            private float clampScale(float value) { return Math.max(0.5f, Math.min(3.0f, value)); }

            Box bounds(Part part) {
                return geometry(part,width,height);
            }
            private static Box geometry(Part part,int w,int h){
                float fit=autoScaleFactor(w,h);
                float sx=scaleX(part)*fit, sy=scaleY(part)*fit;
                Box base = switch (part) {
                    case HOTBAR -> hotbarVertical
                            ? new Box(Math.round(w/2f+xOffset*fit-12*sx), Math.round(h/2f+yOffset*fit-103*sy), 24, 206, sx, sy)
                            : new Box(Math.round(w/2f+xOffset*fit-91*sx), Math.round(h-11+yOffset*fit-12*sy), 182, 24, sx, sy);
                    case DURABILITY -> new Box(Math.round((w-182)/2f+durabilityX*fit), Math.round(h-43+durabilityY*fit-13*sy), 182, 18, sx, sy);
                    case ITEM -> new Box(Math.round(w/2f+itemX*fit-3*sx), Math.round(h-22+itemY*fit-3*sy), 23, 23, sx, sy);
                    case XP -> xpVertical
                            ? new Box(Math.round(w/2f+xpX*fit-20*sx), Math.round(h-32+xpY*fit-182*sy), 40, 182, sx, sy)
                            : new Box(Math.round(w/2f+xpX*fit-91*sx), Math.round(h-32+xpY*fit-11*sy), 182, 19, sx, sy);
                    case HEALTH -> healthVertical
                            ? new Box(Math.round(w/2-91+healthX*fit), Math.round(h-39+healthY*fit-100*sy), 15, 100, sx, sy)
                            : new Box(Math.round(w/2-91+healthX*fit), Math.round(h-39+healthY*fit), 81, 10, sx, sy);
                    case ARMOR -> armorVertical
                            ? new Box(Math.round(w/2-74+armorX*fit), Math.round(h-49+armorY*fit-100*sy), 12, 100, sx, sy)
                            : new Box(Math.round(w/2-91+armorX*fit), Math.round(h-49+armorY*fit), 81, 10, sx, sy);
                    case FOOD -> foodVertical
                            ? new Box(Math.round(w/2+25+foodX*fit), Math.round(h-39+foodY*fit-100*sy), 12, 100, sx, sy)
                            : new Box(Math.round(w/2+10+foodX*fit), Math.round(h-39+foodY*fit), 81, 10, sx, sy);
                    case CHAT -> new Box(Math.round(8+chatX*fit), Math.round(h-40+chatY*fit-44*sy), 174, 44, sx, sy);
                    case EFFECTS -> new Box(Math.round(w-100*fit+effectsX*fit), Math.round(1+effectsY*fit), 100, 56, sx, sy);
                };
                return new Box(base.x + Math.round(anchorShiftX(part, w, base.width)),
                        base.y + Math.round(anchorShiftY(part, h, base.height)),
                        base.baseWidth, base.baseHeight, base.scaleX, base.scaleY);
            }

            private Part pick(double mx, double my) {
                for(var part:layers.reversed())if(meter(part)){
                    Box b=bounds(part);
                    if(mx>=b.x&&mx<b.x+b.width&&my>=b.y&&my<b.y+b.height)return part;
                }
                for(var part:layers.reversed()){
                    if(meter(part))continue;
                    Box b=bounds(part);
                    if (inside(mx,my,b.x,b.y,b.width,b.height)) return part;
                }
                return null;
            }
            private boolean inside(double x,double y,int bx,int by,int bw,int bh) { return x>=bx&&x<=bx+bw&&y>=by&&y<=by+bh; }
            @Override public boolean charTyped(net.minecraft.client.input.CharacterEvent event){
                if(!Designer.open)return super.charTyped(event);
                if(Designer.typing){Designer.sync(this);Designer.field.charTyped(event);}
                return true;
            }
            @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
                if(Designer.open){
                    Designer.sync(this);
                    if(Designer.drag!=null)return true;
                    if(e.button()!=InputConstants.MOUSE_BUTTON_LEFT){
                        if(e.button()==InputConstants.MOUSE_BUTTON_RIGHT&&!Designer.typing&&!Designer.deleting){Designer.click(e.x(),e.y(),e.button());Designer.sync(this);}
                        return true;
                    }
                    if(Designer.typing&&Designer.field.isMouseOver(e.x(),e.y()))Designer.field.onClick(e,doubleClick);
                    else if(!Designer.controls(null,e.x(),e.y(),width,height)){
                        Designer.click(e.x(),e.y(),e.button());setDragging(Designer.drag!=null);
                    }
                    Designer.sync(this);
                    return true;
                }
                if(page<0&&!folded&&!previewOnly&&e.button()==InputConstants.MOUSE_BUTTON_LEFT&&inside(e.x(),e.y(),164,20,128,16)){separateMeters();return true;}
                if(page<0&&!folded&&!previewOnly&&e.button()==InputConstants.MOUSE_BUTTON_LEFT&&inside(e.x(),e.y(),4,20,156,16)){Designer.start();return true;}
                if(page>=0){
                    if(e.button()==InputConstants.MOUSE_BUTTON_LEFT&&!searchClick(e,doubleClick))panel(null,e.x(),e.y());
                    return true;
                }
                if(!folded&&e.button()==InputConstants.MOUSE_BUTTON_LEFT&&inside(e.x(),e.y(),256,2,60,16)){openSettings();page=9;return true;}
                if(!folded&&e.button()==InputConstants.MOUSE_BUTTON_LEFT&&inside(e.x(),e.y(),4,2,80,16)){openSettings();return true;}
                if(!folded&&e.button()==InputConstants.MOUSE_BUTTON_LEFT&&inside(e.x(),e.y(),88,2,166,16)){
                    mode=(mode+1)%3;clearDynamic();markActivity();saveConfig();return true;
                }
                if (e.button() == InputConstants.MOUSE_BUTTON_LEFT && handleToolbarClick(e.x(), e.y())) return true;
                if (e.button() == InputConstants.MOUSE_BUTTON_LEFT && beginDrag(e.x(), e.y())) return true;
                return super.mouseClicked(e,doubleClick);
            }

            private boolean handleToolbarClick(double mouseX, double mouseY) {
                if(onFold(mouseX,mouseY)){folded=!folded;return true;}
                if(folded)return false;
                int y = 44;
                int start = (width - 256) / 2;
                if (mouseY >= y && mouseY < y + 16) {
                    for (int i = 0; i < 3; i++) {
                        if (inside(mouseX, mouseY, start + i * 36, y, 32, 16)) {
                            switchProfile(i);
                            return true;
                        }
                    }
                    if (inside(mouseX, mouseY, start + 112, y, 72, 16)) {
                        layoutProfiles[activeProfile - 1] = currentLayout();
                        saveConfig();
                        return true;
                    }
                    if (inside(mouseX, mouseY, start + 192, y, 64, 16)) {
                        resetPositions();
                        return true;
                    }
                }
                int secondStart = width / 2 - 108;
                if (inside(mouseX, mouseY, secondStart, 64, 106, 16)) {
                    hotbarVertical = !hotbarVertical;
                    saveConfig();
                    return true;
                }
                if (inside(mouseX, mouseY, secondStart + 110, 64, 106, 16)) {
                    autoScaleHud = !autoScaleHud;
                    saveConfig();
                    return true;
                }
                int statusStart = width / 2 - 142;
                if (mouseY >= 84 && mouseY < 100) {
                    for (int i = 0; i < 4; i++) {
                        if (!inside(mouseX, mouseY, statusStart + i * 72, 84, 68, 16)) continue;
                        switch (i) {
                            case 0 -> xpVertical = !xpVertical;
                            case 1 -> healthVertical = !healthVertical;
                            case 2 -> armorVertical = !armorVertical;
                            case 3 -> foodVertical = !foodVertical;
                        }
                        saveConfig();
                        return true;
                    }
                }
                int toolsStart = width / 2 - 130;
                if (inside(mouseX, mouseY, toolsStart, 104, 124, 16)) {
                    gridEnabled = !gridEnabled;saveConfig();
                    return true;
                }
                if (inside(mouseX, mouseY, toolsStart + 132, 104, 128, 16)) {
                    if (selectedPart != null) {
                        if (!lockedParts.add(selectedPart)) lockedParts.remove(selectedPart);
                        saveConfig();
                    }
                    return true;
                }
                int stride=colorStride(),colorsStart=width/2-2*stride;
                if (mouseY >= 144 && mouseY < 160) {
                    for (int i = 0; i < 4; i++) {
                        if (!inside(mouseX, mouseY, colorsStart + i * stride, 144, stride-4, 16)) continue;
                        int next = switch (i) {
                            case 0 -> interfaceColorIndex;
                            case 1 -> healthColorIndex;
                            case 2 -> xpColorIndex;
                            default -> durabilityColorIndex;
                        };
                        next = (next + 1) % HUD_COLORS.length;
                        switch (i) {
                            case 0 -> interfaceColorIndex = next;
                            case 1 -> {healthColorIndex=next; MeterColors.customHealth=true; MeterColors.health=hudColor(next)&0xffffff;}
                            case 2 -> xpColorIndex = next;
                            case 3 -> durabilityColorIndex = next;
                        }
                        saveConfig();
                        return true;
                    }
                }
                return false;
            }

            private boolean isToolbarAt(double mouseX, double mouseY) {
                if(onFold(mouseX,mouseY)||!folded&&inside(mouseX,mouseY,4,20,288,16))return true;
                if(compactTools())return false;
                int span=Math.max(292,4*colorStride()+6);
                if(inside(mouseX,mouseY,(width-span)/2,40,span,124))return true;
                int start = (width - 256) / 2;
                if (inside(mouseX, mouseY, start, 44, 256, 16)) return true;
                int secondStart = width / 2 - 108;
                return inside(mouseX, mouseY, secondStart, 64, 216, 16)
                        || inside(mouseX, mouseY, width / 2 - 142, 84, 284, 16)
                        || inside(mouseX, mouseY, width / 2 - 130, 104, 260, 16)
                        || inside(mouseX, mouseY, width/2-2*colorStride(), 144, 4*colorStride(), 16);
            }
            @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
                if(Designer.open){Designer.move(e.x(),e.y(),width,height);return true;}
                if (page>=0) return dragMenu(e.x(),e.y());
                if (dragging == null) return super.mouseDragged(e,dx,dy);
                if(resizing)dragBy(dx,dy);else moveTo(e.x(),e.y()); return true;
            }
            @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
                if(Designer.open){
                    if(!Designer.typing&&!Designer.deleting&&Designer.drag==null&&Designer.selected!=null&&Designer.selected.builtIn<0){Designer.selected.scale=Math.clamp(Designer.selected.scale+5*(int)Math.signum(scrollY),50,250);saveConfig();}
                    return true;
                }
                if(page>=0)return scrollMenu(mouseX,mouseY,scrollY);
                if(!isToolbarAt(mouseX,mouseY)&&InspectHud.INSTANCE.hit(mouseX,mouseY)){
                    InspectHud.INSTANCE.zoom(scrollY);return true;
                }
                if(!isToolbarAt(mouseX,mouseY)&&ArmorHud.INSTANCE.zoomAt(mouseX,mouseY,scrollY)){
                    return true;
                }
                if (isToolbarAt(mouseX, mouseY)) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
                Part part = pick(mouseX, mouseY);
                if (part == null || scrollY == 0) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
                remember();forward.clear();select(part,false);
                partOpacity[part.ordinal()] = Math.max(0.10f, Math.min(1.0f,
                        partOpacity[part.ordinal()] + (scrollY > 0 ? 0.05f : -0.05f)));
                Client.saveConfig();
                return true;
            }
            @Override public boolean mouseReleased(MouseButtonEvent e) { if(Designer.open){if(e.button()==InputConstants.MOUSE_BUTTON_LEFT){Designer.release(false);setDragging(false);}return true;} if(page>=0) return releaseMenu(); if(e.button()!=InputConstants.MOUSE_BUTTON_LEFT)return true; moveTo(e.x(),e.y());endDrag(); return true; }
            @Override public boolean keyPressed(KeyEvent e) { if(Designer.open){Designer.sync(this);Designer.key(e);if(Designer.drag==null)setDragging(false);Designer.sync(this);return true;} if(page>=0)return menuKey(e); if(toggleEditor.matches(e)){onClose();return true;} if(e.key()==InputConstants.KEY_D&&!isDraggingElement()){Designer.start();return true;} if(shortcutHud(e))return true; if(e.key()==InputConstants.KEY_TAB){folded=!folded;return true;} if (e.key()==InputConstants.KEY_ESCAPE) { onClose(); return true; } return super.keyPressed(e); }
        }
    }
}































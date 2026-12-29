package ru.codex.inventoryfade;

import java.lang.reflect.Proxy;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.loader.api.FabricLoader;

final class AppleSkinCompat {
    private AppleSkinCompat(){}

    // AppleSkin is optional. Its overlay event is the only hook we need.
    @SuppressWarnings("unchecked")
    static void register(){
        if(!FabricLoader.getInstance().isModLoaded("appleskin"))return;
        try{
            Class<?> type=Class.forName("squeek.appleskin.api.event.HUDOverlayEvent$Saturation");
            Class<?> handler=Class.forName("squeek.appleskin.api.handler.EventHandler");
            var canceled=type.getField("isCanceled");
            var event=(Event<Object>)type.getField("EVENT").get(null);
            event.register(Proxy.newProxyInstance(handler.getClassLoader(),new Class<?>[]{handler},(proxy,method,args)->{
                return switch(method.getName()){
                    case "interact" -> {
                        if(MeterColors.saturation)canceled.setBoolean(args[0],true);
                        yield null;
                    }
                    case "equals" -> proxy==args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "InterfaceFlow saturation";
                    default -> null;
                };
            }));
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){
            System.getLogger("InterfaceFlow").log(System.Logger.Level.WARNING,"AppleSkin overlay API unavailable",ex);
        }
    }
}

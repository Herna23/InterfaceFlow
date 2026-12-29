package ru.codex.inventoryfade;
public class Runner implements net.fabricmc.api.ClientModInitializer {
    public void onInitializeClient(){
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc->Playtest.tick());
    }
}

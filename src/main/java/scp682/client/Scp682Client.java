package scp682.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import scp682.Scp682Mod;

public class Scp682Client implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(Scp682Mod.SCP682, Scp682Renderer::new);
    }
}

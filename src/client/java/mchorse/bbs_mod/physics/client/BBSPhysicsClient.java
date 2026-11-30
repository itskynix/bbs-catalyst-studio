package mchorse.bbs_mod.physics.client;

import mchorse.bbs_mod.api.client.events.FilmEvents;
import mchorse.bbs_mod.physics.client.scene.FilmScenes;
import mchorse.bbs_mod.physics.engine.JoltEngine;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

public class BBSPhysicsClient implements ClientModInitializer
{
    @Override
    public void onInitializeClient()
    {
        JoltEngine.available();
        mchorse.bbs_mod.physics.client.ragdoll.PhysicsDeaths.init();

        PhysicsApiIntegration.register();
        FilmEvents.CREATED.register(FilmScenes::onSetup);
        FilmEvents.TICK_AFTER.register(FilmScenes::onTick);
        FilmEvents.RENDER_AFTER.register(FilmScenes::onRender);
        FilmEvents.SHUTDOWN.register(FilmScenes::onShutdown);

        WorldRenderEvents.START.register((context) -> FilmScenes.onFrame());

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> FilmScenes.clear());
    }
}

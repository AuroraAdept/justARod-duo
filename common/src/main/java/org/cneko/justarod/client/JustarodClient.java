package org.cneko.justarod.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import org.cneko.justarod.ascaris.AscarisHost;
import org.cneko.justarod.client.ascaris.AscarisClientState;
import org.cneko.justarod.client.ascaris.AscarisHud;
import org.cneko.justarod.client.ascaris.AscarisRenderer;
import org.cneko.justarod.client.event.BodyClientEvents;
import org.cneko.justarod.client.gui.AbdomenScanScreen;
import org.cneko.justarod.client.maggot.MaggotClientState;
import org.cneko.justarod.client.maggot.MaggotClingScreen;
import org.cneko.justarod.client.maggot.MaggotHud;
import org.cneko.justarod.client.maggot.MaggotRenderer;
import org.cneko.justarod.client.renderer.AscarisCoelomocyteRenderer;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.packet.XRayScanScreenPayload;

public final class JustarodClient {
    public static void init() {
        EntityRendererRegistry.register(JREntities.ASCARIS, AscarisRenderer::new);
        EntityRendererRegistry.register(JREntities.ASCARIS_COELOMOCYTE, AscarisCoelomocyteRenderer::new);
        EntityRendererRegistry.register(JREntities.MAGGOT, MaggotRenderer::new);
        JRKeyBindings.init();
        BodyClientEvents.init();
        AscarisClientState.init();
        AscarisHud.init();
        MaggotClientState.init();
        MaggotHud.init();

        ClientPlayNetworking.registerGlobalReceiver(XRayScanScreenPayload.ID, (payload, context) ->
                context.client().execute(() -> {
                    var client = context.client();
                    if (client.level != null && client.level.getEntity(payload.targetEntityId())
                            instanceof net.minecraft.world.entity.player.Player player && player instanceof AscarisHost) {
                        client.setScreen(new AbdomenScanScreen(player));
                    }
                }));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (JRKeyBindings.CLING_KEY.consumeClick()) {
                if (client.player != null && client.screen == null && MaggotClientState.countLocalClinging(client.player) > 0) {
                    client.setScreen(new MaggotClingScreen(-1));
                }
            }
        });
    }
}

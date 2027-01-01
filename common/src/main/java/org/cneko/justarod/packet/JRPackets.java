package org.cneko.justarod.packet;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

public class JRPackets {
    public static void init(){
        PayloadTypeRegistry.clientboundPlay().register(XRayScanScreenPayload.ID, XRayScanScreenPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(BodyTravelPayload.ID, BodyTravelPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(AscarisVisualEventPayload.ID, AscarisVisualEventPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AscarisActionPayload.ID, AscarisActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MaggotVisualEventPayload.ID, MaggotVisualEventPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(MaggotActionPayload.ID, MaggotActionPayload.CODEC);
    }
}

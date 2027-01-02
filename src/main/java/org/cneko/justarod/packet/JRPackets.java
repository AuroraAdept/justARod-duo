package org.cneko.justarod.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.client.JustarodClient;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.maggot.MaggotClingController;

import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

public final class JRPackets {
    private static final String PROTOCOL = "3";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "play"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private JRPackets() {}

    public static void init() {
        clientbound(0, XRayScanScreenPayload.class, XRayScanScreenPayload::write, XRayScanScreenPayload::read);
        clientbound(1, AscarisVisualEventPayload.class, AscarisVisualEventPayload::write, AscarisVisualEventPayload::read);
        clientbound(2, MaggotVisualEventPayload.class, MaggotVisualEventPayload::write, MaggotVisualEventPayload::read);
        serverbound(JRConfig::ascarisEnabled, 3, BodyTravelPayload.class, BodyTravelPayload::write, BodyTravelPayload::read, BodyWorld::handleTravel);
        serverbound(JRConfig::ascarisEnabled, 4, AscarisActionPayload.class, AscarisActionPayload::write, AscarisActionPayload::read, AscarisInfectionController::handleAction);
        serverbound(JRConfig::maggotEnabled, 5, MaggotActionPayload.class, MaggotActionPayload::write, MaggotActionPayload::read, MaggotClingController::handle);
        clientbound(6, CockroachVisualEventPayload.class, CockroachVisualEventPayload::write, CockroachVisualEventPayload::read);
        serverbound(JRConfig::roachEnabled, 7, RoachInputPayload.class, RoachInputPayload::write, RoachInputPayload::read, RoachInputPayload::handle);
        clientbound(8, ModuleSettingsPayload.class, ModuleSettingsPayload::write, ModuleSettingsPayload::read);
    }

    private static <T> void serverbound(BooleanSupplier active, int id, Class<T> type,
                                        BiConsumer<T, FriendlyByteBuf> write, Function<FriendlyByteBuf, T> read,
                                        BiConsumer<ServerPlayer, T> receiver) {
        CHANNEL.messageBuilder(type, id, NetworkDirection.PLAY_TO_SERVER)
                .encoder(write).decoder(read).consumerMainThread((payload, context) -> {
                    ServerPlayer sender = context.get().getSender();
                    if (active.getAsBoolean() && sender != null && sender.isAlive()) receiver.accept(sender, payload);
                }).add();
    }

    private static <T> void clientbound(int id, Class<T> type, BiConsumer<T, FriendlyByteBuf> write,
                                        Function<FriendlyByteBuf, T> read) {
        CHANNEL.messageBuilder(type, id, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(write).decoder(read).consumerMainThread((payload, context) ->
                        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> JustarodClient.receive(payload))).add();
    }

    public static void send(ServerPlayer player, Object payload) {
        if (player.connection != null) CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
    }

    public static void sendToServer(Object payload) {
        CHANNEL.sendToServer(payload);
    }
}

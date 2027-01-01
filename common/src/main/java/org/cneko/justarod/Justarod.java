package org.cneko.justarod;

import org.cneko.justarod.ascaris.AscarisInfectionController;
import org.cneko.justarod.block.JRBlockEntities;
import org.cneko.justarod.block.JRBlocks;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.command.JRCommands;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.maggot.MaggotClingController;
import org.cneko.justarod.maggot.MaggotCookingController;
import org.cneko.justarod.maggot.MaggotEcologyController;
import org.cneko.justarod.packet.JRPackets;
import org.cneko.justarod.scale.CuteScaleController;

public final class Justarod {
    public static final String MODID = "justarod";

    public static void init() {
        JRConfig.load();
        JRBlocks.init();
        JRBlockEntities.init();
        JRItems.init();
        JREffects.init();
        JRAttributes.init();
        JREntities.init();
        JRPackets.init();
        JRCommands.init();
        BodyWorld.init();
        AscarisInfectionController.init();
        MaggotEcologyController.init();
        MaggotCookingController.init();
        MaggotClingController.init();
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> CuteScaleController.onPlayerRemoved(handler.player.getUUID()));
    }
}

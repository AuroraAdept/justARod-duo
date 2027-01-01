package org.cneko.justarod.client.event;

import org.cneko.justarod.packet.JRPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.body.BodyWorld;
import org.cneko.justarod.client.JRKeyBindings;
import org.cneko.justarod.client.screen.BodyEntryScreen;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.packet.BodyTravelPayload;
import org.cneko.justarod.scale.CuteScaleController;
import java.util.UUID;

public final class BodyClientEvents {
    private BodyClientEvents() { }

    public static void interact(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific event) {
        var world = event.getLevel();
        var player = event.getEntity();
        var hand = event.getHand();
        var entity = event.getTarget();
        if (!world.isClientSide || hand != InteractionHand.MAIN_HAND || entity == player) {
            return;
        }
        boolean holdingInfiltrator = player.getItemInHand(hand).is(JRItems.BODY_INFILTRATOR)
                || player.getOffhandItem().is(JRItems.BODY_INFILTRATOR);
        if (entity instanceof AscarisEntity ascaris) {
            if (holdingInfiltrator) {
                JRPackets.sendToServer(new BodyTravelPayload(ascaris.getUUID(), BodyWorld.ANYWHERE));
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
            boolean ownedByPlayer = ascaris.isTame() && ascaris.isOwnedBy(player);
            boolean canSneakEnter = !ownedByPlayer || CuteScaleController.isSmallEnoughForChest(player);
            if (player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty() && canSneakEnter) {
                Minecraft.getInstance().setScreen(new BodyEntryScreen(ascaris.getUUID(), ascaris.getDisplayName()));
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
        }
    }

    public static void tick(Minecraft client) {
        while (JRKeyBindings.BODY_EXIT_KEY.consumeClick()) {
            if (client.level != null && client.level.dimension().equals(BodyWorld.DIMENSION)) {
                JRPackets.sendToServer(new BodyTravelPayload(new UUID(0, 0), BodyTravelPayload.EXIT));
            }
        }
    }
}

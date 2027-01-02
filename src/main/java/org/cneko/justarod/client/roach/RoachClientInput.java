package org.cneko.justarod.client.roach;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.packet.JRPackets;
import org.cneko.justarod.packet.RoachInputPayload;
import org.cneko.justarod.roach.CockroachEntity;
import org.cneko.justarod.roach.RoachInput;

@Mod.EventBusSubscriber(modid = Justarod.MODID, value = Dist.CLIENT)
public final class RoachClientInput {
    private static LocalPlayer session;
    private static int target = -1;
    private static RoachInput last = RoachInput.EMPTY;
    private static int refresh;

    private RoachClientInput() {}

    public static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (session != player) logout();
        if (player == null || mc.level == null || mc.getConnection() == null) {
            logout();
            return;
        }
        session = player;
        int id = -1;
        if (player.isAlive() && !player.isSpectator()) {
            int lock = CockroachClientState.lockingEntityId();
            if (player.getVehicle() instanceof CockroachEntity mount && RoachInput.controls(player, mount)) {
                id = mount.getId();
            } else if (lock >= 0 && mc.level.getEntity(lock) instanceof CockroachEntity source
                    && RoachInput.controls(player, source)) {
                id = lock;
            }
        }
        if (target != id) {
            if (!last.equals(RoachInput.EMPTY)) send(RoachInput.EMPTY);
            target = id;
        }
        if (id < 0) return;

        // Read mappings directly so that Shift survives the passenger movement code.
        Options keys = mc.options;
        RoachInput input = mc.screen == null && !mc.isPaused()
                ? new RoachInput(keys.keyUp.isDown(), keys.keyDown.isDown(), keys.keyLeft.isDown(),
                        keys.keyRight.isDown(), keys.keyJump.isDown(), keys.keyShift.isDown(), keys.keySprint.isDown())
                : RoachInput.EMPTY;
        if (!input.equals(last) || (!input.equals(RoachInput.EMPTY) && --refresh <= 0)) send(input);
    }

    private static void send(RoachInput input) {
        JRPackets.sendToServer(new RoachInputPayload(target, input));
        last = input;
        refresh = RoachInput.REFRESH_TICKS;
    }

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!JRConfig.roachEnabled()) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && RoachInput.isAscending(player) && (event.isAttack() || event.isUseItem())) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    public static void logout() {
        session = null;
        target = -1;
        last = RoachInput.EMPTY;
        refresh = 0;
    }
}

package org.cneko.justarod.roach;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.config.JRConfig;
import org.jetbrains.annotations.Nullable;

/** 1.20.1 normally sends passenger movement only, so a standing wing lock needs its own input. */
public record RoachInput(boolean forward, boolean backward, boolean left, boolean right,
                         boolean jump, boolean shift, boolean sprint) {
    public static final RoachInput EMPTY = new RoachInput(false, false, false, false, false, false, false);
    public static final int REFRESH_TICKS = 5;

    /** Transient state on the player, never copied to another login or saved to NBT. */
    public interface Holder {
        @Nullable Sample justarod$getRoachInput();
        void justarod$setRoachInput(@Nullable Sample sample);
    }

    public record Sample(@Nullable CockroachEntity source, RoachInput keys, int tick) {
        public boolean valid(Player player) {
            return player.isAlive() && !player.isSpectator() && player.tickCount - tick < REFRESH_TICKS * 4
                    && (source == null || controls(player, source));
        }
    }

    public static RoachInput get(Player player) {
        Sample sample = ((Holder) player).justarod$getRoachInput();
        return sample != null && sample.valid(player) ? sample.keys : EMPTY;
    }

    /** Server-side input injection for scripted players, without a network session. */
    public static void set(ServerPlayer player, RoachInput input) {
        ((Holder) player).justarod$setRoachInput(input.equals(EMPTY) ? null : new Sample(null, input, player.tickCount));
    }

    public static void receive(ServerPlayer sender, int entityId, RoachInput input) {
        Holder holder = (Holder) sender;
        if (input.equals(EMPTY)) {
            // A release can arrive just after dismount. Never clear a newer interaction.
            Sample current = holder.justarod$getRoachInput();
            if (current != null && current.source != null && current.source.getId() == entityId) {
                holder.justarod$setRoachInput(null);
            }
        } else if (sender.isAlive() && !sender.isSpectator()
                && sender.level().getEntity(entityId) instanceof CockroachEntity source && controls(sender, source)) {
            holder.justarod$setRoachInput(new Sample(source, input, sender.tickCount));
        }
    }

    public static boolean controls(Player player, CockroachEntity source) {
        if (!JRConfig.roachEnabled() || !source.isAlive() || source.level() != player.level() || !source.isTame()
                || !player.getUUID().equals(source.getOwnerUUID())) return false;
        if (player.getVehicle() == source && source.getFirstPassenger() == player) {
            return source.isCarryingPlayer() || source.isLapPillowActive()
                    || source.isRestingOnOwnerLap() || source.isYandereSkyDropAscending();
        }
        return !player.isPassenger() && source.isYandereLocking(player) && source.distanceToSqr(player) <= 144.0;
    }

    public static boolean isAscending(Player player) {
        return JRConfig.roachEnabled() && player.getVehicle() instanceof CockroachEntity source
                && source.isYandereSkyDropAscending();
    }
}

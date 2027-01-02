package org.cneko.justarod.test;

import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import org.cneko.justarod.ascaris.AscarisEntity;
import org.cneko.justarod.client.gui.JRConfigScreen;
import org.cneko.justarod.client.maggot.MaggotClientState;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.maggot.LiveMaggotBowlItem;
import org.cneko.justarod.maggot.MaggotAccidents;
import org.cneko.justarod.maggot.MaggotEntity;
import org.cneko.justarod.packet.JRPackets;
import org.cneko.justarod.packet.MaggotVisualEventPayload;
import org.cneko.justarod.scale.CuteScaleController;

import java.util.Objects;

/** Exercise real packets, off-screen eye passes and renderer state shared by multiple entities. */
public final class DuoClientGameTests {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private record SetUp(int host, int clean, int dark) {}

    public void runTest(ClientGameTestContext ctx) {
        SetUp ids = ctx.computeOnServer(server -> {
            var level = server.overworld();
            var player = server.getPlayerList().getPlayers().get(0);
            player.setGameMode(GameType.CREATIVE);
            level.setDayTime(4500);
            player.getInventory().clearContent();
            for (int x = -10; x <= 10; ++x) {
                for (int z = -10; z <= 10; ++z) {
                    level.setBlockAndUpdate(new BlockPos(x, 79, z),
                            ((Math.abs(x) <= 3 && Math.abs(z) <= 5) ? Blocks.CHERRY_PLANKS : Blocks.GRASS_BLOCK).defaultBlockState());
                }
            }
            // Mark the four directions so the rear and panorama captures can be distinguished.
            for (int i = 0; i < 4; i++) {
                int x = i == 1 ? -6 : i == 3 ? 6 : 0;
                int z = i == 0 ? 6 : i == 2 ? -9 : -3;
                var marker = switch (i) {
                    case 0 -> Blocks.OAK_LOG;
                    case 1 -> Blocks.EMERALD_BLOCK;
                    case 2 -> Blocks.GOLD_BLOCK;
                    default -> Blocks.DIAMOND_BLOCK;
                };
                for (int y = 80; y < 83; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), marker.defaultBlockState());
            }
            player.connection.teleport(0.5, 80, -3.5, 0f, 14f);
            var host = level.getEntitiesOfClass(AscarisEntity.class, player.getBoundingBox().inflate(18)).get(0);
            host.moveTo(0.5, 80, 0.1, 180, 0);
            host.setYHeadRot(180);
            host.setYBodyRot(180);
            host.setNoAi(true);
            MaggotEntity clean = Objects.requireNonNull(JREntities.MAGGOT.create(level));
            clean.moveTo(1.85, 80, -0.3, 180, 0);
            clean.setYHeadRot(180);
            clean.setYBodyRot(180);
            clean.setVariant(MaggotEntity.VARIANT_ARTIFICIAL);
            clean.setNoAi(true);
            level.addFreshEntity(clean);
            var dark = Objects.requireNonNull(JREntities.MAGGOT.create(level));
            dark.moveTo(-0.85, 80, -0.3, 180, 0);
            dark.setYHeadRot(180);
            dark.setYBodyRot(180);
            dark.setVariant(MaggotEntity.VARIANT_WILD);
            dark.setNoAi(true);
            dark.setSoot(MaggotAccidents.CHARCOAL);
            level.addFreshEntity(dark);
            player.setItemInHand(InteractionHand.MAIN_HAND, LiveMaggotBowlItem.captureFrom(clean));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(JRItems.MAGGOT_ONSEN_PUDDING));
            return new SetUp(host.getId(), clean.getId(), dark.getId());
        });
        ctx.waitFor(mc -> mc.player != null && mc.level != null && mc.screen == null
                && mc.level.getEntity(ids.host) instanceof AscarisEntity
                && mc.level.getEntity(ids.clean) instanceof MaggotEntity
                && mc.level.getEntity(ids.dark) instanceof MaggotEntity
                && mc.player.getMainHandItem().is(JRItems.LIVE_MAGGOT_BOWL));
        ctx.runOnClient(mc -> {
            mc.gui.getChat().clearMessages(false);
            check(((MaggotEntity) mc.level.getEntity(ids.clean)).getSoot() == MaggotAccidents.CLEAN,
                    "Clean maggot must retain its own synchronized state");
            check(((MaggotEntity) mc.level.getEntity(ids.dark)).getSoot() == MaggotAccidents.CHARCOAL,
                    "Soot state must reach the client on spawn");
        });
        ctx.waitTicks(26);
        ctx.takeScreenshot("duo-entities-and-bowls");
        eye(ctx, 2, MaggotClientState.EYE_MODE_REAR, "maggot-rear");
        eye(ctx, 3, MaggotClientState.EYE_MODE_360, "maggot-panorama");
        eye(ctx, 4, MaggotClientState.EYE_MODE_OFF, null);
        ctx.runOnClient(mc -> {
            var screen = new JRConfigScreen(null);
            mc.setScreen(screen);
            screen.resize(mc, 320, 240);
            checkLayout(screen);
            var group = (AbstractWidget) screen.children().get(0);
            check(group.getMessage().getString().startsWith("−") && screen.mouseClicked(160, 40, 0),
                    "The first group is expanded and clickable");
            screen.mouseReleased(160, 40, 0);
            check(((AbstractWidget) screen.children().get(0)).getMessage().getString().startsWith("+"),
                    "The first group should collapse");
            checkLayout(screen);
            screen.mouseClicked(160, 40, 0);
            screen.mouseReleased(160, 40, 0);
            screen.mouseScrolled(160, 70, -1);
            checkLayout(screen);
            screen.mouseScrolled(160, 70, 1);
            screen.resize(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
            checkLayout(screen);
        });
        ctx.waitTicks(4);
        ctx.takeScreenshot("duo-config");
        ctx.runOnClient(mc -> checkHomeSettings((JRConfigScreen) mc.screen));
        ctx.waitTicks(4);
        ctx.takeScreenshot("roach-config");
        ctx.runOnClient(mc -> mc.screen.onClose());
        ctx.waitFor(mc -> mc.screen == null);
        ctx.runOnServer(server -> CuteScaleController.setCuteScaleImmediate(server.getPlayerList().getPlayers().get(0), 0.4));
        ctx.waitFor(mc -> Math.abs(CuteScaleController.physicalScale(mc.player) - 0.4f) < 0.01);
        ctx.runOnClient(mc -> {
            mc.player.setXRot(0);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
        ctx.waitTicks(20);
        ctx.runOnClient(mc -> {
            double actual = mc.gameRenderer.getMainCamera().getPosition().distanceTo(mc.player.getEyePosition());
            double expected = 4.0 * CuteScaleController.cameraDistanceScale(mc.player);
            check(Math.abs(actual - expected) < 0.1, "Third person distance " + actual + ", expected " + expected);
            check(Math.abs(mc.player.getEyeHeight() - 1.62 * 0.4) < 0.02, "Tiny player eye height is synchronized");
        });
        ctx.takeScreenshot("duo-scale");
        ctx.runOnServer(server -> CuteScaleController.setCuteScaleImmediate(server.getPlayerList().getPlayers().get(0), 1));
        ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        ctx.waitFor(mc -> Math.abs(mc.player.getBbHeight() - 1.8) < 0.02);
    }

    private static void checkHomeSettings(JRConfigScreen screen) {
        for (int i = 0; i < 20; i++) screen.mouseScrolled(160, 70, -1);
        checkLayout(screen);
        var widgets = screen.children().stream().map(AbstractWidget.class::cast).toList();
        String name = Component.translatable("screen.justarod.config.group.roach").getString();
        int group = -1;
        for (int i = 0; i < widgets.size(); i++) {
            if (widgets.get(i).getMessage().getString().contains(name)) group = i;
        }
        check(group >= 0 && group + 3 < widgets.size(), "Cannot reach the roach settings");
        var natural = (Button) widgets.get(group + 1);
        var limit = (Button) widgets.get(group + 2);
        var radius = (EditBox) widgets.get(group + 3);
        boolean wasNatural = JRConfig.allowWildRoaches(), wasLimited = JRConfig.oneRoachPairPerHome();
        String original = radius.getValue();
        natural.onPress();
        limit.onPress();
        radius.setValue("37");
        check(wasNatural != JRConfig.allowWildRoaches() && wasLimited != JRConfig.oneRoachPairPerHome()
                && JRConfig.roachHomeRadius() == 37, "Roach settings are not wired to the spawn configuration");
        radius.setValue("3.5");
        check(JRConfig.roachHomeRadius() == 37, "Invalid radius must preserve the last integer");
        natural.onPress();
        limit.onPress();
        radius.setValue(original);
        check(wasNatural == JRConfig.allowWildRoaches() && wasLimited == JRConfig.oneRoachPairPerHome()
                && JRConfig.roachHomeRadius() == 64, "Failed to restore home settings");
    }

    private static void checkLayout(JRConfigScreen screen) {
        var widgets = screen.children().stream().map(AbstractWidget.class::cast).toList();
        check(widgets.size() >= 5, "Config page should contain settings and navigation");
        for (int i = 0; i < widgets.size(); ++i) {
            var a = widgets.get(i);
            int right = a.getX() + a.getWidth();
            int bottom = a.getY() + a.getHeight();
            check(a.getX() >= 0 && a.getY() >= 0 && right <= screen.width && bottom <= screen.height,
                    "Config control out of bounds");
            for (int k = 0; k < i; ++k) {
                var b = widgets.get(k);
                check(a.getX() >= b.getX() + b.getWidth() || right <= b.getX()
                        || a.getY() >= b.getY() + b.getHeight() || bottom <= b.getY(), "Overlapping config controls");
            }
        }
    }

    private static void eye(ClientGameTestContext ctx, int command, int mode, String file) {
        ctx.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().get(0);
            JRPackets.send(player, new MaggotVisualEventPayload(MaggotVisualEventPayload.EVENT_COMPOUND_EYE,
                    player.getId(), command, 0));
        });
        ctx.waitFor(mc -> MaggotClientState.activeEyeMode() == mode);
        ctx.waitTicks(14);
        if (file != null) ctx.takeScreenshot(file);
    }
}

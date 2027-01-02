package org.cneko.justarod.test;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.cneko.justarod.Justarod;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** Only compiled by runClient -PclientGameTest. Creates a fresh, isolated flat world for each run. */
@Mod.EventBusSubscriber(modid = Justarod.MODID, value = Dist.CLIENT)
public final class ClientGameTestContext {
    private static final Logger LOG = LogUtils.getLogger();
    private static final AtomicLong TICKS = new AtomicLong();
    private static boolean started;
    private final Minecraft client;
    private final MinecraftServer server;

    private ClientGameTestContext(Minecraft client, MinecraftServer server) {
        this.client = client;
        this.server = server;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("justarod.clientGameTest")) return;
        synchronized (TICKS) {
            TICKS.incrementAndGet();
            TICKS.notifyAll();
        }
        Minecraft mc = Minecraft.getInstance();
        if (started || mc.getOverlay() != null || mc.level != null || mc.screen == null) return;
        if (mc.screen.getClass().getSimpleName().contains("AccessibilityOnboarding")) {
            mc.options.onboardAccessibility = false;
            mc.setScreen(new TitleScreen());
            return;
        }
        if (!(mc.screen instanceof TitleScreen)) return;
        started = true;
        mc.options.pauseOnLostFocus = false;
        mc.options.enableVsync().set(false);
        mc.options.renderDistance().set(5);
        mc.options.simulationDistance().set(5);
        mc.options.framerateLimit().set(60);
        GLFW.glfwHideWindow(mc.getWindow().getWindow());
        String cycle = System.getProperty("justarod.moduleCycle");
        boolean fresh = cycle == null || cycle.equals("seed");
        String name;
        try {
            name = fresh ? "justarod-test-" + UUID.randomUUID() : ModuleCycleTest.lastWorld(cycle);
        } catch (Throwable failure) {
            LOG.error("No valid module test world", failure);
            mc.stop();
            return;
        }
        LOG.info("Starting JustARod client tests in {}", name);
        try {
            if (cycle == null) ModuleClientGameTests.checkTitleScreen(mc);
        } catch (Throwable failure) {
            LOG.error("JustARod title screen test failed", failure);
            mc.stop();
            return;
        }
        Thread runner = new Thread(() -> run(mc, name), "Duo client test");
        runner.setDaemon(true);
        runner.start();
        if (!fresh) {
            mc.createWorldOpenFlows().loadLevel(mc.screen, name);
            return;
        }
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL,
                true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(715L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions());
    }

    private static void run(Minecraft mc, String name) {
        try {
            new ClientGameTestContext(mc, null).waitFor(game -> game.player != null && game.level != null
                    && game.getSingleplayerServer() != null && game.screen == null);
            ClientGameTestContext context = new ClientGameTestContext(mc, mc.submit(mc::getSingleplayerServer).join());
            context.waitTicks(20);
            String cycle = System.getProperty("justarod.moduleCycle");
            if (cycle != null) {
                ModuleCycleTest.run(context, name, cycle);
                context.closeWorld(name);
            } else {
                new AscarisClientGameTests().runTest(context);
                new DuoClientGameTests().runTest(context);
                ModuleClientGameTests.checkCandy(context);
                var reloaded = new SaveReloadClientGameTest().runTest(context, name);
                new RoachClientGameTests().runTest(reloaded);
                new RoachReloadClientGameTest().runTest(reloaded, name);
            }
            LOG.info("JustARod client tests passed");
            Files.writeString(Path.of("justarod.passed"), "OK\n");
        } catch (Throwable failure) {
            LOG.error("JustARod client test failed", failure);
        } finally {
            mc.execute(mc::stop);
        }
    }

    /** Close the integrated server and load only the brand new world created by this test. */
    private void closeWorld(String name) {
        if (!name.startsWith("justarod-test-") || !name.equals(computeOnServer(s -> s.getWorldData().getLevelName()))) {
            throw new IllegalArgumentException("Unexpected test world");
        }
        // The Forge confirmation for an experimental dimension is only acknowledged in our fresh test world.
        runOnServer(s -> {
            if (s.getWorldData() instanceof PrimaryLevelData data) data.withConfirmedWarning(true);
        });
        LOG.info("Saving and closing JustARod test world {}", name);
        runOnClient(mc -> {
            mc.level.disconnect();
            mc.clearLevel(new TitleScreen());
        });
        waitFor(mc -> mc.getSingleplayerServer() == null && mc.level == null && mc.screen instanceof TitleScreen);
    }

    public ClientGameTestContext reopen(String name) {
        closeWorld(name);
        runOnClient(mc -> mc.createWorldOpenFlows().loadLevel(mc.screen, name));
        waitFor(mc -> mc.player != null && mc.level != null && mc.screen == null
                && mc.getSingleplayerServer() != null && mc.getSingleplayerServer() != server);
        LOG.info("Reopened JustARod test world {}", name);
        return new ClientGameTestContext(client, computeOnClient(Minecraft::getSingleplayerServer));
    }

    public <T> T computeOnServer(Function<MinecraftServer, T> work) {
        return server.submit(() -> work.apply(server)).orTimeout(120, TimeUnit.SECONDS).join();
    }

    public void runOnServer(Consumer<MinecraftServer> work) {
        computeOnServer(server -> { work.accept(server); return null; });
    }

    public <T> T computeOnClient(Function<Minecraft, T> work) {
        return client.submit(() -> work.apply(client)).orTimeout(120, TimeUnit.SECONDS).join();
    }

    public void runOnClient(Consumer<Minecraft> work) {
        computeOnClient(mc -> { work.accept(mc); return null; });
    }

    public void waitFor(Predicate<Minecraft> condition) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(120);
        while (!computeOnClient(condition::test)) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("Client timed out, screen " + computeOnClient(game -> game.screen));
            }
            waitTicks(2);
        }
    }

    public void waitTicks(int ticks) {
        long target = TICKS.get() + ticks;
        long timeout = System.nanoTime() + TimeUnit.SECONDS.toNanos(120);
        synchronized (TICKS) {
            while (TICKS.get() < target) {
                long remaining = timeout - System.nanoTime();
                if (remaining <= 0) throw new AssertionError("Client stopped ticking");
                try {
                    TimeUnit.NANOSECONDS.timedWait(TICKS, remaining);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(ex);
                }
            }
        }
    }

    public void takeScreenshot(String id) {
        runOnClient(mc -> {
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                Path folder = Files.createDirectories(Path.of("screenshots"));
                image.writeToFile(folder.resolve(id + ".png"));
                LOG.info("Saved JustARod screenshot {}", id);
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        });
    }
}

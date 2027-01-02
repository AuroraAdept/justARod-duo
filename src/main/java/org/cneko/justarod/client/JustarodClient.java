package org.cneko.justarod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.ascaris.AscarisHost;
import org.cneko.justarod.client.ascaris.*;
import org.cneko.justarod.client.event.BodyClientEvents;
import org.cneko.justarod.client.gui.AbdomenScanScreen;
import org.cneko.justarod.client.gui.JRConfigScreen;
import org.cneko.justarod.client.maggot.*;
import org.cneko.justarod.client.renderer.AscarisCoelomocyteRenderer;
import org.cneko.justarod.client.roach.*;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.packet.*;

@Mod.EventBusSubscriber(modid = Justarod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class JustarodClient {
    private JustarodClient() {}

    public static void registerConfig(ModLoadingContext context) {
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new JRConfigScreen(parent)));
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(JREntities.ASCARIS, AscarisRenderer::new);
        event.registerEntityRenderer(JREntities.MAGGOT, MaggotRenderer::new);
        event.registerEntityRenderer(JREntities.COCKROACH, CockroachRenderer::new);
        event.registerEntityRenderer(JREntities.THROWN_SLIPPER, ThrownItemRenderer::new);
        event.registerEntityRenderer(JREntities.ASCARIS_COELOMOCYTE, AscarisCoelomocyteRenderer::new);
    }

    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener)
                manager -> MaggotCompoundEyeRenderer.destroyTargets());
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(JRKeyBindings.STRUGGLE_KEY);
        event.register(JRKeyBindings.CLING_KEY);
        event.register(JRKeyBindings.CRAWL_KEY);
        event.register(JRKeyBindings.BODY_EXIT_KEY);
        event.register(JRKeyBindings.CANCEL_KEY);
    }

    @SubscribeEvent
    public static void specialEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "inside_body"),
                new DimensionSpecialEffects(Float.NaN, false, DimensionSpecialEffects.SkyType.NONE, false, true) {
                    @Override public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
                        return Vec3.fromRGB24(0x3e1c2a);
                    }
                    @Override public boolean isFoggyAt(int x, int z) { return false; }
                });
    }

    public static void receive(Object payload) {
        if (payload instanceof AscarisVisualEventPayload info) AscarisClientState.accept(info);
        else if (payload instanceof MaggotVisualEventPayload info) MaggotClientState.accept(info);
        else if (payload instanceof CockroachVisualEventPayload info) CockroachClientState.accept(info);
        else if (payload instanceof XRayScanScreenPayload scan) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.level.getEntity(scan.targetEntityId()) instanceof Player player
                    && player instanceof AscarisHost) mc.setScreen(new AbdomenScanScreen(player));
        }
    }

    @Mod.EventBusSubscriber(modid = Justarod.MODID, value = Dist.CLIENT)
    public static final class Play {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            BodyClientEvents.tick(mc);
            AscarisClientState.tick(mc);
            MaggotClientState.tick(mc);
            CockroachClientState.tick(mc);
            RoachClientInput.tick(mc);
            while (JRKeyBindings.CLING_KEY.consumeClick()) {
                if (mc.player != null && mc.screen == null && MaggotClientState.countLocalClinging(mc.player) > 0) {
                    mc.setScreen(new MaggotClingScreen(-1));
                }
            }
        }

        @SubscribeEvent
        public static void interact(PlayerInteractEvent.EntityInteractSpecific event) {
            BodyClientEvents.interact(event);
        }

        @SubscribeEvent
        public static void world(RenderLevelStageEvent event) {
            MaggotHud.captureProjection(event);
        }

        @SubscribeEvent
        public static void hud(RenderGuiEvent.Post event) {
            AscarisHud.render(event.getGuiGraphics());
            MaggotHud.render(event.getGuiGraphics());
            CockroachHud.render(event.getGuiGraphics());
        }

        @SubscribeEvent
        public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
            JRConfig.setServerCookwareOverride(null);
            MaggotCompoundEyeRenderer.destroyTargets();
            CockroachClientState.logout();
            RoachClientInput.logout();
        }
    }
}

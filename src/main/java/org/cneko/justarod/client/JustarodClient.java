package org.cneko.justarod.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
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
import org.cneko.justarod.client.screen.BodyEntryScreen;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.config.RoleModules;
import org.cneko.justarod.entity.JREntities;
import org.cneko.justarod.packet.*;

@Mod.EventBusSubscriber(modid = Justarod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class JustarodClient {
    private static boolean settingsReceived;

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
        if (payload instanceof ModuleSettingsPayload info) {
            JRConfig.setServerModuleOverride(info.modules());
            JRConfig.setServerCookwareOverride(info.cookware());
            settingsReceived = true;
            Minecraft mc = Minecraft.getInstance();
            if (!JRConfig.ascarisEnabled()) {
                AscarisClientState.resetAll();
                if (mc.screen instanceof AbdomenScanScreen || mc.screen instanceof BodyEntryScreen) mc.setScreen(null);
            }
            if (!JRConfig.maggotEnabled()) {
                MaggotClientState.resetAll();
                if (mc.screen instanceof MaggotClingScreen) mc.setScreen(null);
            }
            if (!JRConfig.roachEnabled()) {
                CockroachClientState.logout();
                RoachClientInput.logout();
            }
            refreshCreativeTabs(mc);
        } else if (payload instanceof AscarisVisualEventPayload info && JRConfig.ascarisEnabled()) {
            AscarisClientState.accept(info);
        } else if (payload instanceof MaggotVisualEventPayload info && JRConfig.maggotEnabled()) {
            MaggotClientState.accept(info);
        } else if (payload instanceof CockroachVisualEventPayload info && JRConfig.roachEnabled()) {
            CockroachClientState.accept(info);
        } else if (payload instanceof XRayScanScreenPayload scan && JRConfig.ascarisEnabled()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.level.getEntity(scan.targetEntityId()) instanceof Player player
                    && player instanceof AscarisHost) mc.setScreen(new AbdomenScanScreen(player));
        }
    }

    // Vanilla's tab cache does not include mod settings. Refresh both the visible list and the search index.
    private static void refreshCreativeTabs(Minecraft mc) {
        var connection = mc.getConnection();
        var tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(ResourceLocation.fromNamespaceAndPath(Justarod.MODID, "item_group"));
        if (tab == null) return;
        var parameters = connection == null
                ? new CreativeModeTab.ItemDisplayParameters(FeatureFlags.DEFAULT_FLAGS, false,
                        RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY))
                : new CreativeModeTab.ItemDisplayParameters(connection.enabledFeatures(),
                        mc.player != null && mc.player.canUseGameMasterBlocks(), connection.registryAccess());
        tab.buildContents(parameters);
        CreativeModeTabs.searchTab().buildContents(parameters);
    }

    public static void clearServerSettings() {
        JRConfig.setServerModuleOverride(null);
        JRConfig.setServerCookwareOverride(null);
        AscarisClientState.resetAll();
        MaggotClientState.resetAll();
        CockroachClientState.logout();
        RoachClientInput.logout();
        JRKeyBindings.discardUnusedClicks();
        if (settingsReceived) refreshCreativeTabs(Minecraft.getInstance());
        settingsReceived = false;
    }

    @Mod.EventBusSubscriber(modid = Justarod.MODID, value = Dist.CLIENT)
    public static final class Play {
        @SubscribeEvent
        public static void tooltip(ItemTooltipEvent event) {
            if (RoleModules.disabled(event.getItemStack())) {
                var lines = event.getToolTip();
                lines.add(Math.min(1, lines.size()), Component.translatable("tooltip.justarod.module_paused")
                        .withStyle(ChatFormatting.GOLD));
            }
        }

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            // X is shared. An active wrap or neural link takes priority over a clinging companion.
            if (JRConfig.ascarisEnabled()) {
                BodyClientEvents.tick(mc);
                AscarisClientState.tick(mc);
            }
            if (JRConfig.maggotEnabled()) {
                MaggotClientState.tick(mc);
                while (JRKeyBindings.CLING_KEY.consumeClick()) {
                    if (mc.player != null && mc.screen == null && MaggotClientState.countLocalClinging(mc.player) > 0) {
                        mc.setScreen(new MaggotClingScreen(-1));
                    }
                }
            }
            if (JRConfig.roachEnabled()) {
                CockroachClientState.tick(mc);
                RoachClientInput.tick(mc);
            }
            JRKeyBindings.discardUnusedClicks();
        }

        @SubscribeEvent
        public static void interact(PlayerInteractEvent.EntityInteractSpecific event) {
            if (JRConfig.ascarisEnabled()) BodyClientEvents.interact(event);
        }

        @SubscribeEvent
        public static void world(RenderLevelStageEvent event) {
            if (JRConfig.maggotEnabled()) MaggotHud.captureProjection(event);
        }

        @SubscribeEvent
        public static void hud(RenderGuiEvent.Post event) {
            if (JRConfig.ascarisEnabled()) AscarisHud.render(event.getGuiGraphics());
            if (JRConfig.maggotEnabled()) MaggotHud.render(event.getGuiGraphics());
            if (JRConfig.roachEnabled()) CockroachHud.render(event.getGuiGraphics());
        }

        @SubscribeEvent
        public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
            clearServerSettings();
        }
    }
}

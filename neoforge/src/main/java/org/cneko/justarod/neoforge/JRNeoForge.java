package org.cneko.justarod.neoforge;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.client.JustarodClient;

@Mod(Justarod.MODID)
public class JRNeoForge {

    private static boolean initialized = false;

    public JRNeoForge(IEventBus modEventBus) {
        // NeoForge 在 mod 构造阶段注册表已经冻结，不能直接 Registry.register；
        // RegisterEvent 派发期间注册表处于开放状态，因此在第一个 RegisterEvent 时
        // 执行通用初始化（common 里 Fabric 风格的直接注册此时全部合法）。
        // 客户端初始化依赖通用注册的产物（JREntities 等），一并放在此处之后执行。
        modEventBus.addListener(this::onRegister);

        // Some Forgified Fabric API builds leave custom items unbound during recipe loading.
        // Only retry if needed, using the server's complete lookup (including damage type tags).
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, event -> {
            if (org.cneko.justarod.item.JRItems.ASCARIS_BELL.builtInRegistryHolder().areComponentsBound()) return;
            var server = event.getServer();
            var pending = net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(server.registryAccess());
            for (var components : pending) components.apply();
            server.reloadResources(server.getWorldData().getDataConfiguration().dataPacks().getEnabled());
        });
    }

    private void onRegister(RegisterEvent event) {
        if (initialized) {
            return;
        }
        initialized = true;

        Justarod.init();
        if (FMLEnvironment.getDist().isClient()) {
            JustarodClient.init();
        }
    }
}

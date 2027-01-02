package org.cneko.justarod.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.cneko.justarod.config.JRConfig;
import org.lwjgl.glfw.GLFW;

import java.util.function.BooleanSupplier;

public final class JRKeyBindings {
    public static final String CATEGORY = "key.category.justarod.keybinds";
    private static final ModuleContext ASCARIS = new ModuleContext(JRConfig::ascarisEnabled);
    private static final ModuleContext MAGGOT = new ModuleContext(JRConfig::maggotEnabled);
    private static final ModuleContext SHARED = new ModuleContext(() -> JRConfig.ascarisEnabled() || JRConfig.maggotEnabled());
    public static final KeyMapping STRUGGLE_KEY = key("ascaris_struggle", ASCARIS, GLFW.GLFW_KEY_R);
    public static final KeyMapping CLING_KEY = key("maggot_cling", MAGGOT, GLFW.GLFW_KEY_B);
    public static final KeyMapping CRAWL_KEY = key("ascaris_crawl", ASCARIS, GLFW.GLFW_KEY_G);
    public static final KeyMapping BODY_EXIT_KEY = key("body_exit", ASCARIS, GLFW.GLFW_KEY_J);
    public static final KeyMapping CANCEL_KEY = key("companion_cancel", SHARED, GLFW.GLFW_KEY_X);
    private JRKeyBindings() {}

    private static KeyMapping key(String id, ModuleContext context, int code) {
        return new KeyMapping("key.justarod." + id, context, InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    // Mappings remain registered so rebinding survives a server change. Disabled modules never queue a click.
    private record ModuleContext(BooleanSupplier enabled) implements IKeyConflictContext {
        @Override public boolean isActive() {
            return enabled.getAsBoolean() && KeyConflictContext.IN_GAME.isActive();
        }

        @Override public boolean conflicts(IKeyConflictContext other) {
            return enabled.getAsBoolean() && (other == KeyConflictContext.IN_GAME
                    || other == KeyConflictContext.UNIVERSAL
                    || other instanceof ModuleContext context && context.enabled.getAsBoolean());
        }
    }

    // Never carry a click into a different interaction (e.g. pressing X before a maggot starts clinging).
    static void discardUnusedClicks() {
        while (STRUGGLE_KEY.consumeClick()) { }
        while (CRAWL_KEY.consumeClick()) { }
        while (CANCEL_KEY.consumeClick()) { }
        while (CLING_KEY.consumeClick()) { }
        while (BODY_EXIT_KEY.consumeClick()) { }
    }
}

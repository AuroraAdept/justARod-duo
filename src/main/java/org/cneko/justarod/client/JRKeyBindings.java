package org.cneko.justarod.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class JRKeyBindings {
    public static final String CATEGORY = "key.category.justarod.keybinds";
    public static final KeyMapping STRUGGLE_KEY = new KeyMapping("key.justarod.ascaris_struggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
    public static final KeyMapping CLING_KEY = new KeyMapping("key.justarod.maggot_cling", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY);
    public static final KeyMapping CRAWL_KEY = new KeyMapping("key.justarod.ascaris_crawl", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY);
    public static final KeyMapping BODY_EXIT_KEY = new KeyMapping("key.justarod.body_exit", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, CATEGORY);
    public static final KeyMapping CANCEL_KEY = new KeyMapping("key.justarod.companion_cancel", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY);
    private JRKeyBindings() {}
}

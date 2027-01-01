package org.cneko.justarod.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class JRKeyBindings {
    // 26.x：KeyMapping 分类改为 KeyMapping.Category（Identifier 注册）；fabric keybinding v1 更名为 keymapping v1
    public static final net.minecraft.client.KeyMapping.Category CATEGORY =
            net.minecraft.client.KeyMapping.Category.register(net.minecraft.resources.Identifier.fromNamespaceAndPath(org.cneko.justarod.Justarod.MODID, "keybinds"));
    public static final KeyMapping STRUGGLE_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.justarod.ascaris_struggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY));
    public static final KeyMapping CLING_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.justarod.maggot_cling", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY));
    public static final KeyMapping CRAWL_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.justarod.ascaris_crawl", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY));
    public static final KeyMapping BODY_EXIT_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.justarod.body_exit", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, CATEGORY));
    public static final KeyMapping CANCEL_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.justarod.companion_cancel", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY));
    public static void init(){
    }
}

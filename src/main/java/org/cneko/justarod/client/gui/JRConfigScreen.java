package org.cneko.justarod.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.cneko.justarod.config.ConfigBuilder;
import org.cneko.justarod.config.JRConfig;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Forge 1.20 uses ordinary Screen widgets and the parent Mods screen for navigation. */
public final class JRConfigScreen extends Screen {
    private static final String PREFIX = "screen.justarod.config.";
    private static final int ROW = 24;
    private static final int TOP = 31;
    private static final ConfigBuilder CONFIG = JRConfig.CONFIG_BUILDER;
    private final Screen parent;
    private final Map<String, List<String>> groups = new LinkedHashMap<>();
    private final Set<String> collapsed = new HashSet<>();
    private final List<Label> labels = new ArrayList<>();
    private int first, count, visible, left, right, inputWidth;
    private record Label(String text, Tooltip hint, int y) {}

    public JRConfigScreen(Screen parent) {
        super(Component.translatable(PREFIX + "title"));
        this.parent = parent;
        for (String key : CONFIG.getKeys()) {
            String group = key.substring(0, key.indexOf('.'));
            groups.computeIfAbsent(group, ignored -> new ArrayList<>()).add(key);
        }
    }

    @Override
    protected void init() {
        labels.clear();
        left = Math.max(16, (width - 410) / 2);
        right = width - left;
        inputWidth = Mth.clamp((right - left) / 3, 50, 84);
        List<String> rows = new ArrayList<>();
        groups.forEach((group, keys) -> {
            rows.add(group);
            if (!collapsed.contains(group)) rows.addAll(keys);
        });
        count = rows.size();
        visible = Math.max(1, (height - TOP - 37) / ROW);
        first = Mth.clamp(first, 0, Math.max(0, count - visible));
        for (int i = 0; i < visible && i + first < count; i++) {
            int y = TOP + i * ROW;
            String key = rows.get(i + first);
            if (groups.containsKey(key)) {
                Component text = Component.literal(collapsed.contains(key) ? "+  " : "−  ")
                        .append(Component.translatable(PREFIX + "group." + key)).withStyle(ChatFormatting.LIGHT_PURPLE);
                addRenderableWidget(Button.builder(text, btn -> {
                    if (!collapsed.remove(key)) collapsed.add(key);
                    rebuildWidgets();
                }).bounds(left, y, right - left, 20).build());
            } else {
                addSetting(key, y);
            }
        }
        int y = height - 28;
        int mid = width / 2;
        int buttonWidth = Mth.clamp((right - left - 64) / 2, 24, 94);
        addRenderableWidget(Button.builder(Component.literal("↑"), b -> scroll(-visible))
                .bounds(left, y, 22, 20).build()).active = first > 0;
        addRenderableWidget(Button.builder(Component.literal("↓"), b -> scroll(visible))
                .bounds(right - 22, y, 22, 20).build()).active = first + visible < count;
        addRenderableWidget(Button.builder(Component.translatable(PREFIX + "button.quit"), b -> onClose())
                .bounds(mid - 5 - buttonWidth, y, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.translatable(PREFIX + "button.apply"), b -> {
            JRConfig.save();
            rebuildWidgets();
        }).bounds(mid + 5, y, buttonWidth, 20).build());
    }

    private void addSetting(String key, int y) {
        ConfigBuilder.Entry entry = CONFIG.getExist(key);
        int x = right - inputWidth;
        Component name = Component.translatable(PREFIX + "key." + key);
        int available = Math.max(0, x - left - 14);
        String label = font.width(name) <= available ? name.getString()
                : font.substrByWidth(name, Math.max(0, available - font.width("…"))).getString() + "…";
        // The Tooltip overload wraps both languages, including explicit line breaks in the comment.
        Tooltip hint = Tooltip.create(Component.empty().append(name).append("\n")
                .append(Component.literal(key).withStyle(ChatFormatting.GRAY)).append("\n")
                .append(Component.literal(entry.comment).withStyle(ChatFormatting.LIGHT_PURPLE)));
        labels.add(new Label(label, hint, y));
        if (entry.value instanceof Boolean enabled) {
            var button = Button.builder(toggle(enabled), b -> {
                boolean next = !Boolean.TRUE.equals(CONFIG.getExist(key).value);
                CONFIG.getConfig().set(key, next);
                b.setMessage(toggle(next));
            }).bounds(x, y, inputWidth, 20).build();
            button.setTooltip(hint);
            addRenderableWidget(button);
        } else {
            EditBox box = new EditBox(font, x, y, inputWidth, 20, name);
            box.setMaxLength(32);
            box.setValue(entry.value.toString());
            box.setResponder(value -> box.setTextColor(CONFIG.setFromText(key, value) ? 0xffffff : 0xff6666));
            box.setTooltip(hint);
            addRenderableWidget(box);
        }
    }

    private static Component toggle(boolean enabled) {
        return Component.translatable(PREFIX + "button." + enabled)
                .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    private void scroll(int by) {
        int next = Mth.clamp(first + by, 0, Math.max(0, count - visible));
        if (next == first) return;
        first = next;
        rebuildWidgets();
    }

    @Override
    public void tick() {
        if (getFocused() instanceof EditBox box) box.tick();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        boolean handled = super.mouseClicked(x, y, button);
        // A paging or group button can rebuild the list before vanilla assigns focus to the clicked widget.
        if (!handled || !children().contains(getFocused())) setFocused(null);
        return handled;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        scroll(-(int) Math.signum(delta));
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, 11, 0xffedbcff);
        int bottom = TOP + Math.min(visible, count) * ROW;
        g.fill(left - 6, TOP - 4, right + 6, bottom, 0x7b181025);
        if (visible < count) {
            int start = TOP + first * (bottom - TOP) / count;
            g.fill(right + 3, start, right + 5, start + visible * (bottom - TOP) / count, 0xffffb6d8);
        }
        for (Label label : labels) {
            g.drawString(font, label.text, left + 7, label.y + 6, 0xffffe7ee);
            if (mouseX >= left && mouseX < right - inputWidth && mouseY >= label.y && mouseY < label.y + 20) {
                setTooltipForNextRenderPass(label.hint, DefaultTooltipPositioner.INSTANCE, true);
            }
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }
}

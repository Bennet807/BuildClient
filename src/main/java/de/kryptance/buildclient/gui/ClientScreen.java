package de.kryptance.buildclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import de.kryptance.buildclient.BuildClient;
import de.kryptance.buildclient.Config;
import de.kryptance.buildclient.compat.LinkedConfigs;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.Module;
import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.setting.BooleanSetting;
import de.kryptance.buildclient.setting.ColorSetting;
import de.kryptance.buildclient.setting.EnumSetting;
import de.kryptance.buildclient.setting.NumberSetting;
import de.kryptance.buildclient.setting.Setting;
import de.kryptance.buildclient.util.Feedback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The window: one movable panel per category plus the player list. */
public final class ClientScreen extends Screen {

    private static final int W = 112;
    private static final int HEAD = 14;
    private static final int ROW = 13;
    private static final int TOP = 26;
    private static final int GAP = 5;
    /** Holding Tab longer than this counts as a quick look: letting go closes the window. */
    private static final long GLANCE_MS = 300;

    private static final int[] COLORS = {0xFFE8ECF2, 0xFF4C8DFF, 0xFF6BDB7B, 0xFFFFD24C, 0xFFFF8C4C, 0xFFFF6B6B, 0xFFB36CFF, 0xFF4CD6D6};

    /** Opened settings stay open until the game closes. */
    private static final Set<Module> EXPANDED = new HashSet<>();

    private final ModuleManager modules = BuildClient.modules();
    private final Config config = BuildClient.config();
    private final List<Panel> panels = new ArrayList<>();
    private final PlayersPanel players = new PlayersPanel();
    private final boolean openedWithTab;
    private final long openedAt = System.currentTimeMillis();
    private boolean used;

    private EditBox search;
    private Module binding;
    private Panel dragged;
    private double dragX;
    private double dragY;
    private NumberSetting slider;
    private int sliderX;
    private final Set<KeyMapping> walking = new HashSet<>();

    public ClientScreen(boolean openedWithTab) {
        super(Component.literal("Build Client"));
        this.openedWithTab = openedWithTab;
    }

    // ---- layout ----------------------------------------------------------------------

    @Override
    protected void init() {
        String old = search == null ? "" : search.getValue();
        search = new EditBox(font, 6, 5, 140, 16, Component.literal("Search"));
        search.setHint(Component.literal("Search...").withColor(0x98A1B0));
        search.setValue(old);
        addRenderableWidget(search);
        addRenderableWidget(Button.builder(Component.literal("Move HUD"),
                b -> minecraft.setScreen(new HudEditorScreen(this))).bounds(150, 5, 60, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Tidy up"), b -> {
            config.resetPanels();
            buildPanels();
        }).bounds(214, 5, 54, 16).build());
        addRenderableWidget(Button.builder(tabLabel(), b -> {
            config.openWithTab = !config.openWithTab;
            b.setMessage(tabLabel());
        }).bounds(272, 5, 70, 16).build());
        buildPanels();
    }

    private Component tabLabel() {
        return Component.literal("Tab key: " + (config.openWithTab ? "on" : "off"));
    }

    private void buildPanels() {
        panels.clear();
        players.refresh();
        int playersX = width - PlayersPanel.WIDTH - 6;
        int columns = Math.max(1, (playersX - 6) / (W + GAP));
        int[] bottom = new int[columns];
        java.util.Arrays.fill(bottom, TOP);
        for (Category category : Category.values()) {
            Panel panel = new Panel(category, config.panels.get(category));
            if (panel.state.x < 0) {
                int column = 0;
                for (int i = 1; i < columns; i++) {
                    if (bottom[i] < bottom[column]) {
                        column = i;
                    }
                }
                panel.x = 6 + column * (W + GAP);
                panel.y = bottom[column];
                int count = (int) modules.all().stream().filter(m -> m.category == category).count();
                bottom[column] += HEAD + count * ROW + GAP;
            } else {
                panel.x = panel.state.x;
                panel.y = panel.state.y;
            }
            panels.add(panel);
        }
        Panel list = new Panel(null, config.players);
        list.x = config.players.x < 0 ? playersX : config.players.x;
        list.y = config.players.x < 0 ? 6 : config.players.y;
        panels.add(list);
    }

    // ---- drawing ---------------------------------------------------------------------

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // Light dim instead of the vanilla blur, so the build stays visible.
        graphics.fill(0, 0, width, height, 0x50000000);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        players.refresh();
        Panel hovered = panelAt(mouseX, mouseY);
        for (Panel panel : panels) {
            panel.render(graphics, mouseX, mouseY, panel == hovered);
        }
        super.render(graphics, mouseX, mouseY, delta);
        String help = binding != null ? "Press a key for \"" + binding.name + "\" (Esc removes it)"
                : "Left click: use    Right click: settings    Middle click: set hotkey";
        graphics.drawString(font, help, 6, height - 12, binding != null ? Theme.ACCENT : Theme.DIM);
        String message = Feedback.current();
        if (!message.isEmpty()) {
            int w = font.width(message);
            graphics.fill(width / 2 - w / 2 - 5, height - 34, width / 2 + w / 2 + 5, height - 20, Theme.HEADER);
            graphics.drawString(font, message, width / 2 - w / 2, height - 31, Theme.TEXT);
        }
    }

    private Panel panelAt(double mx, double my) {
        for (int i = panels.size() - 1; i >= 0; i--) {
            if (panels.get(i).contains(mx, my)) {
                return panels.get(i);
            }
        }
        return null;
    }

    private List<Module> rows(Category category) {
        String query = search.getValue().trim().toLowerCase(Locale.ROOT);
        return modules.in(category).stream().filter(m -> query.isEmpty()
                || m.name.toLowerCase(Locale.ROOT).contains(query)
                || m.description.toLowerCase(Locale.ROOT).contains(query)).toList();
    }

    private static List<Setting<?>> settings(Module module) {
        return EXPANDED.contains(module)
                ? module.settings().stream().filter(Setting::visible).toList() : List.of();
    }

    // ---- input -----------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        used = true;
        binding = null;
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        setFocused(null);
        Panel panel = panelAt(event.x(), event.y());
        if (panel == null) {
            return false;
        }
        panels.remove(panel);
        panels.add(panel);
        panel.click(event.x(), event.y(), event.button());
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragged != null) {
            dragged.state.x = dragged.x = (int) Math.clamp(event.x() - dragX, 0, width - 20);
            dragged.state.y = dragged.y = (int) Math.clamp(event.y() - dragY, 0, height - HEAD);
            return true;
        }
        if (slider != null) {
            moveSlider(event.x());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    private void moveSlider(double mx) {
        slider.setFromSliderFraction((mx - sliderX - 6) / (W - 12));
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragged = null;
        slider = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        used = true;
        Panel panel = panelAt(mx, my);
        if (panel != null) {
            panel.scroll -= (int) (sy * ROW * 2);
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (binding != null) {
            binding.key = event.key() == GLFW.GLFW_KEY_ESCAPE ? -1 : event.key();
            binding = null;
            return true;
        }
        if (!search.isFocused() && (minecraft.options.keyPlayerList.matches(event) || BuildClient.openKey.matches(event))) {
            onClose();
            return true;
        }
        // Tab would otherwise jump between buttons, and arrow keys are used for walking by some people.
        if (event.key() == GLFW.GLFW_KEY_TAB) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (openedWithTab && !used && minecraft.options.keyPlayerList.matches(event)
                && System.currentTimeMillis() - openedAt > GLANCE_MS) {
            onClose();
            return true;
        }
        return super.keyReleased(event);
    }

    /** Lets you keep walking while the window is open, like with the vanilla player list. */
    @Override
    public void tick() {
        var o = minecraft.options;
        List<KeyMapping> keys = new ArrayList<>(List.of(o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump));
        if (!o.toggleCrouch().get()) {
            keys.add(o.keyShift);
        }
        if (!o.toggleSprint().get()) {
            keys.add(o.keySprint);
        }
        for (KeyMapping mapping : keys) {
            InputConstants.Key key = KeyBindingHelper.getBoundKeyOf(mapping);
            boolean down = !search.isFocused() && binding == null && key.getType() == InputConstants.Type.KEYSYM
                    && key.getValue() > 0 && InputConstants.isKeyDown(minecraft.getWindow(), key.getValue());
            if (down ? walking.add(mapping) : walking.remove(mapping)) {
                mapping.setDown(down);
            }
        }
    }

    @Override
    public void removed() {
        walking.forEach(mapping -> mapping.setDown(false));
        walking.clear();
        config.save();
        LinkedConfigs.saveChanged();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- panels ----------------------------------------------------------------------

    private final class Panel {

        /** null for the player list. */
        private final Category category;
        private final Config.PanelState state;
        private int x;
        private int y;
        private int scroll;

        Panel(Category category, Config.PanelState state) {
            this.category = category;
            this.state = state;
        }

        int panelWidth() {
            return category == null ? PlayersPanel.WIDTH : W;
        }

        int contentHeight() {
            if (state.collapsed) {
                return 0;
            }
            if (category == null) {
                return players.height();
            }
            int count = 0;
            for (Module module : rows(category)) {
                count += 1 + settings(module).size();
            }
            return count * ROW;
        }

        int visibleHeight() {
            return Math.min(contentHeight(), Math.max(ROW, height - 38 - y - HEAD));
        }

        boolean contains(double mx, double my) {
            return !hidden() && mx >= x && mx < x + panelWidth() && my >= y && my < y + HEAD + visibleHeight();
        }

        boolean hidden() {
            return category != null && rows(category).isEmpty();
        }

        void render(GuiGraphics graphics, int mx, int my, boolean hovered) {
            if (hidden()) {
                return;
            }
            int w = panelWidth();
            int shown = visibleHeight();
            scroll = Math.clamp(scroll, 0, Math.max(0, contentHeight() - shown));
            graphics.fill(x, y, x + w, y + HEAD, Theme.HEADER);
            graphics.fill(x, y + HEAD - 1, x + w, y + HEAD, Theme.ACCENT);
            graphics.drawString(font, category == null ? players.title() : category.title, x + 4, y + 3, Theme.TEXT);
            graphics.drawString(font, state.collapsed ? "+" : "-", x + w - 9, y + 3, Theme.DIM);
            if (shown == 0) {
                return;
            }
            int top = y + HEAD;
            graphics.fill(x, top, x + w, top + shown, Theme.BACKGROUND);
            graphics.enableScissor(x, top, x + w, top + shown);
            if (category == null) {
                players.render(graphics, x, top - scroll);
            } else {
                renderRows(graphics, mx, my, hovered && my >= top, top - scroll);
            }
            graphics.disableScissor();
            if (contentHeight() > shown) {
                int bar = Math.max(8, shown * shown / contentHeight());
                int barY = top + (shown - bar) * scroll / (contentHeight() - shown);
                graphics.fill(x + w - 2, barY, x + w, barY + bar, Theme.DIM);
            }
        }

        private void renderRows(GuiGraphics graphics, int mx, int my, boolean hovered, int rowY) {
            for (Module module : rows(category)) {
                boolean over = hovered && my >= rowY && my < rowY + ROW;
                boolean on = modules.isOn(module);
                if (on) {
                    graphics.fill(x, rowY, x + W, rowY + ROW, Theme.ROW_ON);
                    graphics.fill(x, rowY, x + 2, rowY + ROW, Theme.ACCENT);
                }
                if (over) {
                    graphics.fill(x, rowY, x + W, rowY + ROW, Theme.ROW_HOVER);
                    graphics.setTooltipForNextFrame(font, font.split(tooltip(module), 190), mx, my);
                }
                String right = module.key >= 0 ? "[" + keyName(module.key) + "]"
                        : !module.settings().isEmpty() ? (EXPANDED.contains(module) ? "v" : "...")
                        : module.isAction() ? ">" : "";
                int rightWidth = font.width(right);
                int color = modules.isBroken(module) ? Theme.ERROR : on ? 0xFFFFFFFF : Theme.TEXT;
                graphics.drawString(font, Theme.fit(font, module.name, W - 12 - rightWidth), x + 5, rowY + 3, color);
                graphics.drawString(font, right, x + W - 4 - rightWidth, rowY + 3, Theme.DIM);
                rowY += ROW;
                for (Setting<?> setting : settings(module)) {
                    renderSetting(graphics, setting, rowY);
                    if (hovered && my >= rowY && my < rowY + ROW) {
                        graphics.setTooltipForNextFrame(font, font.split(Component.literal(setting.description()), 190), mx, my);
                    }
                    rowY += ROW;
                }
            }
        }

        private Component tooltip(Module module) {
            String extra = modules.isBroken(module) ? "\nSwitched off because of an error. See latest.log."
                    : module.settings().isEmpty() ? "" : "\nRight click for settings.";
            return Component.literal(module.description + extra);
        }

        private void renderSetting(GuiGraphics graphics, Setting<?> setting, int rowY) {
            graphics.fill(x, rowY, x + W, rowY + ROW, Theme.SETTING);
            String value = "";
            if (setting instanceof BooleanSetting bool) {
                value = bool.get() ? "on" : "off";
            } else if (setting instanceof NumberSetting number) {
                value = number.step() >= 1 ? String.valueOf(number.getInt()) : String.format(Locale.ROOT, "%.1f", number.get());
                graphics.fill(x + 6, rowY + ROW - 2, x + W - 6, rowY + ROW - 1, Theme.TRACK);
                graphics.fill(x + 6, rowY + ROW - 2, x + 6 + (int) ((W - 12) * number.sliderFraction()), rowY + ROW - 1, Theme.ACCENT);
            } else if (setting instanceof ColorSetting color) {
                graphics.fill(x + W - 16, rowY + 3, x + W - 6, rowY + ROW - 3, color.argb());
            } else if (setting instanceof EnumSetting<?> option) {
                value = option.get().toString();
            }
            int valueWidth = font.width(value);
            graphics.drawString(font, Theme.fit(font, setting.name(), W - 16 - valueWidth), x + 8, rowY + 2, Theme.DIM);
            graphics.drawString(font, value, x + W - 6 - valueWidth, rowY + 2, Theme.TEXT);
        }

        void click(double mx, double my, int button) {
            if (my < y + HEAD) {
                if (button == 1 || mx >= x + panelWidth() - 12) {
                    state.collapsed = !state.collapsed;
                } else if (button == 0) {
                    dragged = this;
                    dragX = mx - x;
                    dragY = my - y;
                }
                return;
            }
            if (category == null) {
                return;
            }
            int rowY = y + HEAD - scroll;
            for (Module module : rows(category)) {
                if (my >= rowY && my < rowY + ROW) {
                    clickModule(module, button);
                    return;
                }
                rowY += ROW;
                for (Setting<?> setting : settings(module)) {
                    if (my >= rowY && my < rowY + ROW) {
                        clickSetting(setting, mx, button);
                        return;
                    }
                    rowY += ROW;
                }
            }
        }

        private void clickModule(Module module, int button) {
            if (button == 0) {
                modules.activate(module);
            } else if (button == 1 && !module.settings().isEmpty()) {
                if (!EXPANDED.remove(module)) {
                    EXPANDED.add(module);
                }
            } else if (button == 2) {
                binding = module;
            }
        }

        private void clickSetting(Setting<?> setting, double mx, int button) {
            int step = button == 1 ? -1 : 1;
            if (setting instanceof BooleanSetting bool) {
                bool.toggle();
            } else if (setting instanceof EnumSetting<?> option) {
                option.cycle();
            } else if (setting instanceof ColorSetting color) {
                int index = 0;
                for (int i = 0; i < COLORS.length; i++) {
                    if (COLORS[i] == color.argb()) {
                        index = i;
                    }
                }
                color.set(COLORS[Math.floorMod(index + step, COLORS.length)]);
            } else if (setting instanceof NumberSetting number) {
                slider = number;
                sliderX = x;
                moveSlider(mx);
            }
        }
    }

    private static String keyName(int key) {
        return InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
    }
}

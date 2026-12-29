package de.kryptance.buildclient.module;

import de.kryptance.buildclient.setting.Setting;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** One row in the window. Either a switch or a button, see {@link #isAction()}. */
public abstract class Module {

    public final String name;
    public final String description;
    public final Category category;
    private final List<Setting<?>> settings = new ArrayList<>();
    private BooleanSupplier visible = () -> true;

    /** GLFW key that triggers this row in game, or -1. */
    public int key = -1;

    protected Module(Category category, String name, String description) {
        this.category = category;
        this.name = name;
        this.description = description;
    }

    /** Unique and stable, used in the config file. */
    public String id() {
        return category.name().toLowerCase() + "." + name.toLowerCase().replace(' ', '_');
    }

    /** What a left click or the hotkey does. */
    public abstract void activate();

    public boolean isAction() {
        return false;
    }

    public boolean isEnabled() {
        return false;
    }

    /** Only for modules whose on/off state belongs to this client and is saved by it. */
    public boolean savesState() {
        return false;
    }

    public void setEnabled(boolean enabled) {
    }

    public void tick() {
    }

    /** The hotkey of this row was let go. */
    public void keyReleased() {
    }

    /** True to show no "on" and "off" message for the hotkey. */
    public boolean isQuiet() {
        return false;
    }

    public boolean visible() {
        return visible.getAsBoolean();
    }

    public Module visibleWhen(BooleanSupplier condition) {
        this.visible = condition;
        return this;
    }

    public <S extends Setting<?>> S add(S setting) {
        settings.add(setting);
        return setting;
    }

    public List<Setting<?>> settings() {
        return settings;
    }
}

package de.kryptance.buildclient.feature;

import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.ToggleModule;
import de.kryptance.buildclient.setting.BooleanSetting;
import de.kryptance.buildclient.setting.NumberSetting;

/** Zooms the view. With a hotkey it works like a spyglass: only while you hold the key. */
public final class Zoom extends ToggleModule {

    private static Zoom instance;

    private final NumberSetting factor = add(new NumberSetting("Strength", "How many times closer things look.", 4, 2, 10, 1));
    private final BooleanSetting hold = add(new BooleanSetting("Hold key", "On: zooms while you hold the hotkey. Off: the hotkey switches it on and off.", true));
    private final BooleanSetting smooth = add(new BooleanSetting("Smooth", "Zooms in and out smoothly instead of at once.", true));
    private final BooleanSetting wheel = add(new BooleanSetting("Mouse wheel", "While zooming, the mouse wheel zooms further in or out.", true));

    /** The strength right now, changed by the mouse wheel. Starts at the setting each time. */
    private double wanted = 1;
    /** What is shown, moves towards {@link #wanted} when smooth. */
    private double shown = 1;
    private long lastFrame;

    Zoom() {
        super(Category.VIEW, "Zoom", "Zooms in. Set a hotkey with a middle click, then hold it to zoom.");
        instance = this;
    }

    /** @param fov field of view in degrees */
    public static float apply(float fov) {
        if (instance == null) {
            return fov;
        }
        Zoom zoom = instance;
        double target = zoom.isEnabled() ? zoom.wanted : 1;
        long now = System.nanoTime();
        double seconds = Math.min(0.1, (now - zoom.lastFrame) / 1e9);
        zoom.lastFrame = now;
        zoom.shown = zoom.smooth.get() ? zoom.shown + (target - zoom.shown) * Math.min(1, seconds * 14) : target;
        if (Math.abs(zoom.shown - target) < 0.01) {
            zoom.shown = target;
        }
        if (zoom.shown <= 1.001) {
            return fov;
        }
        double half = Math.tan(Math.toRadians(fov) / 2) / zoom.shown;
        return (float) Math.toDegrees(2 * Math.atan(half));
    }

    /** @return true if the wheel was used for zooming */
    public static boolean scroll(double amount) {
        if (instance == null || !instance.isEnabled() || !instance.wheel.get()) {
            return false;
        }
        instance.wanted = Math.clamp(instance.wanted * (amount > 0 ? 1.25 : 0.8), 1.5, 50);
        return true;
    }

    @Override
    public void setEnabled(boolean enabled) {
        if (enabled && !isEnabled()) {
            wanted = factor.get();
        }
        super.setEnabled(enabled);
    }

    @Override
    public void keyReleased() {
        if (hold.get()) {
            setEnabled(false);
        }
    }

    @Override
    public boolean isQuiet() {
        return true;
    }

    @Override
    public boolean savesState() {
        return false;
    }
}

package de.kryptance.buildclient.module;

/** One panel in the window per category, in this order. */
public enum Category {
    MODS("Your mods"),
    BLUEPRINT("Blueprints"),
    REPLAY("Replay & video"),
    OBS("OBS"),
    OVERLAY("Build overlays"),
    TWEAKS("Building tweaks"),
    VIEW("View & camera"),
    PLACES("Places & chests"),
    TOOLS("Measure & colours"),
    PROJECT("Projects & photos"),
    HUD("HUD");

    public final String title;

    Category(String title) {
        this.title = title;
    }
}

package de.kryptance.buildclient.compat;

import net.fabricmc.loader.api.FabricLoader;

/** Safe to call whether or not Replay Mod is installed. */
public final class ReplayState {

    private static final boolean INSTALLED = FabricLoader.getInstance().isModLoaded("replaymod");
    private static boolean failed;

    private ReplayState() {
    }

    /** @return true if Replay Mod was showing its cursor, which is now hidden */
    public static boolean leaveCursorMode() {
        return inReplay() && ReplayBridge.leaveCursorMode();
    }

    /** Sets a marker in the running recording. @return false if nothing is being recorded */
    public static boolean mark(String name) {
        return INSTALLED && !failed && ReplayBridge.mark(name);
    }

    public static boolean inReplay() {
        if (!INSTALLED || failed) {
            return false;
        }
        try {
            return ReplayBridge.inReplay();
        } catch (Exception | LinkageError e) {
            failed = true;
            return false;
        }
    }
}

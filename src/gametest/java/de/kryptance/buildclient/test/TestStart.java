package de.kryptance.buildclient.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Chooses the test. WindowTest needs all optional mods, InstallTest runs with any of them missing. */
public final class TestStart implements FabricClientGameTest {

    @Override
    public void runTest(ClientGameTestContext context) {
        switch (System.getProperty("buildclient.test", "")) {
            case "install" -> new InstallTest().runTest(context);
            case "replay" -> new WindowTest().runReplayTest(context);
            default -> new WindowTest().runTest(context);
        }
    }
}

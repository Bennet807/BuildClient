package de.kryptance.buildclient.feature;

import de.kryptance.buildclient.gui.GradientScreen;
import de.kryptance.buildclient.gui.PaletteScreen;
import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.ModuleManager;
import net.minecraft.client.Minecraft;

/** The parts that belong to this client and need no other mod. */
public final class Features {

    private Features() {
    }

    public static void register(ModuleManager modules) {
        modules.add(new Zoom());
        Waypoints.register(modules);
        ChestMemory.register(modules);
        Projects.register(modules);
        Photos.register(modules);
        Measure.register(modules);
        Symmetry.register(modules);
        modules.add(new ActionModule(Category.TOOLS, "Matching blocks", "Lists blocks with a similar colour to the one in your hand, or the one you look at.",
                () -> PaletteScreen.open(Minecraft.getInstance().screen)));
        modules.add(new ActionModule(Category.TOOLS, "Gradient maker", "Pick two blocks and get the blocks in between.",
                () -> Minecraft.getInstance().setScreen(new GradientScreen(Minecraft.getInstance().screen))));
    }
}

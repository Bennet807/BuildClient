package de.kryptance.buildclient.compat;

import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.LinkedToggle;
import de.kryptance.buildclient.module.ModuleManager;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public final class IrisBridge {

    private IrisBridge() {
    }

    public static void register(ModuleManager modules) {
        modules.add(new LinkedToggle(Category.VIEW, "Shaders", "Turns your shader pack on or off.",
                () -> IrisApi.getInstance().getConfig().areShadersEnabled(),
                on -> IrisApi.getInstance().getConfig().setShadersEnabledAndApply(on)));
        modules.add(new ActionModule(Category.MODS, "Iris shaders", "Choose a shader pack.", () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen((Screen) IrisApi.getInstance().openMainIrisScreenObj(mc.screen));
        }));
    }
}

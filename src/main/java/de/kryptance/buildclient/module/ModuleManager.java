package de.kryptance.buildclient.module;

import de.kryptance.buildclient.BuildClient;
import de.kryptance.buildclient.util.Feedback;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ModuleManager {

    private final List<Module> modules = new ArrayList<>();
    /** Modules that threw an error. They stay off until the next start. */
    private final Set<Module> broken = new HashSet<>();

    public <M extends Module> M add(M module) {
        modules.add(module);
        return module;
    }

    public List<Module> all() {
        return modules;
    }

    public List<Module> in(Category category) {
        return modules.stream().filter(m -> m.category == category && isVisible(m)).toList();
    }

    public boolean isBroken(Module module) {
        return broken.contains(module);
    }

    /** Reads a state that may come from another mod, so it must never crash the game. */
    public boolean isOn(Module module) {
        return !broken.contains(module) && guard(module, module::isEnabled, false);
    }

    public boolean isVisible(Module module) {
        return broken.contains(module) || guard(module, module::visible, false);
    }

    public void activate(Module module) {
        if (broken.contains(module)) {
            Feedback.show(module.name + " is off because of an error, see latest.log");
            return;
        }
        if (!isVisible(module)) {
            return;
        }
        run(module, module::activate);
    }

    public void tick() {
        for (Module module : modules) {
            run(module, module::tick);
        }
    }

    public void onKey(int key) {
        for (Module module : modules) {
            if (module.key == key && isVisible(module)) {
                activate(module);
                if (!module.isAction() && !module.isQuiet() && !broken.contains(module)) {
                    Feedback.show(module.name + (isOn(module) ? ": on" : ": off"));
                }
            }
        }
    }

    public void onKeyReleased(int key) {
        for (Module module : modules) {
            if (module.key == key) {
                run(module, module::keyReleased);
            }
        }
    }

    /** Runs code of a module. If it fails, only this module is switched off instead of the whole game. */
    public void run(Module module, Runnable code) {
        if (!broken.contains(module)) {
            guard(module, () -> {
                code.run();
                return true;
            }, false);
        }
    }

    private boolean guard(Module module, java.util.function.BooleanSupplier call, boolean fallback) {
        try {
            return call.getAsBoolean();
        } catch (Exception | LinkageError e) {
            broken.add(module);
            BuildClient.LOGGER.error("'{}' failed and was switched off", module.id(), e);
            Feedback.show(module.name + " failed and was switched off");
            return fallback;
        }
    }
}

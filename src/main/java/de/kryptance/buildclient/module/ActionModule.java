package de.kryptance.buildclient.module;

/** A button: opens a screen of another mod or does something once. */
public class ActionModule extends Module {

    private final Runnable action;

    public ActionModule(Category category, String name, String description, Runnable action) {
        super(category, name, description);
        this.action = action;
    }

    @Override
    public void activate() {
        action.run();
    }

    @Override
    public boolean isAction() {
        return true;
    }
}

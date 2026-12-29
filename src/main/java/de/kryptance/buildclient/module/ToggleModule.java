package de.kryptance.buildclient.module;

/** A switch whose state belongs to this client and is saved. */
public abstract class ToggleModule extends Module {

    private boolean enabled;

    protected ToggleModule(Category category, String name, String description) {
        super(category, name, description);
    }

    @Override
    public void activate() {
        setEnabled(!enabled);
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public boolean savesState() {
        return true;
    }
}

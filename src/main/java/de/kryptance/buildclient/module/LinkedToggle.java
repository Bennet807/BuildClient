package de.kryptance.buildclient.module;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** A switch that belongs to another mod. The real state is always read from that mod. */
public class LinkedToggle extends Module {

    private final BooleanSupplier getter;
    private final Consumer<Boolean> setter;

    public LinkedToggle(Category category, String name, String description,
                        BooleanSupplier getter, Consumer<Boolean> setter) {
        super(category, name, description);
        this.getter = getter;
        this.setter = setter;
    }

    @Override
    public void activate() {
        setter.accept(!isEnabled());
    }

    @Override
    public boolean isEnabled() {
        return getter.getAsBoolean();
    }
}

package de.kryptance.buildclient.gui;

import de.kryptance.buildclient.feature.Waypoints;
import de.kryptance.buildclient.feature.WorldData;
import de.kryptance.buildclient.feature.WorldData.Waypoint;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class WaypointScreen extends ListScreen<Waypoint> {

    private final WorldData data = WorldData.get();
    private final List<Button> needSelection = new ArrayList<>();

    public WaypointScreen(Screen parent) {
        super(parent, "Waypoints", "Name for a new or selected waypoint");
    }

    @Override
    protected void addButtons() {
        needSelection.clear();
        button("Add", 34, () -> {
            Waypoints.add(query());
            box.setValue("");
        }).active = data != null;
        needSelection.add(button("Rename", 46, () -> {
            if (!query().isEmpty()) {
                selected.name = query();
                box.setValue("");
                data.save();
            }
        }));
        needSelection.add(button("Colour", 46, () -> {
            int next = 0;
            for (int i = 0; i < Waypoints.COLORS.length; i++) {
                if (Waypoints.COLORS[i] == selected.color) {
                    next = (i + 1) % Waypoints.COLORS.length;
                }
            }
            selected.color = Waypoints.COLORS[next];
            data.save();
        }));
        needSelection.add(button("Group", 44, () -> {
            selected.group = query();
            box.setValue("");
            data.save();
        }));
        needSelection.add(button("Hide", 40, () -> {
            boolean hide = !selected.hidden;
            // With Shift, the whole group of the selected waypoint.
            for (Waypoint w : data.waypoints) {
                if (w == selected || (com.mojang.blaze3d.platform.InputConstants.isKeyDown(minecraft.getWindow(), org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT) || com.mojang.blaze3d.platform.InputConstants.isKeyDown(minecraft.getWindow(), org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT)) && !selected.group.isEmpty() && selected.group.equals(w.group)) {
                    w.hidden = hide;
                }
            }
            data.save();
        }));
        needSelection.add(button("Delete", 46, () -> {
            data.waypoints.remove(selected);
            selected = null;
            data.save();
            updateButtons();
        }));
        updateButtons();
    }

    private void updateButtons() {
        needSelection.forEach(b -> b.active = selected != null);
    }

    @Override
    protected List<Waypoint> items() {
        return data == null ? List.of() : data.waypoints;
    }

    @Override
    protected Row row(Waypoint w) {
        String place = w.x + " " + w.y + " " + w.z + "  " + w.dimension.replaceAll("^.*:(the_)?", "");
        String name = (w.group == null || w.group.isEmpty() ? "" : "[" + w.group + "] ") + w.name;
        return new Row(ItemStack.EMPTY, w.color, w.hidden ? name + " (hidden)" : name, place, w.hidden);
    }

    @Override
    protected void clicked(Waypoint waypoint) {
        updateButtons();
    }

    @Override
    protected String info() {
        return data == null ? "Waypoints don't work in replays."
                : data.waypoints.isEmpty() ? "No waypoints yet. Type a name and click \"Add\"."
                : selected == null ? "Click a waypoint to change it."
                : "Selected: " + selected.name + ". Type a name and click Group to sort it. Shift + Hide hides the whole group.";
    }
}

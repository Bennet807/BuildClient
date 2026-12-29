package de.kryptance.buildclient.gui;

import de.kryptance.buildclient.feature.Projects;
import de.kryptance.buildclient.feature.WorldData;
import de.kryptance.buildclient.feature.WorldData.Project;
import de.kryptance.buildclient.util.Feedback;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class ProjectScreen extends ListScreen<Project> {

    private final WorldData data = WorldData.get();
    private final List<Button> needSelection = new ArrayList<>();

    public ProjectScreen(Screen parent) {
        super(parent, "Projects", "Name for a new project, or a note for the selected one");
    }

    @Override
    protected void addButtons() {
        needSelection.clear();
        button("New", 34, () -> {
            Projects.create(data, query());
            box.setValue("");
        }).active = data != null;
        needSelection.add(button("Note", 36, () -> {
            selected.notes = query();
            box.setValue("");
            data.save();
        }));
        needSelection.add(button("Link", 34, () -> Projects.link(data, selected)));
        needSelection.add(button("To-do", 40, () -> {
            // With text: adds it. Without: ticks off the first one.
            if (!query().isEmpty()) {
                selected.todo.add(query());
                box.setValue("");
            } else if (!selected.todo.isEmpty()) {
                Feedback.show("Done: " + selected.todo.removeFirst());
            }
            data.save();
        }));
        needSelection.add(button("Goal", 34, () -> {
            selected.goal = query();
            box.setValue("");
            data.save();
        }));
        needSelection.add(button("Done", 36, () -> {
            selected.done = !selected.done;
            data.save();
        }));
        needSelection.add(button("Del", 30, () -> {
            data.projects.remove(selected);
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
    protected List<Project> items() {
        return data == null ? List.of() : data.projects;
    }

    @Override
    protected Row row(Project project) {
        String state = project.done ? "done" : project.blueprint != null ? project.percent + "%" : "in progress";
        if (!project.done && !project.todo.isEmpty()) {
            state += ", " + project.todo.size() + " to do";
        }
        return new Row(ItemStack.EMPTY, project.done ? 0xFF6BDB7B : 0xFFFFD24C, project.name,
                state + "   " + project.x + " " + project.y + " " + project.z, project.done);
    }

    @Override
    protected void clicked(Project project) {
        updateButtons();
    }

    @Override
    protected String info() {
        if (!Feedback.current().isEmpty()) {
            return Feedback.current();
        }
        if (selected == null) {
            return items().isEmpty() ? "No projects yet. Type a name and click \"New\"." : "Click a project to see its note.";
        }
        StringBuilder text = new StringBuilder(selected.notes.isEmpty() ? "No note yet." : selected.notes);
        if (!selected.goal.isEmpty()) {
            text.append("  Goal: ").append(selected.goal);
        }
        if (selected.blueprint != null) {
            text.append("  (Blueprint: ").append(selected.blueprint).append(")");
        }
        if (!selected.todo.isEmpty()) {
            text.append("  To do: ").append(String.join(", ", selected.todo)).append(". Empty box + To-do ticks off the first.");
        }
        if (!selected.palette.isEmpty()) {
            text.append("  Palette: ").append(selected.palette.stream()
                    .map(id -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse(id)).getName().getString())
                    .collect(java.util.stream.Collectors.joining(", ")));
        }
        return text.toString();
    }
}

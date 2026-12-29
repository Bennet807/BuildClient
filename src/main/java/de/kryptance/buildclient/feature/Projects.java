package de.kryptance.buildclient.feature;

import de.kryptance.buildclient.feature.WorldData.Project;
import de.kryptance.buildclient.gui.ProjectScreen;
import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.util.Feedback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** Your builds with place, notes and progress. */
public final class Projects {

    private static String blueprint;
    private static int percent;

    private Projects() {
    }

    static void register(ModuleManager modules) {
        modules.add(new ActionModule(Category.PROJECT, "Project list", "Your builds with place, notes and progress.",
                () -> Minecraft.getInstance().setScreen(new ProjectScreen(Minecraft.getInstance().screen))));
    }

    /** Called with the count of the selected blueprint. Linked projects follow it. */
    public static void progress(String blueprintName, int donePercent) {
        blueprint = blueprintName;
        percent = donePercent;
        WorldData data = WorldData.get();
        if (data == null) {
            return;
        }
        boolean changed = false;
        for (Project project : data.projects) {
            if (blueprintName.equals(project.blueprint) && project.percent != donePercent) {
                project.percent = donePercent;
                changed = true;
            }
        }
        if (changed) {
            data.save();
        }
    }

    /** No blueprint is selected any more. */
    public static void noBlueprint() {
        blueprint = null;
    }

    public static void create(WorldData data, String name) {
        BlockPos pos = Minecraft.getInstance().player.blockPosition();
        Project project = new Project();
        project.name = name.isBlank() ? "Project " + (data.projects.size() + 1) : name;
        project.dimension = WorldData.dimension();
        project.x = pos.getX();
        project.y = pos.getY();
        project.z = pos.getZ();
        data.projects.add(project);
        Waypoints.add(project.name);
        Feedback.show("Project \"" + project.name + "\" created, with a waypoint here");
    }

    /** Adds a block to the palette of the nearest project in this dimension. */
    public static void addToPalette(net.minecraft.world.level.block.Block block) {
        WorldData data = WorldData.get();
        if (data == null) {
            return;
        }
        BlockPos here = Minecraft.getInstance().player.blockPosition();
        Project nearest = null;
        double best = 300 * 300;
        for (Project project : data.projects) {
            double d = here.distSqr(new BlockPos(project.x, project.y, project.z));
            if (!project.done && project.dimension.equals(WorldData.dimension()) && d < best) {
                best = d;
                nearest = project;
            }
        }
        if (nearest == null) {
            Feedback.show("No project within 300 blocks. Make one in the project list first.");
            return;
        }
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString();
        if (!nearest.palette.contains(id)) {
            nearest.palette.add(id);
            data.save();
        }
        Feedback.show("Added " + block.getName().getString() + " to \"" + nearest.name + "\"");
    }

    /** Links the blueprint that is selected right now, or removes the link. */
    public static void link(WorldData data, Project project) {
        if (project.blueprint != null) {
            project.blueprint = null;
            Feedback.show("Link removed");
        } else if (blueprint == null) {
            Feedback.show("Load a blueprint first and keep the shopping list on");
        } else {
            project.blueprint = blueprint;
            project.percent = percent;
            Feedback.show("Linked to " + blueprint);
        }
        data.save();
    }
}

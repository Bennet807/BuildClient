package de.kryptance.buildclient.compat;

import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.LinkedToggle;
import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.setting.EnumSetting;
import de.kryptance.buildclient.setting.NumberSetting;
import de.kryptance.buildclient.util.Feedback;
import de.kryptance.buildclient.util.Look;
import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.minihud.Reference;
import fi.dy.masa.minihud.config.RendererToggle;
import fi.dy.masa.minihud.gui.GuiConfigs;
import fi.dy.masa.minihud.gui.GuiShapeManager;
import fi.dy.masa.minihud.renderer.shapes.ShapeBase;
import fi.dy.masa.minihud.renderer.shapes.ShapeCircle;
import fi.dy.masa.minihud.renderer.shapes.ShapeCircleBase;
import fi.dy.masa.minihud.renderer.shapes.ShapeManager;
import fi.dy.masa.minihud.renderer.shapes.ShapeType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

public final class MiniHudBridge {

    public enum Shape {
        SPHERE("sphere"), CIRCLE("circle");

        private final String label;

        Shape(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private MiniHudBridge() {
    }

    public static void register(ModuleManager modules) {
        modules.add(new ActionModule(Category.MODS, "MiniHUD", "Opens all MiniHUD settings.", () -> open(new GuiConfigs())));

        NumberSetting radius = new NumberSetting("Radius", "Size of the shape in blocks.", 8, 1, 100, 1);
        NumberSetting height = new NumberSetting("Height", "Height of a circle in blocks.", 1, 1, 64, 1);
        EnumSetting<Shape> type = new EnumSetting<>("Shape", "Click to change it.", Shape.SPHERE);
        ActionModule shape = modules.add(new ActionModule(Category.OVERLAY, "Add shape here",
                "Shows a guide shape around the block you look at, so you can build along it.", () -> addShape(type.get(), radius.getInt(), height.getInt())));
        shape.add(type);
        shape.add(radius);
        shape.add(height);
        height.visibleWhen(() -> type.get() == Shape.CIRCLE);
        modules.add(new ActionModule(Category.OVERLAY, "Edit shapes", "Change, move or delete your guide shapes.", () -> open(new GuiShapeManager())));

        add(modules, "Show shapes", "Shows or hides all guide shapes.", RendererToggle.SHAPE_RENDERER);
        add(modules, "Light levels", "Shows light levels on the ground, so you can see where monsters can spawn.", RendererToggle.OVERLAY_LIGHT_LEVEL);
        add(modules, "Block grid", "Draws a grid around you.", RendererToggle.OVERLAY_BLOCK_GRID);
        add(modules, "Chunk borders", "Shows the borders of the chunk you are in.", RendererToggle.DEBUG_CHUNK_BORDER);
        add(modules, "Biome borders", "Shows where one biome ends and the next begins.", RendererToggle.OVERLAY_BIOME_BORDER);
        add(modules, "Beacon range", "Shows how far beacons reach.", RendererToggle.OVERLAY_BEACON_RANGE);
        add(modules, "Conduit range", "Shows how far conduits reach.", RendererToggle.OVERLAY_CONDUIT_RANGE);
        add(modules, "Lightning rod range", "Shows the area a lightning rod protects.", RendererToggle.OVERLAY_LIGHTNING_ROD_RANGE);
    }

    private static void open(GuiBase gui) {
        gui.setParent(Minecraft.getInstance().screen);
        GuiBase.openGui(gui);
    }

    private static void add(ModuleManager modules, String name, String text, RendererToggle toggle) {
        modules.add(new LinkedToggle(Category.OVERLAY, name, text + "\nFrom MiniHUD.", toggle::getBooleanValue, on -> {
            toggle.setBooleanValue(on);
            LinkedConfigs.changed(Reference.MOD_ID);
        }));
    }

    private static void addShape(Shape type, int radius, int height) {
        BlockPos pos = Look.block(64);
        ShapeBase shape = (type == Shape.SPHERE ? ShapeType.SPHERE_BLOCKY : ShapeType.CIRCLE).createShape();
        if (shape instanceof ShapeCircleBase round) {
            round.setCenter(Vec3.atCenterOf(pos));
            round.setRadius(radius);
        }
        if (shape instanceof ShapeCircle circle) {
            circle.setHeight(height);
        }
        if (!shape.isEnabled()) {
            shape.toggleEnabled();
        }
        ShapeManager.INSTANCE.addShape(shape);
        if (!RendererToggle.SHAPE_RENDERER.getBooleanValue()) {
            RendererToggle.SHAPE_RENDERER.setBooleanValue(true);
            LinkedConfigs.changed(Reference.MOD_ID);
        }
        Feedback.show("Added a " + type + " with radius " + radius);
    }
}

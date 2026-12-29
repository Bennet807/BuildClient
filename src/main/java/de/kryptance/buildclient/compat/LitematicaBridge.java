package de.kryptance.buildclient.compat;

import de.kryptance.buildclient.gui.BlueprintScreen;
import de.kryptance.buildclient.gui.PictureScreen;
import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.LinkedToggle;
import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.util.Feedback;
import de.kryptance.buildclient.util.Look;
import fi.dy.masa.litematica.Reference;
import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.data.SchematicHolder;
import fi.dy.masa.litematica.gui.GuiAreaSelectionManager;
import fi.dy.masa.litematica.gui.GuiMainMenu;
import fi.dy.masa.litematica.gui.GuiMaterialList;
import fi.dy.masa.litematica.gui.GuiPlacementConfiguration;
import fi.dy.masa.litematica.gui.GuiSchematicVerifier;
import fi.dy.masa.litematica.materials.MaterialListBase;
import fi.dy.masa.litematica.schematic.LitematicaSchematic;
import fi.dy.masa.litematica.schematic.SchematicMetadata;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacement;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacementManager;
import fi.dy.masa.malilib.config.options.ConfigBoolean;
import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.malilib.gui.Message;
import fi.dy.masa.malilib.gui.interfaces.IMessageConsumer;
import fi.dy.masa.malilib.util.InfoUtils;
import fi.dy.masa.malilib.util.LayerMode;
import fi.dy.masa.malilib.util.LayerRange;
import fi.dy.masa.malilib.util.StringUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.Stream;

public final class LitematicaBridge {

    private static final Category C = Category.BLUEPRINT;

    private static final IMessageConsumer MESSAGES = new IMessageConsumer() {
        @Override
        public void addMessage(Message.MessageType type, String key, Object... args) {
            Feedback.show(StringUtils.translate(key, args));
        }

        @Override
        public void addMessage(Message.MessageType type, int time, String key, Object... args) {
            addMessage(type, key, args);
        }
    };

    private LitematicaBridge() {
    }

    public static void register(ModuleManager modules) {
        modules.add(new ActionModule(Category.MODS, "Litematica", "Opens the Litematica menu.", () -> open(new GuiMainMenu())));

        modules.add(new ActionModule(C, "Load blueprint", "Pick a blueprint from your schematics folder and show it in the world.",
                () -> Minecraft.getInstance().setScreen(new BlueprintScreen(Minecraft.getInstance().screen))));
        onPlacement(modules, "Move here", "Moves the blueprint to the block you look at.",
                p -> unlocked(p, () -> p.setOrigin(target(), InfoUtils.INFO_MESSAGE_CONSUMER)));
        onPlacement(modules, "Rotate", "Turns the blueprint by 90 degrees.", p -> unlocked(p,
                () -> p.setRotation(p.getRotation().getRotated(Rotation.CLOCKWISE_90), MESSAGES)));
        onPlacement(modules, "Mirror", "Mirrors the blueprint. Click again for the other direction.", p -> unlocked(p,
                () -> p.setMirror(Mirror.values()[(p.getMirror().ordinal() + 1) % 3], MESSAGES)));
        modules.add(new LinkedToggle(C, "Lock position", "Protects the blueprint from being moved by accident.",
                () -> placement() != null && placement().isLocked(), on -> placement().toggleLocked()))
                .visibleWhen(() -> placement() != null);
        onPlacement(modules, "Exact position", "Type in the exact position of the blueprint.", p -> open(new GuiPlacementConfiguration(p)));
        onPlacement(modules, "Material list", "Shows every block you need.", p -> {
            MaterialListBase list = p.getMaterialList();
            DataManager.setMaterialList(list);
            open(new GuiMaterialList(list));
        });
        onPlacement(modules, "Check for mistakes", "Compares what you built with the blueprint.", p -> open(new GuiSchematicVerifier(p)));
        onPlacement(modules, "Remove blueprint", "Takes the blueprint out of the world. The file stays.", p -> {
            manager().removeSchematicPlacement(p);
            Feedback.show("Removed " + p.getName() + " from the world");
        });

        toggle(modules, "Show blueprint", "Shows or hides all blueprints.", Configs.Visuals.ENABLE_RENDERING);
        toggle(modules, "See-through blocks", "Draws blueprint blocks slightly transparent.", Configs.Visuals.RENDER_BLOCKS_AS_TRANSLUCENT);
        toggle(modules, "Easy place", "Helps you click each blueprint block into the right place. Many other servers forbid this.", Configs.Generic.EASY_PLACE_MODE);

        modules.add(new LinkedToggle(C, "Layer by layer", "Only shows the blueprint up to one height. Starts at your feet.",
                () -> layers().getLayerMode() == LayerMode.ALL_BELOW, on -> {
            if (on) {
                layers().setLayerMode(LayerMode.ALL_BELOW, false);
                layers().setLayerBelow(Minecraft.getInstance().player.blockPosition().getY());
            } else {
                layers().setLayerMode(LayerMode.ALL, false);
            }
        }));
        layerStep(modules, "Layer up", "Shows one more layer.", 1);
        layerStep(modules, "Layer down", "Shows one layer less.", -1);
        modules.add(new ActionModule(C, "Save an area", "Select an area of the world and save it as a blueprint.",
                () -> open(new GuiAreaSelectionManager())));

        ShapeMaker.register(modules);
        modules.add(new ActionModule(C, "Picture to blocks", "Turns a picture into a blueprint, for pixel art and maps.",
                () -> Minecraft.getInstance().setScreen(new PictureScreen(Minecraft.getInstance().screen))));

        modules.add(new ShoppingListHud());
    }

    private static void layerStep(ModuleManager modules, String name, String text, int step) {
        modules.add(new ActionModule(C, name, text, () -> {
            layers().moveLayer(step);
            Feedback.show("Blueprint shown up to height " + layers().getLayerBelow());
        })).visibleWhen(() -> layers().getLayerMode() == LayerMode.ALL_BELOW);
    }

    private static void toggle(ModuleManager modules, String name, String text, ConfigBoolean config) {
        modules.add(new LinkedToggle(C, name, text + "\nFrom Litematica.", config::getBooleanValue, on -> {
            config.setBooleanValue(on);
            LinkedConfigs.changed(Reference.MOD_ID);
        }));
    }

    private static void onPlacement(ModuleManager modules, String name, String text, Consumer<SchematicPlacement> action) {
        modules.add(new ActionModule(C, name, text, () -> action.accept(placement()))).visibleWhen(() -> placement() != null);
    }

    private static void unlocked(SchematicPlacement placement, Runnable action) {
        if (placement.isLocked()) {
            Feedback.show("The blueprint is locked. Turn off \"Lock position\" first.");
        } else {
            action.run();
        }
    }

    private static void open(GuiBase gui) {
        gui.setParent(Minecraft.getInstance().screen);
        GuiBase.openGui(gui);
    }

    private static SchematicPlacementManager manager() {
        return DataManager.getSchematicPlacementManager();
    }

    private static LayerRange layers() {
        return DataManager.getRenderLayerRange();
    }

    /** The selected blueprint. Falls back to the only one if none is selected. */
    static SchematicPlacement placement() {
        SchematicPlacement selected = manager().getSelectedSchematicPlacement();
        if (selected == null && manager().getAllSchematicsPlacements().size() == 1) {
            return manager().getAllSchematicsPlacements().getFirst();
        }
        return selected;
    }

    /** Name of the selected blueprint, or null. */
    static String placementName() {
        SchematicPlacement placement = placement();
        return placement == null ? null : placement.getName();
    }

    /** Next to the face you look at, like placing a block. */
    static BlockPos target() {
        BlockHitResult hit = Look.hit(64);
        return hit == null ? Minecraft.getInstance().player.blockPosition() : hit.getBlockPos().relative(hit.getDirection());
    }

    // ---- used by BlueprintScreen ------------------------------------------------------------

    /** A file that was read, ready to be placed. */
    public static final class Blueprint {
        private final LitematicaSchematic schematic;
        public final String name;
        public final String details;

        private Blueprint(LitematicaSchematic schematic, String fileName) {
            SchematicMetadata meta = schematic.getMetadata();
            String metaName = meta.getName();
            this.schematic = schematic;
            this.name = metaName == null || metaName.isBlank() ? fileName : metaName;
            var size = meta.getEnclosingSize();
            this.details = String.format(Locale.ROOT, "%d wide, %d high, %d long. %,d blocks.",
                    size.getX(), size.getY(), size.getZ(), meta.getTotalBlocks());
        }
    }

    public static Path folder() {
        return DataManager.getSchematicsBaseDirectory();
    }

    public static List<Path> files() {
        try (Stream<Path> files = Files.walk(folder(), 4)) {
            return files.filter(f -> f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".litematic"))
                    .sorted(Comparator.comparing(f -> f.getFileName().toString().toLowerCase(Locale.ROOT))).toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** @return null if the file could not be read */
    public static Blueprint read(Path file) {
        String name = file.getFileName().toString();
        LitematicaSchematic schematic = LitematicaSchematic.createFromFile(file.getParent(), name);
        return schematic == null ? null : new Blueprint(schematic, name);
    }

    public static void place(Blueprint blueprint) {
        place(blueprint, target());
    }

    static void place(Blueprint blueprint, BlockPos origin) {
        SchematicHolder.getInstance().addSchematic(blueprint.schematic, true);
        SchematicPlacement placement = SchematicPlacement.createFor(blueprint.schematic, origin, blueprint.name, true, true);
        manager().addSchematicPlacement(placement, false);
        manager().setSelectedSchematicPlacement(placement);
        if (!Configs.Visuals.ENABLE_RENDERING.getBooleanValue()) {
            Configs.Visuals.ENABLE_RENDERING.setBooleanValue(true);
            LinkedConfigs.changed(Reference.MOD_ID);
        }
        Feedback.show("Placed " + blueprint.name);
    }
}

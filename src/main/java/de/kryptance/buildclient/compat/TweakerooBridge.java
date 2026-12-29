package de.kryptance.buildclient.compat;

import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.LinkedToggle;
import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.util.Feedback;
import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.tweakeroo.Reference;
import fi.dy.masa.tweakeroo.config.FeatureToggle;
import fi.dy.masa.tweakeroo.config.Hotkeys;
import fi.dy.masa.tweakeroo.gui.GuiConfigs;
import net.minecraft.client.Minecraft;

public final class TweakerooBridge {

    private TweakerooBridge() {
    }

    public static void register(ModuleManager modules) {
        modules.add(new ActionModule(Category.MODS, "Tweakeroo", "Opens all Tweakeroo settings.", () -> {
            GuiConfigs gui = new GuiConfigs();
            gui.setParent(Minecraft.getInstance().screen);
            GuiBase.openGui(gui);
        }));

        // Only building helpers. Reach, auto-clicker and similar tweaks are left out on purpose.
        Category c = Category.TWEAKS;
        add(modules, c, "Refill hand", "Puts a new stack in your hand when the current one runs out.", FeatureToggle.TWEAK_HAND_RESTOCK);
        add(modules, c, "Flexible placing", "Place blocks with another rotation or offset while holding the Tweakeroo hotkeys.", FeatureToggle.TWEAK_FLEXIBLE_BLOCK_PLACEMENT);
        add(modules, c, "Random hotbar slot", "Picks a random hotbar slot after each block. Good for mixed walls and paths.", FeatureToggle.TWEAK_HOTBAR_SLOT_RANDOMIZER);
        add(modules, c, "Cycle hotbar slots", "Moves to the next hotbar slot after each block.", FeatureToggle.TWEAK_HOTBAR_SLOT_CYCLE);
        modules.add(new LinkedToggle(c, "Hotbar swap", "Swap the hotbar with an inventory row. Needs a key in Tweakeroo, see there under Generic Hotkeys.\nFrom Tweakeroo.",
                FeatureToggle.TWEAK_HOTBAR_SWAP::getBooleanValue, on -> {
            FeatureToggle.TWEAK_HOTBAR_SWAP.setBooleanValue(on);
            LinkedConfigs.changed(Reference.MOD_ID);
            if (on && Hotkeys.HOTBAR_SWAP_BASE.getKeybind().getKeys().isEmpty()) {
                Feedback.show("Set a key first: Tweakeroo > Generic Hotkeys > hotbarSwapBase");
            }
        }));
        add(modules, c, "Place in a line only", "Only lets you place blocks in a line, plane or similar pattern.", FeatureToggle.TWEAK_PLACEMENT_RESTRICTION);
        add(modules, c, "Place on a grid", "Only lets you place blocks at a fixed distance.", FeatureToggle.TWEAK_PLACEMENT_GRID);
        add(modules, c, "Break in a line only", "Only lets you break blocks in a line, plane or similar pattern.", FeatureToggle.TWEAK_BREAKING_RESTRICTION);
        add(modules, c, "Protect tools", "Swaps away a tool that is about to break.", FeatureToggle.TWEAK_SWAP_ALMOST_BROKEN_TOOLS);
        add(modules, c, "Snap view", "Locks your view to fixed angles, useful for straight lines.", FeatureToggle.TWEAK_SNAP_AIM);
        add(modules, c, "Shulker preview", "Shows what is in a shulker box when you hover over it with Shift.", FeatureToggle.TWEAK_SHULKERBOX_DISPLAY);
        add(modules, c, "Creative fly speed", "Uses the fly speed presets from Tweakeroo.", FeatureToggle.TWEAK_FLY_SPEED);

        c = Category.VIEW;
        add(modules, c, "Full brightness", "Makes dark places bright.", FeatureToggle.TWEAK_GAMMA_OVERRIDE);
        add(modules, c, "Clear water", "See better under water.", FeatureToggle.TWEAK_WATER_VISIBILITY);
    }

    private static void add(ModuleManager modules, Category category, String name, String text, FeatureToggle tweak) {
        modules.add(new LinkedToggle(category, name, text + "\nFrom Tweakeroo.", tweak::getBooleanValue, on -> {
            tweak.setBooleanValue(on);
            LinkedConfigs.changed(Reference.MOD_ID);
        }));
    }
}

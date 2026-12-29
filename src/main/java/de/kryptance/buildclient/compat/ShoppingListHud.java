package de.kryptance.buildclient.compat;

import de.kryptance.buildclient.feature.ChestMemory;
import de.kryptance.buildclient.feature.Projects;
import de.kryptance.buildclient.hud.HudModule;
import de.kryptance.buildclient.setting.BooleanSetting;
import de.kryptance.buildclient.setting.NumberSetting;
import fi.dy.masa.litematica.materials.IMaterialList;
import fi.dy.masa.litematica.materials.MaterialListEntry;
import fi.dy.masa.litematica.materials.MaterialListUtils;
import fi.dy.masa.litematica.scheduler.TaskScheduler;
import fi.dy.masa.litematica.scheduler.tasks.TaskCountBlocksPlacement;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacement;
import fi.dy.masa.litematica.util.BlockInfoListType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Progress and missing blocks of the selected blueprint. Counting is done by Litematica. */
final class ShoppingListHud extends HudModule implements IMaterialList {

    private final NumberSetting rows = add(new NumberSetting("Rows", "How many kinds of blocks to show.", 8, 1, 20, 1));
    private final NumberSetting interval = add(new NumberSetting("Recount (sec)", "How often the blueprint is counted again.", 5, 2, 60, 1));
    private final BooleanSetting hideOwned = add(new BooleanSetting("Hide owned", "Hides blocks you already carry enough of.", false));

    private final BooleanSetting chestStock = add(new BooleanSetting("Chest stock", "Also shows how many are in the chests you opened before.", true));

    private List<MaterialListEntry> entries = List.of();
    private SchematicPlacement counted;
    private TaskCountBlocksPlacement task;
    private int ticksToNextCount;
    /** Ticks since Litematica dropped our task without giving a result. */
    private int lostTicks;

    ShoppingListHud() {
        super("Shopping list", "Shows how much of the blueprint is done and which blocks are still missing.", 1, 0.3);
        setEnabled(true);
    }

    @Override
    public void tick() {
        SchematicPlacement placement = isEnabled() && !ReplayState.inReplay() ? LitematicaBridge.placement() : null;
        TaskScheduler scheduler = TaskScheduler.getInstanceClient();
        if (placement != counted) {
            if (task != null) {
                scheduler.removeTask(task);
                task = null;
            }
            entries = List.of();
            counted = placement;
            ticksToNextCount = 0;
        }
        if (placement == null) {
            Projects.noBlueprint();
            return;
        }
        // Never two counts at once: a count waits while parts of the blueprint are out of range.
        if (task != null) {
            lostTicks = scheduler.getAllTasks().contains(task) ? 0 : lostTicks + 1;
            if (lostTicks > 40) {
                task = null;
            }
        } else if (ticksToNextCount-- <= 0) {
            lostTicks = 0;
            ticksToNextCount = interval.getInt() * 20;
            task = new TaskCountBlocksPlacement(placement, this, false);
            scheduler.scheduleTask(task, 20);
        }
        Minecraft mc = Minecraft.getInstance();
        if (!entries.isEmpty() && mc.player.tickCount % 10 == 0) {
            MaterialListUtils.updateAvailableCounts(entries, mc.player);
        }
    }

    @Override
    public void setMaterialListEntries(List<MaterialListEntry> list) {
        List<MaterialListEntry> sorted = new ArrayList<>(list);
        sorted.sort(Comparator.comparingInt(MaterialListEntry::getCountMissing).reversed());
        entries = sorted;
        long total = 0;
        long missing = 0;
        for (MaterialListEntry entry : sorted) {
            total += entry.getCountTotal();
            missing += entry.getCountMissing();
        }
        if (counted != null && total > 0) {
            Projects.progress(counted.getName(), (int) ((total - missing) * 100 / total));
        }
        task = null;
    }

    @Override
    public BlockInfoListType getMaterialListType() {
        return BlockInfoListType.ALL;
    }

    @Override
    protected List<Line> lines(Minecraft mc) {
        if (counted == null) {
            return List.of();
        }
        List<Line> lines = new ArrayList<>();
        if (entries.isEmpty()) {
            lines.add(Line.of(counted.getName()));
            lines.add(Line.of(task != null ? "Counting... (go closer if this stays)" : "No blocks to show"));
            return lines;
        }
        long total = 0;
        long missing = 0;
        for (MaterialListEntry entry : entries) {
            total += entry.getCountTotal();
            missing += entry.getCountMissing();
        }
        long percent = total == 0 ? 0 : (total - missing) * 100 / total;
        lines.add(Line.of(counted.getName() + ": " + percent + "%"));
        lines.add(Line.of((total - missing) + " / " + total + " blocks"));
        int shown = 0;
        int more = 0;
        for (MaterialListEntry entry : entries) {
            int need = entry.getCountMissing();
            boolean enough = entry.getCountAvailable() >= need;
            if (need <= 0 || enough && hideOwned.get()) {
                continue;
            }
            if (shown >= rows.getInt()) {
                more++;
                continue;
            }
            shown++;
            String text = stacks(entry.getStack(), need);
            int have = entry.getCountAvailable();
            if (have > 0 && !enough) {
                text += ", have " + have;
            }
            int stored = chestStock.get() && !enough ? ChestMemory.count(entry.getStack().getItem()) : 0;
            lines.add(new Line(entry.getStack(), stored > 0 ? text + ", chests: " + stored : text, enough ? 0xFF6BDB7B : 0));
        }
        if (more > 0) {
            lines.add(Line.of("+ " + more + " more"));
        }
        return lines;
    }

    /** 200 of a 64-stack item becomes "200 (3x64 + 8)". From a full shulker box on: "2000 (1 box + 4x64 + 16)". */
    private static String stacks(ItemStack item, int count) {
        int size = item.getMaxStackSize();
        if (size <= 1 || count <= size) {
            return String.valueOf(count);
        }
        int box = size * 27;
        int boxes = count / box;
        int left = count % box;
        int rest = left % size;
        StringBuilder text = new StringBuilder(count + " (");
        if (boxes > 0) {
            text.append(boxes).append(boxes == 1 ? " box" : " boxes");
        }
        if (left / size > 0) {
            text.append(boxes > 0 ? " + " : "").append(left / size).append("x").append(size);
        }
        if (rest > 0) {
            text.append(" + ").append(rest);
        }
        return text.append(")").toString();
    }
}

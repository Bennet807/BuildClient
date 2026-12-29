package de.kryptance.buildclient.gui;

import de.kryptance.buildclient.feature.ChestMemory;
import de.kryptance.buildclient.feature.WorldData;
import de.kryptance.buildclient.feature.WorldData.Chest;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Every item in every remembered chest, one row per item and chest. */
public final class ChestScreen extends ListScreen<ChestScreen.Entry> {

    record Entry(ItemStack stack, String name, int count, Chest chest, int distance) {
    }

    private final List<Entry> all = new ArrayList<>();
    private final int chests;
    private String shownQuery;
    private List<Entry> shown = List.of();
    /** One row per item with the amount in all chests together. */
    private boolean totals;
    private final List<Entry> summed = new ArrayList<>();

    public ChestScreen(Screen parent) {
        super(parent, "Find item", "Type an item name");
        WorldData data = WorldData.get();
        chests = data == null ? 0 : data.chests.size();
        if (data == null) {
            return;
        }
        BlockPos here = net.minecraft.client.Minecraft.getInstance().player.blockPosition();
        String dimension = WorldData.dimension();
        for (Chest chest : data.chests.values()) {
            int distance = chest.dimension.equals(dimension) ? (int) Math.sqrt(here.distSqr(chest.pos())) : -1;
            chest.items.forEach((id, count) -> {
                ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
                if (!stack.isEmpty()) {
                    all.add(new Entry(stack, stack.getHoverName().getString(), count, chest, distance));
                }
            });
        }
        all.sort(Comparator.comparing(Entry::name).thenComparing(Comparator.comparingInt(Entry::count).reversed()));
        java.util.Map<String, Entry> byName = new java.util.LinkedHashMap<>();
        java.util.Map<String, Integer> chestCount = new java.util.HashMap<>();
        for (Entry e : all) {
            byName.merge(e.name, new Entry(e.stack, e.name, e.count, null, 0),
                    (a, b) -> new Entry(a.stack, a.name, a.count + b.count, null, 0));
            chestCount.merge(e.name, 1, Integer::sum);
        }
        byName.values().forEach(e -> summed.add(new Entry(e.stack, e.name, e.count, null, chestCount.get(e.name))));
        summed.sort(Comparator.comparingInt(Entry::count).reversed());
    }

    @Override
    protected void addButtons() {
        button("Totals", 50, () -> {
            totals = !totals;
            shownQuery = null;
        });
    }

    @Override
    protected List<Entry> items() {
        String query = query().toLowerCase(Locale.ROOT);
        if (!query.equals(shownQuery)) {
            shownQuery = query;
            shown = (totals ? summed : all).stream().filter(e -> e.name.toLowerCase(Locale.ROOT).contains(query)
                    || BuiltInRegistries.ITEM.getKey(e.stack.getItem()).getPath().contains(query.replace(' ', '_'))).toList();
        }
        return shown;
    }

    @Override
    protected Row row(Entry e) {
        if (e.chest == null) {
            return new Row(e.stack, 0, e.count + "x " + e.name, "in " + e.distance + (e.distance == 1 ? " chest" : " chests"), false);
        }
        long days = e.chest.seen == 0 ? -1 : (System.currentTimeMillis() - e.chest.seen) / 86_400_000L;
        String age = days < 0 ? "" : days == 0 ? ", today" : days == 1 ? ", yesterday" : ", " + days + " days ago";
        String place = e.chest.dimension.equals("ender") ? "Ender chest"
                : e.distance >= 0 ? e.chest.name + ", " + e.distance + "m"
                : e.chest.name + ", " + e.chest.dimension.replaceAll("^.*:(the_)?", "");
        // Not looked inside for a week: others may have changed it.
        return new Row(e.stack, 0, e.count + "x " + e.name, place + age, days > 7);
    }

    @Override
    protected void clicked(Entry entry) {
        if (entry.chest == null) {
            totals = false;
            box.setValue(entry.name);
            shownQuery = null;
            return;
        }
        ChestMemory.mark(entry.chest);
        minecraft.setScreen(null);
    }

    @Override
    protected String info() {
        if (chests == 0) {
            return "Nothing saved yet. Open a chest once and it is remembered.";
        }
        long total = items().stream().mapToLong(Entry::count).sum();
        if (totals) {
            return total + " items of " + items().size() + " kinds in " + chests + " chests. Click one to see its chests.";
        }
        return total + " items in " + items().stream().map(Entry::chest).distinct().count() + " of " + chests
                + " chests. Click one to mark its chest. Grey: not opened for a week.";
    }
}

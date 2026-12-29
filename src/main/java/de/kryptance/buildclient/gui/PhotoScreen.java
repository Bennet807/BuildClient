package de.kryptance.buildclient.gui;

import de.kryptance.buildclient.feature.Photos;
import de.kryptance.buildclient.feature.WorldData;
import de.kryptance.buildclient.feature.WorldData.PhotoSpot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PhotoScreen extends ListScreen<PhotoSpot> {

    private final WorldData data = WorldData.get();
    private final List<Button> needSelection = new ArrayList<>();
    private final Map<PhotoSpot, Integer> counts = new HashMap<>();

    public PhotoScreen(Screen parent) {
        super(parent, "Progress photos", "Name for a new photo spot");
    }

    @Override
    protected void addButtons() {
        needSelection.clear();
        counts.clear();
        items().forEach(spot -> counts.put(spot, Photos.photos(spot).size()));
        button("New here", 52, () -> {
            minecraft.setScreen(null);
            Photos.create(query());
        }).active = data != null;
        needSelection.add(button("Go there", 52, () -> {
            minecraft.setScreen(null);
            Photos.guideTo(selected);
        }));
        needSelection.add(button("Compare", 48, () -> minecraft.setScreen(new CompareScreen(this, selected))));
        needSelection.add(button("Video", 36, () -> Photos.video(selected)));
        needSelection.add(button("Folder", 38, () -> Util.getPlatform().openPath(Photos.folder(selected))));
        needSelection.add(button("Delete", 38, () -> {
            // Only forgets the spot. The photos stay in the folder.
            data.photoSpots.remove(selected);
            data.save();
            selected = null;
            updateButtons();
        }));
        updateButtons();
    }

    private void updateButtons() {
        needSelection.forEach(b -> b.active = selected != null);
    }

    @Override
    protected List<PhotoSpot> items() {
        return data == null ? List.of() : data.photoSpots;
    }

    @Override
    protected Row row(PhotoSpot spot) {
        return new Row(ItemStack.EMPTY, 0, spot.name, counts.getOrDefault(spot, 0) + " photos", false);
    }

    @Override
    protected void clicked(PhotoSpot spot) {
        updateButtons();
    }

    @Override
    protected String info() {
        String message = de.kryptance.buildclient.util.Feedback.current();
        return !message.isEmpty() ? message : items().isEmpty() ? "No photo spots yet. Look at your build and click \"New here\"."
                : "Deleting a spot keeps its photos in the folder.";
    }
}

package de.kryptance.buildclient.gui;

import com.mojang.blaze3d.platform.NativeImage;
import de.kryptance.buildclient.BuildClient;
import de.kryptance.buildclient.feature.Photos;
import de.kryptance.buildclient.feature.WorldData.PhotoSpot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Two photos on top of each other. Move the mouse to slide between before and after. */
public final class CompareScreen extends Screen {

    private final Screen parent;
    private final PhotoSpot spot;
    private final List<Path> photos;
    private final Side before;
    private final Side after;

    public CompareScreen(Screen parent, PhotoSpot spot) {
        super(Component.literal("Before and after"));
        this.parent = parent;
        this.spot = spot;
        photos = Photos.photos(spot);
        before = new Side("before", 0);
        after = new Side("after", Math.max(0, photos.size() - 1));
    }

    private final class Side {
        private final Identifier id;
        private int index;
        private boolean loaded;
        private int imageWidth = 16;
        private int imageHeight = 9;

        Side(String name, int index) {
            this.id = Identifier.fromNamespaceAndPath("buildclient", "photo_" + name);
            this.index = index;
        }

        void show(int wanted) {
            index = Math.clamp(wanted, 0, Math.max(0, photos.size() - 1));
            free();
            if (photos.isEmpty()) {
                return;
            }
            try (InputStream in = Files.newInputStream(photos.get(index))) {
                NativeImage image = NativeImage.read(in);
                imageWidth = image.getWidth();
                imageHeight = image.getHeight();
                // The texture owns the image from here on and frees it.
                minecraft.getTextureManager().register(id, new DynamicTexture(id::toString, image));
                loaded = true;
            } catch (Exception e) {
                BuildClient.LOGGER.error("Could not open {}", photos.get(index), e);
            }
        }

        void free() {
            if (loaded) {
                minecraft.getTextureManager().release(id);
                loaded = false;
            }
        }

        String label() {
            return photos.isEmpty() ? "" : photos.get(index).getFileName().toString().replace(".png", "").replace('_', ' ');
        }

        /** Fits the photo into the window and draws the part between two x positions. */
        void draw(GuiGraphics graphics, int fromX, int toX) {
            if (!loaded || toX <= fromX) {
                return;
            }
            double scale = Math.min((double) width / imageWidth, (double) (height - 34) / imageHeight);
            int w = (int) (imageWidth * scale);
            int h = (int) (imageHeight * scale);
            graphics.enableScissor(fromX, 0, toX, height - 34);
            graphics.blit(RenderPipelines.GUI_TEXTURED, id, (width - w) / 2, (height - 34 - h) / 2, 0f, 0f, w, h, w, h);
            graphics.disableScissor();
        }
    }

    @Override
    protected void init() {
        before.show(before.index);
        after.show(after.index);
        int y = height - 27;
        add("<", 6, y, 20, () -> before.show(before.index - 1));
        add(">", 28, y, 20, () -> before.show(before.index + 1));
        add("Back", width / 2 - 30, y, 60, this::onClose);
        add("<", width - 48, y, 20, () -> after.show(after.index - 1));
        add(">", width - 26, y, 20, () -> after.show(after.index + 1));
    }

    private void add(String label, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xFF101215);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        int split = mouseY < height - 34 ? mouseX : width / 2;
        before.draw(graphics, 0, split);
        after.draw(graphics, split, width);
        graphics.fill(split - 1, 0, split + 1, height - 34, Theme.ACCENT);
        graphics.drawString(font, "Before: " + before.label(), 54, height - 21, Theme.TEXT);
        String text = "After: " + after.label();
        graphics.drawString(font, text, width - 54 - font.width(text), height - 21, Theme.TEXT);
        if (photos.size() < 2) {
            graphics.drawString(font, "Only one photo of \"" + spot.name + "\" so far. Use \"Go there\" for the next one.", 8, 8, Theme.TEXT);
        }
    }

    @Override
    public void removed() {
        before.free();
        after.free();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

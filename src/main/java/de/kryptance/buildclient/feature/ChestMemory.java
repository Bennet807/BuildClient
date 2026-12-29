package de.kryptance.buildclient.feature;

import de.kryptance.buildclient.feature.WorldData.Chest;
import de.kryptance.buildclient.gui.ChestScreen;
import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.module.ToggleModule;
import de.kryptance.buildclient.util.Feedback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Remembers what was in the chests you opened yourself. It never looks into closed ones. */
public final class ChestMemory extends ToggleModule implements HudLayer {

    private static final String ENDER = "ender";

    private static BlockPos clicked;
    private static long clickedAt;
    private static Chest marked;
    private static long markedUntil;

    /** The chest that is open right now, or null. */
    private String openKey;
    private Chest open;
    private int openTicks;
    /** Key of the second half of a double chest, or null. */
    private String otherHalf;
    private Map<String, Integer> totals = Map.of();
    private static ChestMemory instance;

    private ChestMemory() {
        super(Category.PLACES, "Remember chests", "Remembers what is in the chests, barrels and shulker boxes you open.");
        setEnabled(true);
        instance = this;
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide()) {
                clicked = hit.getBlockPos();
                clickedAt = System.currentTimeMillis();
            }
            return InteractionResult.PASS;
        });
    }

    static void register(ModuleManager modules) {
        modules.add(new ActionModule(Category.PLACES, "Find item", "Search all chests you have opened. Click a result to mark the chest.",
                () -> Minecraft.getInstance().setScreen(new ChestScreen(Minecraft.getInstance().screen))));
        modules.add(new ChestMemory());
    }

    /** How many of an item are in the remembered chests of this world. */
    public static int count(Item item) {
        return instance == null || !instance.isEnabled() ? 0
                : instance.totals.getOrDefault(BuiltInRegistries.ITEM.getKey(item).toString(), 0);
    }

    public static void mark(Chest chest) {
        marked = chest;
        markedUntil = System.currentTimeMillis() + 60_000;
        Feedback.show(chest.dimension.equals(ENDER) ? "It is in your ender chest"
                : chest.dimension.equals(WorldData.dimension()) ? "The chest is marked for one minute"
                : "That chest is in another dimension: " + chest.dimension.replace("minecraft:", ""));
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        WorldData data = WorldData.get();
        if (data == null || !isEnabled()) {
            open = null;
            return;
        }
        if (mc.screen instanceof AbstractContainerScreen<?> screen && isStorage(screen.getMenu())) {
            if (open == null && clicked != null && System.currentTimeMillis() - clickedAt < 3000) {
                start(mc.level, clicked);
                clicked = null;
            }
            if (open != null) {
                read(screen, mc);
            }
        } else if (open != null) {
            finish(data);
        }
        if (mc.player.tickCount % 20 == 0) {
            forgetRemoved(data, mc.level);
            Map<String, Integer> sum = new HashMap<>();
            data.chests.values().forEach(chest -> chest.items.forEach((item, count) -> sum.merge(item, count, Integer::sum)));
            totals = sum;
        }
        if (marked != null && System.currentTimeMillis() < markedUntil && marked.dimension.equals(WorldData.dimension())) {
            try (var ignored = mc.collectPerTickGizmos()) {
                Gizmos.cuboid(marked.pos(), 0.02f, GizmoStyle.strokeAndFill(0xFFFFD24C, 3, 0x40FFD24C)).setAlwaysOnTop();
            }
        }
    }

    /** Not the creative inventory, furnaces, villagers and so on. */
    private static boolean isStorage(AbstractContainerMenu menu) {
        return menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu || menu instanceof HopperMenu || menu instanceof DispenserMenu;
    }

    private void start(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        boolean ender = state.getBlock() instanceof EnderChestBlock;
        if (!ender && !(level.getBlockEntity(pos) instanceof Container)) {
            return;
        }
        BlockPos main = mainHalf(pos, state);
        open = new Chest();
        open.dimension = ender ? ENDER : WorldData.dimension();
        open.x = main.getX();
        open.y = main.getY();
        open.z = main.getZ();
        open.name = state.getBlock().getName().getString();
        openTicks = 0;
        otherHalf = null;
        if (!ender && state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos connected = ChestBlock.getConnectedBlockPos(pos, state);
            otherHalf = key(open.dimension, connected.equals(main) ? pos : connected);
        }
        openKey = ender ? ENDER : key(open.dimension, main);
    }

    private static String key(String dimension, BlockPos pos) {
        return dimension + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    /** Both halves of a double chest must give the same position. */
    private static BlockPos mainHalf(BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = ChestBlock.getConnectedBlockPos(pos, state);
            return other.compareTo(pos) < 0 ? other : pos;
        }
        return pos;
    }

    private void read(AbstractContainerScreen<?> screen, Minecraft mc) {
        openTicks++;
        Map<String, Integer> items = new LinkedHashMap<>();
        for (Slot slot : screen.getMenu().slots) {
            if (slot.container != mc.player.getInventory()) {
                count(items, slot.getItem());
            }
        }
        open.items = items;
    }

    private static void count(Map<String, Integer> items, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        items.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Integer::sum);
        ItemContainerContents inside = stack.get(DataComponents.CONTAINER);
        if (inside != null) {
            inside.nonEmptyItems().forEach(item -> count(items, item));
        }
    }

    private void finish(WorldData data) {
        if (otherHalf != null) {
            // It may have been saved as a single chest before.
            data.chests.remove(otherHalf);
        }
        if (open.items.isEmpty() && openTicks < 10) {
            // Closed before the server sent the content, so it is not known to be empty.
            open = null;
            return;
        }
        open.seen = System.currentTimeMillis();
        if (open.items.isEmpty()) {
            data.chests.remove(openKey);
        } else {
            data.chests.put(openKey, open);
        }
        data.save();
        open = null;
    }

    /** Only checks places that are loaded anyway. */
    private static void forgetRemoved(WorldData data, Level level) {
        String here = WorldData.dimension();
        boolean changed = data.chests.values().removeIf(chest -> chest.dimension.equals(here)
                && level.isLoaded(chest.pos()) && !level.getBlockState(chest.pos()).hasBlockEntity());
        if (changed) {
            if (marked != null && !data.chests.containsValue(marked)) {
                marked = null;
            }
            data.save();
        }
    }

    @Override
    public void render(GuiGraphics graphics) {
        if (marked != null && System.currentTimeMillis() < markedUntil && WorldData.get() != null
                && marked.dimension.equals(WorldData.dimension())) {
            Vec3 pos = Vec3.atCenterOf(marked.pos());
            Marker.draw(graphics, pos, marked.name + "  "
                    + (int) pos.distanceTo(Minecraft.getInstance().player.position()) + "m", 0xFFFFD24C);
        }
    }
}

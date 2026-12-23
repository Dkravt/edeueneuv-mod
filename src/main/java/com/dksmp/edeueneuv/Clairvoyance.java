package com.dksmp.edeueneuv;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Client-side search over currently loaded world data. */
public final class Clairvoyance {
    private enum Category { BLOCKS, MOBS, ITEMS, PLAYERS }
    private static KeyBinding key;
    private static Category category = Category.BLOCKS;
    private static String query = "";
    private static String selectedId = "";
    private static String selectedName = "";
    private static List<BlockPos> nearestBlocks = List.of();
    private static List<Entity> nearestEntities = List.of();
    private static List<BlockPos> nearestContainers = List.of();
    private static long lastScan = Long.MIN_VALUE;
    private static final Map<BlockPos, Set<Identifier>> KNOWN_CONTAINERS = new HashMap<>();
    private static BlockPos lastContainerPos = null;
    private static int lastContainerSync = -1;

    public static void registerKey() {
        key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.edeueneuv.clairvoyance", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_N, "category.edeueneuv"));
    }

    public static void registerRenderer() {
        WorldRenderEvents.AFTER_ENTITIES.register(Clairvoyance::render);
    }

    public static void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        while (key != null && key.wasPressed()) {
            if (client.currentScreen instanceof ClairvoyanceScreen) client.setScreen(null);
            else if (client.currentScreen == null) client.setScreen(new ClairvoyanceScreen());
        }
        rememberOpenContainer(client);
        if (client.world.getTime() - lastScan >= 20) {
            lastScan = client.world.getTime();
            scan(client);
        }
    }

    private static void rememberOpenContainer(MinecraftClient client) {
        if (!(client.currentScreen instanceof HandledScreen<?>)
                || !(client.crosshairTarget instanceof BlockHitResult hit)) {
            lastContainerPos = null;
            lastContainerSync = -1;
            return;
        }
        BlockPos pos = hit.getBlockPos().toImmutable();
        if (!client.world.isChunkLoaded(pos) || client.world.getBlockState(pos).isOf(Blocks.ENDER_CHEST)) return;
        int sync = client.player.currentScreenHandler.syncId;
        if (pos.equals(lastContainerPos) && sync == lastContainerSync
                && client.world.getTime() % 10 != 0) return;
        lastContainerPos = pos;
        lastContainerSync = sync;
        Set<Identifier> contents = new HashSet<>();
        for (Slot slot : client.player.currentScreenHandler.slots) {
            Inventory inventory = slot.inventory;
            if (inventory instanceof PlayerInventory) continue;
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty()) contents.add(Registries.ITEM.getId(stack.getItem()));
        }
        KNOWN_CONTAINERS.put(pos, contents);
    }

    private static void scan(MinecraftClient client) {
        if (selectedId.isEmpty()) { nearestBlocks = List.of(); nearestEntities = List.of(); nearestContainers = List.of(); return; }
        Vec3d origin = client.player.getPos();
        if (category == Category.BLOCKS) {
            Block wanted = Registries.BLOCK.get(Identifier.tryParse(selectedId));
            if (wanted == null) { nearestBlocks = List.of(); return; }
            int radius = Math.min(64, Math.max(16, client.options.getViewDistance().getValue() * 16));
            int baseX = client.player.getBlockX(), baseY = client.player.getBlockY(), baseZ = client.player.getBlockZ();
            List<BlockPos> found = new ArrayList<>();
            for (int x = baseX - radius; x <= baseX + radius; x++) {
                for (int z = baseZ - radius; z <= baseZ + radius; z++) {
                    if (!client.world.isChunkLoaded(x >> 4, z >> 4)) continue;
                    for (int y = Math.max(client.world.getBottomY(), baseY - 16);
                         y <= baseY + 16; y++) {
                        BlockPos pos = new BlockPos(x, y, z);
                        if (client.world.getBlockState(pos).isOf(wanted)) found.add(pos.toImmutable());
                    }
                }
            }
            found.sort(Comparator.comparingDouble(p -> p.getSquaredDistance(origin)));
            nearestBlocks = found.stream().limit(3).toList();
            nearestEntities = List.of();
            nearestContainers = List.of();
        } else {
            List<Entity> found = new ArrayList<>();
            for (Entity entity : client.world.getEntities()) {
                if (entity == client.player || entity.isRemoved()) continue;
                boolean match = switch (category) {
                    case MOBS -> entity instanceof MobEntity
                            && Registries.ENTITY_TYPE.getId(entity.getType()).toString().equals(selectedId);
                    case PLAYERS -> entity instanceof PlayerEntity
                            && entity.getName().getString().equals(selectedName);
                    case ITEMS -> entity instanceof ItemEntity item
                            && Registries.ITEM.getId(item.getStack().getItem()).toString().equals(selectedId);
                    default -> false;
                };
                if (match && entity.squaredDistanceTo(origin) <= 64.0 * 64.0) found.add(entity);
            }
            found.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(origin)));
            nearestEntities = found.stream().limit(3).toList();
            nearestBlocks = List.of();
            if (category == Category.ITEMS) {
                Identifier wantedItem = Identifier.tryParse(selectedId);
                List<BlockPos> containers = new ArrayList<>();
                if (wantedItem != null) for (Map.Entry<BlockPos, Set<Identifier>> entry : KNOWN_CONTAINERS.entrySet()) {
                    if (entry.getValue().contains(wantedItem)) containers.add(entry.getKey());
                }
                containers.sort(Comparator.comparingDouble(p -> p.getSquaredDistance(origin)));
                nearestContainers = containers.stream().limit(3).toList();
            } else nearestContainers = List.of();
        }
    }

    private static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || selectedId.isEmpty()
                || (nearestBlocks.isEmpty() && nearestEntities.isEmpty() && nearestContainers.isEmpty())) return;
        MatrixStack matrices = context.matrixStack();
        VertexConsumerProvider providers = context.consumers();
        if (matrices == null || providers == null) return;
        Vec3d camera = context.camera().getPos();
        RenderLayer layer = RenderLayer.getLines();
        VertexConsumer buffer = providers.getBuffer(layer);
        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        boolean white = (System.nanoTime() / 300_000_000L & 1L) == 0L;
        float r = white ? 1.0f : 0.63f, g = white ? 1.0f : 0.63f, b = white ? 1.0f : 0.63f;
        for (BlockPos pos : nearestBlocks) {
            WorldRenderer.drawBox(matrices, buffer, new Box(pos).expand(0.015), r, g, b, 0.95f);
        }
        for (BlockPos pos : nearestContainers) {
            WorldRenderer.drawBox(matrices, buffer, new Box(pos).expand(0.06), r, g, b, 0.95f);
        }
        matrices.pop();
        if (providers instanceof VertexConsumerProvider.Immediate immediate) immediate.draw(layer);
    }

    private static List<Entry> entries(MinecraftClient client) {
        List<Entry> out = new ArrayList<>();
        String q = query.toLowerCase(java.util.Locale.ROOT);
        switch (category) {
            case BLOCKS -> {
                for (Block block : Registries.BLOCK) {
                    String id = Registries.BLOCK.getId(block).toString();
                    String name = block.getName().getString();
                    if (matches(q, id, name)) out.add(new Entry(name, id, id));
                }
            }
            case ITEMS -> {
                for (Item item : Registries.ITEM) {
                    String id = Registries.ITEM.getId(item).toString();
                    String name = item.getName().getString();
                    if (matches(q, id, name)) out.add(new Entry(name, id, id));
                }
                for (Map.Entry<BlockPos, Set<Identifier>> box : KNOWN_CONTAINERS.entrySet()) {
                    for (Identifier id : box.getValue()) {
                        if (id.toString().contains(q) && out.stream().noneMatch(e -> e.id.equals(id.toString()))) {
                            out.add(new Entry("Содержимое хранилища: " + id + " @ " + box.getKey().toShortString(),
                                    id.toString(), id.toString()));
                        }
                    }
                }
            }
            case MOBS -> {
                if (client.world != null) for (Entity e : client.world.getEntities()) {
                    if (e instanceof MobEntity) {
                        String id = Registries.ENTITY_TYPE.getId(e.getType()).toString();
                        String name = e.getName().getString();
                        if (matches(q, id, name) && out.stream().noneMatch(v -> v.id.equals(id)))
                            out.add(new Entry(name, id, id));
                    }
                }
            }
            case PLAYERS -> {
                if (client.world != null) for (PlayerEntity e : client.world.getPlayers()) {
                    String name = e.getGameProfile().getName();
                    if (matches(q, name, name)) out.add(new Entry(name, name, name));
                }
            }
        }
        out.sort(Comparator.comparing(e -> e.name.toLowerCase(java.util.Locale.ROOT)));
        return out;
    }

    private static boolean matches(String q, String id, String name) {
        return q.isEmpty() || id.toLowerCase(java.util.Locale.ROOT).contains(q)
                || name.toLowerCase(java.util.Locale.ROOT).contains(q);
    }

    private record Entry(String name, String id, String value) {}

    /** True only for the currently selected living target; vanilla outline rendering draws its silhouette through walls. */
    public static boolean isHighlightedEntity(Entity entity) {
        if (entity == null || nearestEntities.isEmpty()) return false;
        if (category != Category.MOBS && category != Category.PLAYERS) return false;
        return nearestEntities.contains(entity) && !entity.isRemoved();
    }

    public static int outlineColor() {
        // Clairvoyance palette: crimson, pale gray and white, with a restrained pulse.
        boolean bright = (System.nanoTime() / 260_000_000L & 1L) == 0L;
        return bright ? 0xFFF0F0 : 0xB51F36;
    }

    public static void reset() {
        selectedId = ""; selectedName = ""; nearestBlocks = List.of(); nearestEntities = List.of(); nearestContainers = List.of();
        KNOWN_CONTAINERS.clear(); lastContainerPos = null; lastContainerSync = -1;
        lastScan = Long.MIN_VALUE;
    }

    public static final class ClairvoyanceScreen extends Screen {
        private TextFieldWidget search;
        private List<Entry> visible = List.of();
        private static final int ROW_H = 23;
        private int scrollOffset = 0;
        protected ClairvoyanceScreen() { super(Text.literal("ЯСНОВИДЕНИЕ")); }

        @Override protected void init() {
            clearChildren();
            int center = width / 2;
            int panelWidth = Math.min(420, width - 24);
            int innerLeft = center - panelWidth / 2 + 12;
            int innerWidth = panelWidth - 24;
            int tabWidth = (innerWidth - 12) / 4;
            addDrawableChild(net.minecraft.client.gui.widget.ButtonWidget.builder(Text.literal("БЛОКИ"), b -> setCategory(Category.BLOCKS))
                    .dimensions(innerLeft, 48, tabWidth, 22).build());
            addDrawableChild(net.minecraft.client.gui.widget.ButtonWidget.builder(Text.literal("МОБЫ"), b -> setCategory(Category.MOBS))
                    .dimensions(innerLeft + tabWidth + 4, 48, tabWidth, 22).build());
            addDrawableChild(net.minecraft.client.gui.widget.ButtonWidget.builder(Text.literal("ПРЕДМЕТЫ"), b -> setCategory(Category.ITEMS))
                    .dimensions(innerLeft + (tabWidth + 4) * 2, 48, tabWidth, 22).build());
            addDrawableChild(net.minecraft.client.gui.widget.ButtonWidget.builder(Text.literal("ИГРОКИ"), b -> setCategory(Category.PLAYERS))
                    .dimensions(innerLeft + (tabWidth + 4) * 3, 48, tabWidth, 22).build());
            search = new TextFieldWidget(textRenderer, innerLeft, 82, innerWidth, 22, Text.literal("Поиск"));
            search.setMaxLength(64);
            search.setText(query);
            search.setPlaceholder(Text.literal("Поиск блока, моба, предмета или ника..."));
            search.setChangedListener(v -> { query = v; scrollOffset = 0; });
            addDrawableChild(search);
            addDrawableChild(net.minecraft.client.gui.widget.ButtonWidget.builder(Text.literal("СБРОСИТЬ ЦЕЛЬ"), b -> {
                selectedId = ""; selectedName = ""; scan(MinecraftClient.getInstance());
            }).dimensions(center - 154, height - 34, 150, 22).build());
            addDrawableChild(net.minecraft.client.gui.widget.ButtonWidget.builder(Text.literal("ЗАКРЫТЬ"), b -> close())
                    .dimensions(center + 4, height - 34, 150, 22).build());
        }

        private void setCategory(Category next) {
            category = next; selectedId = ""; selectedName = ""; scrollOffset = 0; init();
        }

        private int panelLeft() { return width / 2 - Math.min(210, (width - 24) / 2); }
        private int listTop() { return 116; }
        private int listBottom() { return height - 76; }
        private int visibleRows() { return Math.max(1, (listBottom() - listTop()) / ROW_H); }

        // Prevent Screen's default background blur from being drawn over the custom list.
        @Override public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
            // The screen draws its own fully opaque background in render().
        }

        @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            // Fully opaque backdrop: no blur and no transparent panel.
            ctx.fill(0, 0, width, height, 0xFF090B10);
            int left = panelLeft();
            int right = width - left;
            int bottom = height - 16;
            ctx.fill(left, 18, right, bottom, 0xFF171A22);
            ctx.fill(left, 18, right, 22, 0xFFE33B56);
            ctx.fill(left, 22, left + 4, bottom, 0xFF7E2638);
            ctx.fill(right - 4, 22, right, bottom, 0xFF7E2638);
            ctx.fill(left + 8, 28, right - 8, 44, 0xFF252A35);
            ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 32, 0xFFFFD4D9);
            ctx.drawText(textRenderer, Text.literal("ПОИСК ЦЕЛИ"), left + 14, 72, 0xFFFF687E, false);
            ctx.drawText(textRenderer, Text.literal("СПИСОК НАЙДЕННЫХ ЦЕЛЕЙ"), left + 14, 108, 0xFFFF687E, false);
            ctx.fill(left + 10, listTop() - 4, right - 10, listBottom(), 0xFF0D1017);
            visible = entries(MinecraftClient.getInstance());
            int rows = visibleRows();
            int maxOffset = Math.max(0, visible.size() - rows);
            scrollOffset = Math.min(scrollOffset, maxOffset);
            for (int row = 0; row < rows; row++) {
                int index = scrollOffset + row;
                if (index >= visible.size()) break;
                Entry e = visible.get(index);
                int y = listTop() + row * ROW_H;
                boolean active = e.id.equals(selectedId);
                boolean hovered = mouseX >= left + 12 && mouseX <= right - 12
                        && mouseY >= y && mouseY < y + ROW_H - 2;
                int bg = active ? 0xFF672536 : hovered ? 0xFF343B49 : 0xFF222833;
                ctx.fill(left + 12, y, right - 12, y + ROW_H - 2, bg);
                ctx.fill(left + 12, y, left + 15, y + ROW_H - 2, active ? 0xFFFF526D : 0xFF8A3447);
                ctx.drawText(textRenderer, Text.literal(e.name), left + 22, y + 6,
                        active ? 0xFFFFFFFF : 0xFFF0F1F4, false);
                if (active) ctx.drawText(textRenderer, Text.literal("●"), right - 28, y + 6, 0xFFFF687E, false);
            }
            if (visible.isEmpty()) {
                ctx.drawCenteredTextWithShadow(textRenderer,
                        Text.literal("Ничего не найдено. Измени запрос или категорию."),
                        width / 2, listTop() + 18, 0xFFD5D8E0);
            }
            if (visible.size() > rows) {
                ctx.drawText(textRenderer, Text.literal("Прокрутка: " + (scrollOffset + 1) + "–"
                        + Math.min(scrollOffset + rows, visible.size()) + " / " + visible.size()),
                        left + 14, listBottom() + 5, 0xFFB8BEC9, false);
            }
            if (!selectedName.isEmpty()) ctx.drawText(textRenderer,
                    Text.literal("ВЫБРАНО: " + selectedName), left + 14, height - 58, 0xFFFF9EAA, false);
            super.render(ctx, mouseX, mouseY, delta);
        }

        @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
            int maxOffset = Math.max(0, visible.size() - visibleRows());
            scrollOffset = Math.max(0, Math.min(maxOffset, scrollOffset - (int) Math.signum(verticalAmount) * 3));
            return true;
        }

        @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button == 0 && mouseY >= listTop() && mouseY < listBottom()
                    && mouseX >= panelLeft() + 10 && mouseX <= width - panelLeft() - 10) {
                int row = (int) ((mouseY - listTop()) / ROW_H);
                int index = scrollOffset + row;
                if (row >= 0 && row < visibleRows() && index < visible.size()) {
                    Entry e = visible.get(index);
                    selectedId = e.id;
                    selectedName = category == Category.PLAYERS ? e.value : e.name;
                    scan(MinecraftClient.getInstance());
                    return true;
                }
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }
    }

    private Clairvoyance() {}
}

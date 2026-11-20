package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import cn.or15.cargoverse.menu.PlayerTradeCoreMenu;
import cn.or15.cargoverse.network.UpdatePlayerTradeCorePacket;
import cn.or15.cargoverse.network.UpdatePlayerTradePermissionPacket;
import cn.or15.cargoverse.playertrade.PlayerTradeManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import static cn.or15.cargoverse.client.screen.PlayerTradeCoreLayout.*;

/** Name and delegated management editor; settlement insertion owns the lifecycle. */
public final class PlayerTradeCoreScreen extends CargoMenuScreen<PlayerTradeCoreMenu> {
    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath("cargoverse",
        "textures/gui/player_trade_core.png");
    private static final String LANG = "screen.cargoverse.player_trade_core.";
    private EditBox playerBox, nameBox;
    private String syncedName = "";
    private UUID syncedPoint;
    private int scroll;
    private boolean draggingScroll, editingName;

    public PlayerTradeCoreScreen(PlayerTradeCoreMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH; imageHeight = HEIGHT;
    }
    private static net.minecraft.network.chat.MutableComponent text(String key) { return Component.translatable(LANG + key); }
    @Override protected void init() {
        saveName();
        super.init();
        playerBox = addRenderableWidget(new EditBox(font, leftPos + 32, topPos + PLAYER_TEXT_Y, 112, 10, text("player_hint")));
        playerBox.setBordered(false);
        playerBox.setTextColor(MANAGER_TEXT_COLOR);
        playerBox.setTextColorUneditable(MANAGER_TEXT_COLOR);
        playerBox.setMaxLength(64);
        playerBox.setHint(text("player_hint").withColor(MANAGER_TEXT_COLOR));
        nameBox = addRenderableWidget(new EditBox(font, leftPos + 16, topPos + NAME_TEXT_Y, 208, 10, text("rename")));
        nameBox.setBordered(false);
        nameBox.setTextColor(0xFFFFFF);
        nameBox.setMaxLength(64);
        editingName = false;
        nameBox.visible = false;
        syncState();
    }
    private boolean owns() {
        return menu.snapshot() != null && minecraft != null && minecraft.player != null
            && menu.snapshot().ownerId().equals(minecraft.player.getUUID());
    }
    private void syncState() {
        var state = menu.snapshot();
        if (state == null) return;
        if (!state.pointId().equals(syncedPoint)) {
            syncedPoint = state.pointId(); editingName = false;
            nameBox.visible = false; nameBox.setFocused(false);
            if (getFocused() == nameBox) setFocused(null);
            playerBox.setValue(""); scroll = 0;
        }
        syncedName = state.name();
        if (!editingName) nameBox.setValue(syncedName);
        playerBox.setEditable(owns());
        scroll = Math.clamp(scroll, 0, maxScroll(state.managers().size()));
    }
    @Override protected void renderLabels(GuiGraphics graphics, int x, int y) {}
    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(ATLAS, leftPos, topPos, 0, 0, WIDTH, PANEL_HEIGHT, WIDTH, ATLAS_HEIGHT);
        var state = menu.snapshot();
        if (!editingName) {
            String name = state == null ? text("loading").getString()
                : state.hasOwner() ? state.name() : text("unregistered").getString();
            g.drawCenteredString(font, font.plainSubstrByWidth(name, 208), leftPos + WIDTH / 2, topPos + NAME_TEXT_Y, 0xFFFFFF);
            feedback(g, 14, 4, 212, 16, owns(), mouseX, mouseY);
        }
        String owner = state == null ? "--" : state.hasOwner() ? state.ownerName() : text("no_owner").getString();
        g.drawCenteredString(font, font.plainSubstrByWidth(owner, 120), leftPos + WIDTH / 2, topPos + OWNER_TEXT_Y, 0xFFFFFF);
        var rows = managers();
        for (int row = 0; row < VISIBLE_ROWS && row + scroll < rows.size(); row++) {
            var entry = rows.get(row + scroll);
            int x = leftPos + LIST_X, y = topPos + LIST_Y + row * ROW_H;
            int middle = labelMiddleWidth(font.width(entry.playerName()));
            g.blit(ATLAS, x, y, 19, 238, 15, 18, WIDTH, ATLAS_HEIGHT);
            g.blit(ATLAS, x + 15, y, middle, 18, 35, 238, 1, 18, WIDTH, ATLAS_HEIGHT);
            g.blit(ATLAS, x + 15 + middle, y, 37, 238, 16, 18, WIDTH, ATLAS_HEIGHT);
            g.drawString(font, font.plainSubstrByWidth(entry.playerName(), middle - 3), x + 17, y + 5, MANAGER_TEXT_COLOR);
            feedback(g, LIST_X + 15 + middle, LIST_Y + row * ROW_H, 16, 18, owns(), mouseX, mouseY);
        }
        if (state != null && rows.isEmpty()) {
            g.drawCenteredString(font, text(state.hasOwner() ? "empty_managers" : "insert_hint"),
                leftPos + WIDTH / 2, topPos + 85, 0xCCCCCC);
        }
        if (maxScroll(rows.size()) > 0) {
            g.fill(leftPos + SCROLL_X, topPos + SCROLL_Y, leftPos + SCROLL_X + SCROLL_W,
                topPos + SCROLL_Y + SCROLL_H, 0xFF151515);
            g.blit(ATLAS, leftPos + SCROLL_X, topPos + SCROLL_Y + thumbOffset(scroll, rows.size()),
                54, 238, 5, 18, WIDTH, ATLAS_HEIGHT);
        }
        g.blit(ATLAS, leftPos + 203, topPos + 171, 0, 238, 18, 18, WIDTH, ATLAS_HEIGHT);
        if (!owns()) g.fill(leftPos + 203, topPos + 171, leftPos + 221, topPos + 189, 0x88000000);
        feedback(g, 203, 171, 18, 18, owns(), mouseX, mouseY);
    }

    private void feedback(GuiGraphics graphics, int x, int y, int w, int h, boolean enabled, int mouseX, int mouseY) {
        GuiButtonFeedback.draw(graphics, leftPos + x, topPos + y, w, h,
            enabled && inside(mouseX - leftPos, mouseY - topPos, x, y, w, h));
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        syncState();
        super.render(g, mouseX, mouseY, partialTick);
        double x = mouseX - leftPos, y = mouseY - topPos;
        if (inside(x, y, 14, 4, 212, 16) && owns())
            g.renderTooltip(font, text("rename"), mouseX, mouseY);
        else {
            int row = (int)((y - LIST_Y) / ROW_H);
            if (inside(x, y, LIST_X, LIST_Y, LIST_W, VISIBLE_ROWS * ROW_H)
                && row >= 0 && row + scroll < managers().size()) {
                var entry = managers().get(row + scroll);
                int right = LIST_X + 15 + labelMiddleWidth(font.width(entry.playerName()));
                if (x >= right && x < right + 16)
                    g.renderTooltip(font, text("remove_manager"), mouseX, mouseY);
                else if (x < right)
                    g.renderTooltip(font, List.of(Component.literal(entry.playerName()),
                        Component.literal(entry.playerId().toString()).withColor(0x999999)),
                        java.util.Optional.empty(), mouseX, mouseY);
            }
        }
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double x = mouseX - leftPos, y = mouseY - topPos;
        if (button == 0) {
            if (editingName && !inside(x, y, 14, 4, 212, 16)) saveName();
            if (inside(x, y, 14, 4, 212, 16) && owns()) {
                if (!editingName) {
                    editingName = true; nameBox.visible = true; nameBox.setValue(syncedName);
                    setFocused(nameBox); nameBox.setFocused(true);
                    return true;
                }
                return super.mouseClicked(mouseX, mouseY, button);
            }
            if (inside(x, y, 203, 171, 18, 18) && owns()) { addManager(); return true; }
            if (inside(x, y, SCROLL_X, SCROLL_Y, SCROLL_W, SCROLL_H) && maxScroll(managers().size()) > 0) {
                draggingScroll = true; scroll = scrollAt(y, managers().size()); return true;
            }
            int row = (int)((y - LIST_Y) / ROW_H);
            if (owns() && inside(x, y, LIST_X, LIST_Y, LIST_W, VISIBLE_ROWS * ROW_H)
                && row >= 0 && row + scroll < managers().size()) {
                var entry = managers().get(row + scroll);
                int right = LIST_X + 15 + labelMiddleWidth(font.width(entry.playerName()));
                if (x >= right && x < right + 16 && y < LIST_Y + row * ROW_H + 18) {
                    permission(UpdatePlayerTradePermissionPacket.Operation.REMOVE, entry.playerId().toString());
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (draggingScroll && button == 0) { scroll = scrollAt(y - topPos, managers().size()); return true; }
        return super.mouseDragged(x, y, button, dx, dy);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0) { draggingScroll = false; }
        return super.mouseReleased(x, y, button);
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (inside(x - leftPos, y - topPos, LIST_X, LIST_Y, SCROLL_X + SCROLL_W - LIST_X, SCROLL_H)) {
            scroll = Math.clamp(scroll - (int)Math.signum(vertical), 0, maxScroll(managers().size()));
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }
    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (editingName) { saveName(); return true; }
            if (playerBox.isFocused()) { addManager(); return true; }
        }
        return super.keyPressed(key, scanCode, modifiers);
    }
    private void saveName() {
        if (!editingName) return;
        if (owns() && !nameBox.getValue().equals(syncedName)) sendName();
        editingName = false; nameBox.visible = false; nameBox.setFocused(false);
        if (getFocused() == nameBox) setFocused(null);
    }
    private void addManager() {
        if (!owns() || playerBox.getValue().isBlank()) return;
        permission(UpdatePlayerTradePermissionPacket.Operation.ADD, playerBox.getValue());
        playerBox.setValue("");
    }
    private void permission(UpdatePlayerTradePermissionPacket.Operation op, String value) {
        var state = menu.snapshot();
        if (state != null) PacketDistributor.sendToServer(new UpdatePlayerTradePermissionPacket(
            menu.containerId, state.pointId(), op, value));
    }

    private void sendName() {
        var state = menu.snapshot();
        if (state != null) PacketDistributor.sendToServer(new UpdatePlayerTradeCorePacket(menu.containerId,
            state.pointId(), nameBox.getValue()));
    }
    private List<PlayerTradeManager> managers() {
        return menu.snapshot() == null ? List.of() : menu.snapshot().managers();
    }
    private static boolean inside(double x, double y, int bx, int by, int width, int height) {
        return x >= bx && x < bx + width && y >= by && y < by + height;
    }
    @Override public void onClose() { saveName(); super.onClose(); }
}

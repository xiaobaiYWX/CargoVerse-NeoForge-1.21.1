package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.PlayerTradeCoreMenu;
import cn.or15.cargoverse.network.UpdatePlayerTradeCorePacket;
import cn.or15.cargoverse.network.UpdatePlayerTradePermissionPacket;
import cn.or15.cargoverse.playertrade.CoreRegistrationHold;
import cn.or15.cargoverse.playertrade.PlayerTradeCoreSnapshot;
import cn.or15.cargoverse.playertrade.PlayerTradeManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import static cn.or15.cargoverse.client.screen.PlayerTradeCoreLayout.*;

/** Explicit registration and delegated management; no item or quotation editing. */
public final class PlayerTradeCoreScreen extends AbstractContainerScreen<PlayerTradeCoreMenu> {
    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath("cargoverse",
        "textures/gui/player_trade_core.png");
    private static final String LANG = "screen.cargoverse.player_trade_core.";
    private EditBox playerBox, nameBox;
    private String syncedName = "";
    private UUID syncedPoint;
    private int scroll;
    private boolean draggingScroll, editingName;
    private CoreRegistrationHold.Operation holding = CoreRegistrationHold.Operation.NONE;
    private UUID holdToken = CoreRegistrationHold.NO_TOKEN;
    private long acknowledgedAt;
    private boolean submitted;

    public PlayerTradeCoreScreen(PlayerTradeCoreMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH; imageHeight = HEIGHT;
    }
    private static net.minecraft.network.chat.MutableComponent text(String key) { return Component.translatable(LANG + key); }
    @Override protected void init() {
        saveName();
        cancelHold();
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
            holding = CoreRegistrationHold.Operation.NONE;
            holdToken = CoreRegistrationHold.NO_TOKEN;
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
        g.blit(ATLAS, leftPos, topPos, 0, 0, WIDTH, PANEL_HEIGHT, WIDTH, HEIGHT);
        var state = menu.snapshot();
        if (!editingName) {
            String name = state == null ? text("loading").getString()
                : state.hasOwner() ? state.name() : text("unregistered").getString();
            g.drawCenteredString(font, font.plainSubstrByWidth(name, 208), leftPos + WIDTH / 2, topPos + NAME_TEXT_Y, 0xFFFFFF);
        }
        String owner = state == null ? "--" : state.hasOwner() ? state.ownerName() : text("no_owner").getString();
        g.drawCenteredString(font, font.plainSubstrByWidth(owner, 120), leftPos + WIDTH / 2, topPos + OWNER_TEXT_Y, 0xFFFFFF);
        var rows = managers();
        for (int row = 0; row < VISIBLE_ROWS && row + scroll < rows.size(); row++) {
            var entry = rows.get(row + scroll);
            int x = leftPos + LIST_X, y = topPos + LIST_Y + row * ROW_H;
            int middle = labelMiddleWidth(font.width(entry.playerName()));
            g.blit(ATLAS, x, y, 80, 206, 15, 18, WIDTH, HEIGHT);
            g.blit(ATLAS, x + 15, y, middle, 18, 96, 206, 1, 18, WIDTH, HEIGHT);
            g.blit(ATLAS, x + 15 + middle, y, 98, 206, 16, 18, WIDTH, HEIGHT);
            g.drawString(font, font.plainSubstrByWidth(entry.playerName(), middle - 3), x + 17, y + 5, MANAGER_TEXT_COLOR);
        }
        if (state != null && rows.isEmpty()) {
            boolean atLimit = !state.hasOwner() && !state.registrationAllowed();
            g.drawCenteredString(font, text(state.hasOwner() ? "empty_managers"
                    : atLimit ? "limit_reached" : "register_hint"),
                leftPos + WIDTH / 2, topPos + 85, atLimit ? 0xFF9999 : 0xCCCCCC);
        }
        if (maxScroll(rows.size()) > 0) {
            g.fill(leftPos + SCROLL_X, topPos + SCROLL_Y, leftPos + SCROLL_X + SCROLL_W,
                topPos + SCROLL_Y + SCROLL_H, 0xFF151515);
            g.blit(ATLAS, leftPos + SCROLL_X, topPos + SCROLL_Y + thumbOffset(scroll, rows.size()),
                115, 206, 5, 18, WIDTH, HEIGHT);
        }
        g.blit(ATLAS, leftPos + 203, topPos + 171, 61, 206, 18, 18, WIDTH, HEIGHT);
        if (!owns()) g.fill(leftPos + 203, topPos + 171, leftPos + 221, topPos + 189, 0x88000000);
        drawTab(g, DEREGISTER_X, 8, owns());
        drawTab(g, REGISTER_X, 35, state != null && !state.hasOwner());
        if (holding != CoreRegistrationHold.Operation.NONE) {
            int x = leftPos + (holding == CoreRegistrationHold.Operation.REGISTER ? REGISTER_X : DEREGISTER_X);
            float fraction = acknowledgedAt == 0 ? 0 : Math.clamp((Util.getMillis() - acknowledgedAt)
                / (float)CoreRegistrationHold.HOLD_MILLIS, 0, 1);
            g.fill(x, topPos + TAB_Y, x + TAB_W,
                topPos + TAB_Y + holdMaskHeight(fraction), HOLD_MASK_COLOR);
        }
    }
    private void drawTab(GuiGraphics g, int x, int u, boolean active) {
        g.blit(ATLAS, leftPos + x, topPos + TAB_Y, u, 206, TAB_W, TAB_H, WIDTH, HEIGHT);
        if (!active) g.fill(leftPos + x, topPos + TAB_Y, leftPos + x + TAB_W,
            topPos + TAB_Y + TAB_H, 0x88000000);
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        syncState();
        advanceHold(mouseX - leftPos, mouseY - topPos);
        super.render(g, mouseX, mouseY, partialTick);
        double x = mouseX - leftPos, y = mouseY - topPos;
        if (inside(x, y, DEREGISTER_X, TAB_Y, TAB_W, TAB_H))
            g.renderTooltip(font, text("deregister_hold"), mouseX, mouseY);
        else if (inside(x, y, REGISTER_X, TAB_Y, TAB_W, TAB_H))
            g.renderTooltip(font, text("register_hold"), mouseX, mouseY);
        else if (inside(x, y, 14, 4, 212, 16) && owns())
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
    private void advanceHold(double x, double y) {
        if (holding == CoreRegistrationHold.Operation.NONE) return;
        int tab = holding == CoreRegistrationHold.Operation.REGISTER ? REGISTER_X : DEREGISTER_X;
        if (!minecraft.isWindowActive() || !inside(x, y, tab, TAB_Y, TAB_W, TAB_H)) { cancelHold(); return; }
        var state = menu.snapshot();
        if (state == null) return;
        if (holding == CoreRegistrationHold.Operation.REGISTER && !state.registrationAllowed()
            || acknowledgedAt != 0 && state.holdOperation() == CoreRegistrationHold.Operation.NONE) {
            cancelHold();
            return;
        }
        if (state.holdOperation() != holding) return;
        if (!state.holdToken().equals(holdToken)) {
            holdToken = state.holdToken(); acknowledgedAt = Util.getMillis();
        }
        if (!submitted && acknowledgedAt != 0 && Util.getMillis() - acknowledgedAt >= CoreRegistrationHold.HOLD_MILLIS) {
            submitted = true;
            send(holding == CoreRegistrationHold.Operation.REGISTER
                ? UpdatePlayerTradeCorePacket.Action.CONFIRM_REGISTER : UpdatePlayerTradeCorePacket.Action.CONFIRM_DEREGISTER);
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
            var state = menu.snapshot();
            if (inside(x, y, REGISTER_X, TAB_Y, TAB_W, TAB_H) && state != null && !state.hasOwner()) {
                startHold(CoreRegistrationHold.Operation.REGISTER); return true;
            }
            if (inside(x, y, DEREGISTER_X, TAB_Y, TAB_W, TAB_H) && owns()) {
                startHold(CoreRegistrationHold.Operation.DEREGISTER); return true;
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
        if (button == 0) { draggingScroll = false; cancelHold(); }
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
        // Typing player names must not trigger the inventory-close key.
        if ((nameBox.isFocused() || playerBox.isFocused()) && key != GLFW.GLFW_KEY_ESCAPE
            && key != GLFW.GLFW_KEY_TAB) return nameBox.isFocused()
                ? nameBox.keyPressed(key, scanCode, modifiers) : playerBox.keyPressed(key, scanCode, modifiers);
        return super.keyPressed(key, scanCode, modifiers);
    }
    private void saveName() {
        if (!editingName) return;
        if (owns() && !nameBox.getValue().equals(syncedName)) send(UpdatePlayerTradeCorePacket.Action.RENAME);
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
    private void startHold(CoreRegistrationHold.Operation op) {
        cancelHold(); holding = op; submitted = false; acknowledgedAt = 0;
        send(op == CoreRegistrationHold.Operation.REGISTER
            ? UpdatePlayerTradeCorePacket.Action.BEGIN_REGISTER : UpdatePlayerTradeCorePacket.Action.BEGIN_DEREGISTER);
    }
    private void cancelHold() {
        if (holding != CoreRegistrationHold.Operation.NONE && !submitted) send(UpdatePlayerTradeCorePacket.Action.CANCEL);
        holding = CoreRegistrationHold.Operation.NONE; holdToken = CoreRegistrationHold.NO_TOKEN;
        acknowledgedAt = 0; submitted = false;
    }
    private void send(UpdatePlayerTradeCorePacket.Action action) {
        var state = menu.snapshot();
        if (state != null) PacketDistributor.sendToServer(new UpdatePlayerTradeCorePacket(menu.containerId,
            state.pointId(), action, holdToken, nameBox == null ? "" : nameBox.getValue()));
    }
    private List<PlayerTradeManager> managers() {
        return menu.snapshot() == null ? List.of() : menu.snapshot().managers();
    }
    private static boolean inside(double x, double y, int bx, int by, int width, int height) {
        return x >= bx && x < bx + width && y >= by && y < by + height;
    }
    @Override public void onClose() { saveName(); cancelHold(); super.onClose(); }
    @Override public void removed() { cancelHold(); super.removed(); }
}

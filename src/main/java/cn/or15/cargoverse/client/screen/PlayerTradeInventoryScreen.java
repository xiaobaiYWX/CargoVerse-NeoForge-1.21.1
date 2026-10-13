package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.CargoGoodNames;
import cn.or15.cargoverse.client.gui.CargoGoodIcon;
import cn.or15.cargoverse.client.gui.SegmentedTextureProgressBar;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import cn.or15.cargoverse.network.UpdatePlayerTradeListingPacket;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/** Paginated owner editor for warehouse purchase and sale offers. */
public final class PlayerTradeInventoryScreen
    extends AbstractContainerScreen<PlayerTradeInventoryMenu> {
    private static final int ROWS_PER_PAGE = 6;
    private static final int TABLE_LEFT = 8;
    private static final int TABLE_RIGHT = 392;
    private static final int PRICE_DIVIDER = 79;
    private static final int STOCK_DIVIDER = 291;
    private static final int THRESHOLD_DIVIDER = 348;
    private static final int HEADER_TOP = 24;
    private static final int HEADER_HEIGHT = 13;
    private static final int ROW_TOP = 39;
    private static final int ROW_HEIGHT = 25;
    private static final int ROW_CONTENT_HEIGHT = 23;
    private static final int PANEL = 0xF020252B;
    private static final int PANEL_ALT = 0xE62A3037;
    private static final int BORDER = 0xFFB98A4A;
    private static final int SELECTED = 0xFF6F8E52;
    private static final int TEXT = 0xFFE8D7B2;
    private static final int MUTED = 0xFFAAA28E;
    private static final ResourceLocation SALE_ICON = ResourceLocation
        .fromNamespaceAndPath("cargoverse",
            "textures/gui/elements/player_trade_sale.png");
    private static final ResourceLocation PURCHASE_ICON = ResourceLocation
        .fromNamespaceAndPath("cargoverse",
            "textures/gui/elements/player_trade_purchase.png");
    private static final SegmentedTextureProgressBar STOCK_BAR =
        new SegmentedTextureProgressBar(10, 6, 9, 1);

    private EditBox priceBox;
    private EditBox thresholdBox;
    private EditBox minimumIntegrityBox;
    private Button saleButton;
    private Button purchaseButton;
    private Button previousButton;
    private Button nextButton;
    private boolean saleMode = true;
    private String selectedGoodId = "";
    private int page;
    private OfferDraft loadedDraft = OfferDraft.EMPTY;
    private List<PlayerWarehouseRow> cachedSourceRows = List.of();
    private List<PlayerWarehouseRow> cachedVisibleRows = List.of();
    private boolean cachedSaleMode;

    public PlayerTradeInventoryScreen(PlayerTradeInventoryMenu menu,
                                      Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 400;
        imageHeight = 235;
    }

    @Override protected void init() {
        super.init();
        priceBox = numericBox(leftPos + 9, topPos + 207, 74,
            Integer.MAX_VALUE,
            Component.translatable(
                "screen.cargoverse.player_trade_inventory.unit_price"));
        thresholdBox = numericBox(leftPos + 115, topPos + 207, 74,
            PlayerTradeListing.MAX_CAPACITY,
            Component.translatable(
                "screen.cargoverse.player_trade_inventory.sale_reserve"));
        minimumIntegrityBox = numericBox(leftPos + 211, topPos + 207, 45,
            100, Component.translatable(
                "screen.cargoverse.player_trade_inventory.minimum_integrity"));
        previousButton = addRenderableWidget(Button.builder(
            Component.literal("<"), button -> changePage(-1))
            .bounds(leftPos + 343, topPos + 5, 20, 18).build());
        nextButton = addRenderableWidget(Button.builder(Component.literal(">"),
            button -> changePage(1))
            .bounds(leftPos + 371, topPos + 5, 20, 18).build());
        saleButton = addRenderableWidget(Button.builder(Component.translatable(
            "screen.cargoverse.player_trade_inventory.sale"),
            button -> setSaleMode(true))
            .bounds(leftPos + 278, topPos + 205, 53, 20).build());
        purchaseButton = addRenderableWidget(Button.builder(
            Component.translatable(
                "screen.cargoverse.player_trade_inventory.purchase"),
            button -> setSaleMode(false))
            .bounds(leftPos + 337, topPos + 205, 54, 20).build());
        ensureSelection();
        updateButtonState();
    }

    private EditBox numericBox(int x, int y, int width, int maximum,
                               Component hint) {
        EditBox box = new EditBox(font, x, y, width, 18, hint);
        box.setMaxLength(Integer.toString(maximum).length());
        box.setFilter(value -> withinMaximum(value, maximum));
        box.setTextColor(0xFFFFFFFF);
        return addRenderableWidget(box);
    }

    @Override protected void renderBg(GuiGraphics graphics, float partialTick,
                                      int mouseX, int mouseY) {
        UiSkin.drawCargoVersePanel(graphics, leftPos, topPos, imageWidth,
            imageHeight);
        drawHeader(graphics);
        List<PlayerWarehouseRow> rows = visibleRows();
        int first = page * ROWS_PER_PAGE;
        for (int displayRow = 0; displayRow < ROWS_PER_PAGE; displayRow++) {
            int index = first + displayRow;
            int y = topPos + ROW_TOP + displayRow * ROW_HEIGHT;
            PlayerWarehouseRow row = index < rows.size()
                ? rows.get(index) : null;
            drawRow(graphics, row, y);
        }
        drawEditorLabels(graphics);
    }

    private void drawHeader(GuiGraphics graphics) {
        graphics.drawCenteredString(font, title, leftPos + imageWidth / 2,
            topPos + 8, TEXT);
        int pageCount = pageCount();
        graphics.drawString(font, Component.literal((page + 1) + "/"
            + pageCount), leftPos + 313, topPos + 10, MUTED, false);
        int headerLeft = leftPos + TABLE_LEFT;
        int headerTop = topPos + HEADER_TOP;
        int headerRight = leftPos + TABLE_RIGHT;
        graphics.fill(headerLeft, headerTop, headerRight,
            headerTop + HEADER_HEIGHT, PANEL_ALT);
        graphics.renderOutline(headerLeft, headerTop,
            headerRight - headerLeft, HEADER_HEIGHT, BORDER);
        verticalSeparator(graphics, leftPos + PRICE_DIVIDER, headerTop,
            HEADER_HEIGHT);
        verticalSeparator(graphics, leftPos + STOCK_DIVIDER, headerTop,
            HEADER_HEIGHT);
        verticalSeparator(graphics, leftPos + THRESHOLD_DIVIDER, headerTop,
            HEADER_HEIGHT);
        graphics.drawCenteredString(font, Component.translatable(
            "screen.cargoverse.player_trade_inventory.unit_price"),
            leftPos + 43, headerTop + 3, MUTED);
        graphics.drawCenteredString(font, Component.translatable(
            "screen.cargoverse.player_trade_inventory.cargo_stock"),
            leftPos + 185, headerTop + 3, MUTED);
        graphics.drawCenteredString(font, Component.translatable(saleMode
            ? "screen.cargoverse.player_trade_inventory.sale_reserve"
            : "screen.cargoverse.player_trade_inventory.purchase_target"),
            leftPos + 319, headerTop + 3, MUTED);
        graphics.drawCenteredString(font, Component.translatable(
            "screen.cargoverse.player_trade_inventory.integrity"),
            leftPos + 370, headerTop + 3, MUTED);
    }

    private void drawRow(GuiGraphics graphics, PlayerWarehouseRow row, int y) {
        int outline = row != null && row.cargoGoodId().equals(selectedGoodId)
            ? SELECTED : BORDER;
        int rowLeft = leftPos + TABLE_LEFT;
        int rowRight = leftPos + TABLE_RIGHT;
        graphics.fill(rowLeft, y, rowRight, y + ROW_CONTENT_HEIGHT, PANEL);
        graphics.renderOutline(rowLeft, y, rowRight - rowLeft,
            ROW_CONTENT_HEIGHT, outline);
        verticalSeparator(graphics, leftPos + PRICE_DIVIDER, y,
            ROW_CONTENT_HEIGHT);
        verticalSeparator(graphics, leftPos + STOCK_DIVIDER, y,
            ROW_CONTENT_HEIGHT);
        verticalSeparator(graphics, leftPos + THRESHOLD_DIVIDER, y,
            ROW_CONTENT_HEIGHT);
        if (row == null) return;

        ResourceLocation priceIcon = saleMode ? SALE_ICON : PURCHASE_ICON;
        int priceIconWidth = saleMode ? 155 : 148;
        graphics.blit(priceIcon, leftPos + 11, y + 5, 13, 12, 0.0F, 0.0F,
            priceIconWidth, 133, priceIconWidth, 133);
        int price = saleMode ? row.salePrice() : row.purchasePrice();
        graphics.drawString(font, compact(price) + " VB/t", leftPos + 27,
            y + 7, 0xFFFFFFFF, false);

        CargoGoodIcon.render(graphics, row.cargoGoodId(), leftPos + 83,
            y + 2, 19);
        String name = CargoGoodNames.name(row.cargoGoodId()).getString();
        name = font.plainSubstrByWidth(name, 53);
        graphics.drawString(font, name, leftPos + 104, y + 7,
            0xFFFFFFFF, false);
        STOCK_BAR.render(graphics, leftPos + 158, y + 7, row.units(),
            row.capacity());
        graphics.drawString(font, compact(row.units()) + "/"
            + compact(row.capacity()),
            leftPos + 230, y + 7, MUTED, false);

        int threshold = saleMode ? row.saleReserveUnits()
            : row.purchaseTargetUnits();
        graphics.drawCenteredString(font, compact(threshold), leftPos + 319,
            y + 7, 0xFFFFFFFF);
        int integrity = (int)Math.round(row.averageIntegrity() * 100.0D);
        int integrityColor = integrity >= 80 ? 0xFF79C35A
            : integrity >= 50 ? 0xFFE3B653 : 0xFFD35A4A;
        graphics.drawCenteredString(font, integrity + "%", leftPos + 370,
            y + 7, integrityColor);
    }

    private static void verticalSeparator(GuiGraphics graphics, int x, int y,
                                          int height) {
        graphics.fill(x, y + 1, x + 1, y + height - 1, BORDER);
    }

    private void drawEditorLabels(GuiGraphics graphics) {
        graphics.drawString(font, Component.translatable(
            "screen.cargoverse.player_trade_inventory.unit_"
                + (saleMode ? "sale_price" : "purchase_price")),
            leftPos + 9, topPos + 194, TEXT, false);
        graphics.drawString(font, "VB/t", leftPos + 86, topPos + 212,
            0xFFFFFFFF, false);
        graphics.drawString(font, Component.translatable(saleMode
                ? "screen.cargoverse.player_trade_inventory.sale_reserve"
                : "screen.cargoverse.player_trade_inventory.purchase_target"),
            leftPos + 115, topPos + 194, TEXT, false);
        if (!saleMode) {
            graphics.drawString(font, Component.translatable(
                "screen.cargoverse.player_trade_inventory.minimum_integrity"),
                leftPos + 211, topPos + 194, TEXT, false);
            graphics.drawString(font, "%", leftPos + 259, topPos + 212,
                0xFFFFFFFF, false);
        }
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX,
                                          int mouseY) {
        // All labels are positioned in renderBg to share the table coordinates.
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY,
                                 float partialTick) {
        graphics.fill(0, 0, width, height, 0xB0000000);
        ensureSelection();
        updateButtonState();
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY,
                                          int button) {
        if (button == 0 && mouseX >= leftPos + TABLE_LEFT
            && mouseX < leftPos + TABLE_RIGHT && mouseY >= topPos + ROW_TOP
            && mouseY < topPos + ROW_TOP + ROWS_PER_PAGE * ROW_HEIGHT) {
            int displayRow = (int)(mouseY - topPos - ROW_TOP) / ROW_HEIGHT;
            int index = page * ROWS_PER_PAGE + displayRow;
            List<PlayerWarehouseRow> rows = visibleRows();
            if (index < rows.size()) {
                select(rows.get(index));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY,
                                            double scrollX, double scrollY) {
        if (mouseX >= leftPos + TABLE_LEFT && mouseX < leftPos + TABLE_RIGHT
            && mouseY >= topPos + ROW_TOP
            && mouseY < topPos + ROW_TOP + ROWS_PER_PAGE * ROW_HEIGHT
            && scrollY != 0.0D) {
            changePage(scrollY > 0.0D ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override public boolean keyPressed(int keyCode, int scanCode,
                                        int modifiers) {
        if (keyCode == 257 || keyCode == 335) {
            submitCurrent();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public void removed() {
        submitCurrent();
        super.removed();
    }

    private List<PlayerWarehouseRow> visibleRows() {
        List<PlayerWarehouseRow> source = menu.rows();
        if (source != cachedSourceRows || saleMode != cachedSaleMode) {
            cachedSourceRows = source;
            cachedSaleMode = saleMode;
            cachedVisibleRows = source.stream()
                .filter(row -> !saleMode || row.units() > 0)
                .toList();
        }
        return cachedVisibleRows;
    }

    private void ensureSelection() {
        List<PlayerWarehouseRow> rows = visibleRows();
        int pages = Math.max(1, (rows.size() + ROWS_PER_PAGE - 1)
            / ROWS_PER_PAGE);
        page = Math.clamp(page, 0, pages - 1);
        PlayerWarehouseRow selected = rows.stream()
            .filter(row -> row.cargoGoodId().equals(selectedGoodId))
            .findFirst().orElse(null);
        if (selected == null && !rows.isEmpty()) {
            select(rows.get(Math.min(page * ROWS_PER_PAGE, rows.size() - 1)));
        }
    }

    private void select(PlayerWarehouseRow row) {
        if (row == null || row.cargoGoodId().equals(selectedGoodId)) return;
        submitCurrent();
        selectedGoodId = row.cargoGoodId();
        loadedDraft = OfferDraft.from(row, saleMode);
        if (priceBox != null) {
            priceBox.setValue(Integer.toString(loadedDraft.price()));
        }
        if (thresholdBox != null) {
            thresholdBox.setValue(Integer.toString(loadedDraft.threshold()));
        }
        if (minimumIntegrityBox != null) {
            minimumIntegrityBox.setValue(Integer.toString(
                loadedDraft.minimumIntegrity()));
        }
    }

    private void submitCurrent() {
        if (selectedGoodId.isBlank() || priceBox == null
            || thresholdBox == null) return;
        int price = parseBounded(priceBox.getValue(), Integer.MAX_VALUE);
        int threshold = parseBounded(thresholdBox.getValue(),
            PlayerTradeListing.MAX_CAPACITY);
        int minimumIntegrity = saleMode || minimumIntegrityBox == null
            ? loadedDraft.minimumIntegrity()
            : parseBounded(minimumIntegrityBox.getValue(), 100);
        OfferDraft current = new OfferDraft(price, threshold,
            minimumIntegrity);
        if (current.equals(loadedDraft)) return;
        PacketDistributor.sendToServer(new UpdatePlayerTradeListingPacket(
            menu.blockPos(), selectedGoodId, saleMode, price, threshold,
            minimumIntegrity));
        loadedDraft = current;
    }

    private void setSaleMode(boolean sale) {
        if (saleMode == sale) return;
        submitCurrent();
        saleMode = sale;
        selectedGoodId = "";
        page = 0;
        loadedDraft = OfferDraft.EMPTY;
        ensureSelection();
        updateButtonState();
    }

    private void changePage(int delta) {
        int pages = pageCount();
        int next = Math.clamp(page + delta, 0, pages - 1);
        if (next == page) return;
        submitCurrent();
        page = next;
        selectedGoodId = "";
        ensureSelection();
        updateButtonState();
    }

    private int pageCount() {
        return Math.max(1, (visibleRows().size() + ROWS_PER_PAGE - 1)
            / ROWS_PER_PAGE);
    }

    private void updateButtonState() {
        if (saleButton != null) saleButton.active = !saleMode;
        if (purchaseButton != null) purchaseButton.active = saleMode;
        if (previousButton != null) previousButton.active = page > 0;
        if (nextButton != null) nextButton.active = page + 1 < pageCount();
        if (thresholdBox != null) thresholdBox.setHint(Component.translatable(
            saleMode
                ? "screen.cargoverse.player_trade_inventory.sale_reserve"
                : "screen.cargoverse.player_trade_inventory.purchase_target"));
        if (minimumIntegrityBox != null) {
            minimumIntegrityBox.visible = !saleMode;
            minimumIntegrityBox.active = !saleMode;
            if (saleMode) minimumIntegrityBox.setFocused(false);
        }
    }

    private static boolean withinMaximum(String value, int maximum) {
        if (value.isEmpty()) return true;
        if (!value.chars().allMatch(Character::isDigit)) return false;
        try {
            return Long.parseLong(value) <= maximum;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private static int parseBounded(String value, int maximum) {
        try {
            return (int)Math.clamp(Long.parseLong(value), 0L, maximum);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static String compact(int value) {
        if (value >= 1_000_000) return value / 1_000_000 + "M";
        if (value >= 10_000) return value / 1_000 + "K";
        return Integer.toString(value);
    }

    private record OfferDraft(int price, int threshold,
                              int minimumIntegrity) {
        private static final OfferDraft EMPTY = new OfferDraft(-1, -1, -1);

        private static OfferDraft from(PlayerWarehouseRow row,
                                       boolean saleMode) {
            return new OfferDraft(saleMode ? row.salePrice()
                : row.purchasePrice(), saleMode ? row.saleReserveUnits()
                : row.purchaseTargetUnits(), row.minimumPurchaseIntegrity());
        }
    }
}

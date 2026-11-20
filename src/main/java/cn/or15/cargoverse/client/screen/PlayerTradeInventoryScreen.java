package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.CargoClassColors;
import cn.or15.cargoverse.client.ClientItemCargoClassifications;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import cn.or15.cargoverse.menu.PlayerTerminalBindingMenu;
import cn.or15.cargoverse.network.UpdatePlayerTradeListingPacket;
import cn.or15.cargoverse.network.SelectPlayerWarehousePacket;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.playertrade.PlayerWarehouseType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import static cn.or15.cargoverse.client.screen.WarehouseInventoryLayout.*;

/** Explicit single-variant editor: choosing, searching, scrolling and closing never save implicitly. */
public final class PlayerTradeInventoryScreen extends AbstractContainerScreen<PlayerTradeInventoryMenu> {
    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath("cargoverse",
        "textures/gui/player_trade_inventory.png");
    private static final String LANG = "screen.cargoverse.player_trade_inventory.";
    static final int INPUT_TEXT_COLOR = 0xFFFFFF;
    private EditBox searchBox, priceBox;
    private final List<StationButton> stationButtons = new ArrayList<>();
    private int stationScroll;
    private AtlasButton saveButton, removeButton;
    private final List<AtlasButton> sortButtons = new ArrayList<>();
    private final List<AtlasButton> warehouseButtons = new ArrayList<>();
    private PlayerWarehouseType displayedWarehouse;
    private boolean saleMode = true, descending, dirty, draggingScroll;
    private WarehouseGoodsView.Sort sort = WarehouseGoodsView.Sort.NAME;
    private String selectedId = "", search = "";
    private int scrollRow;
    private PlayerWarehouseRow selectedSnapshot;
    private List<PlayerWarehouseRow> cachedSource = List.of(), cachedVisible = List.of();
    private String cachedSearch;
    private WarehouseGoodsView.Sort cachedSort;
    private boolean cachedDescending, cachedSale;
    private long cachedClasses = Long.MIN_VALUE;

    public PlayerTradeInventoryScreen(PlayerTradeInventoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    @Override protected void init() {
        super.init();
        leftPos = (width - TOTAL_WIDTH) / 2;
        saleMode=menu.saleMode();
        stationButtons.clear();
        for (int i = 0; i < VISIBLE_STATIONS; i++)
            stationButtons.add(addRenderableWidget(new StationButton(i)));
        if(menu.cargoTerminal()!=null)for(int i=0;i<3;i++)addRenderableWidget(PlayerCargoAreaAlignmentButtons.create(leftPos+4+i*21,topPos+PANEL_HEIGHT,menu.containerId,i,()->menu.cargoTerminal().areaAlignment().ordinal()));
        sortButtons.clear();
        warehouseButtons.clear();
        searchBox = addRenderableWidget(new EditBox(font, leftPos + SEARCH_X, topPos + SEARCH_Y, SEARCH_W, 12, text("search")));
        searchBox.setBordered(false);
        searchBox.setTextColor(INPUT_TEXT_COLOR);
        searchBox.setMaxLength(128);
        searchBox.setHint(text("search_hint").withStyle(style -> style.withColor(INPUT_TEXT_COLOR)));
        searchBox.setValue(search);
        searchBox.setResponder(value -> {
            search = value;
            scrollRow = 0;
            clearSelection();
        });
        for (var value : WarehouseGoodsView.Sort.values()) {
            int i = value.ordinal();
            var button = spriteButton(178 + i * 22, 20, 18, 18, -1, 0, 18, 18,
                "sort_" + value.name().toLowerCase(java.util.Locale.ROOT), () -> setSort(value));
            sortButtons.add(button);
        }
        priceBox = addRenderableWidget(new EditBox(font, leftPos + PRICE_X, topPos + PRICE_Y, PRICE_W, 10, text("unit_price")));
        priceBox.setBordered(false);
        priceBox.setTextColor(INPUT_TEXT_COLOR);
        priceBox.setTextColorUneditable(INPUT_TEXT_COLOR);
        priceBox.setMaxLength(10);
        priceBox.setFilter(PlayerTradeInventoryScreen::validPrice);
        priceBox.setHint(text("price_hint").withStyle(style -> style.withColor(INPUT_TEXT_COLOR)));
        priceBox.setResponder(value -> dirty = true);
        saveButton = spriteButton(202, 172, 18, 18, -1, 0, 18, 18, "list_selected", () -> submit(true));
        removeButton = spriteButton(224, 172, 18, 18, -1, 0, 18, 18, "delist_selected", () -> submit(false));
        for (var type : PlayerWarehouseType.values()) {
            var button = spriteButton(typeButtonX(type.ordinal()), TYPE_BUTTON_Y, TYPE_BUTTON_SIZE, TYPE_BUTTON_SIZE,
                -1, 0, TYPE_BUTTON_SIZE, TYPE_BUTTON_SIZE,
                "warehouse_" + type.id(), () -> {
                    clearSelection();
                    PacketDistributor.sendToServer(new SelectPlayerWarehousePacket(menu.containerId, menu.blockPos(), type));
                });
            button.warehouseType = type;
            warehouseButtons.add(button);
        }
        updateSortTooltips();
        if (selectedSnapshot != null) loadEditor(selectedSnapshot);
        reconcileSelection();
        updateControls();
    }

    private AtlasButton spriteButton(int x, int y, int w, int h, int u, int v, int sw, int sh,
                                      String label, Runnable action) {
        var button = addRenderableWidget(new AtlasButton(leftPos + x, topPos + y, w, h, u, v, sw, sh,
            text(label), action));
        button.setTooltip(Tooltip.create(text(label)));
        return button;
    }

    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(ATLAS, leftPos, topPos, 0, 0, WIDTH, PANEL_HEIGHT, 256, 256);
        graphics.blit(ATLAS, leftPos + TYPE_PANEL_X, topPos + PANEL_HEIGHT,
            TYPE_PANEL_U, TYPE_PANEL_V, TYPE_PANEL_W, TYPE_PANEL_H, 256, 256);
        graphics.drawString(font, text(saleMode ? "sale" : "purchase"), leftPos + 8, topPos + 4, 0x333333, false);
        var rows = visibleRows();
        String count = rows.isEmpty() ? "0/0" : (scrollRow * COLUMNS + 1) + "-"
            + Math.min(rows.size(), (scrollRow + VISIBLE_ROWS) * COLUMNS) + "/" + rows.size();
        graphics.drawString(font, count, leftPos + WIDTH - 9 - font.width(count), topPos + 4, 0x333333, false);
        for (int cell = 0; cell < COLUMNS * VISIBLE_ROWS; cell++) {
            int x = leftPos + x(cell), y = topPos + y(cell);
            int index = scrollRow * COLUMNS + cell;
            if (index >= rows.size()) continue;
            graphics.blit(ATLAS, x, y, CELL_W, CELL_H, 0, 208, 40, 48, 256, 256);
            var row = rows.get(index);
            if (row.cargoGoodId().equals(selectedId)) graphics.renderOutline(x, y, CELL_W, CELL_H, 0xFFE1C574);
            else if (hitCell(mouseX - leftPos, mouseY - topPos) == cell)
                graphics.renderOutline(x, y, CELL_W, CELL_H, 0xFFAAAAAA);
            if (menu.warehouseType().cargoKind().isFluid())
                cn.or15.cargoverse.client.gui.FluidWarehouseIcon.render(graphics, row.cargoGoodId(), x + 4, y + 4, 32);
            else ItemCargoIcon.render(graphics, row.cargoGoodId(), x + 4, y + 4, 32);
            String units = compact(row.units());
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 200);
            graphics.drawString(font, units, x + CELL_W - 3 - font.width(units), y + 29, 0xFFFFFF, true);
            graphics.pose().popPose();
            boolean enabled = enabled(row);
            if (enabled) {
                graphics.blit(ATLAS, x + 3, y + 42, saleMode ? SALE_ARROW_U : PURCHASE_ARROW_U, STATUS_V, 7, 10, 256, 256);
                graphics.drawString(font, compact(price(row)), x + 12, y + 43, 0xFFFFFF, false);
            } else graphics.drawString(font, menu.warehouseType().cargoKind().unit(),
                x + 12, y + 43, 0x777777, false);
        }
        if (rows.isEmpty()) {
            graphics.drawCenteredString(font, text(!menu.vaultAvailable() ? "warehouse_disconnected"
                : search.isBlank() ? "empty_stock" : "no_matches"), leftPos + 128, topPos + 92, 0xDDDDDD);
        }
        int maximum = maxScrollRow(rows.size());
        if (maximum > 0) {
            graphics.fill(leftPos + SCROLL_X, topPos + SCROLL_Y,
                leftPos + SCROLL_X + SCROLL_W, topPos + SCROLL_Y + SCROLL_H, 0xFF252525);
            int offset = scrollThumbOffset(scrollRow, rows.size());
            graphics.blit(ATLAS, leftPos + SCROLL_X, topPos + SCROLL_Y + offset,
                SCROLL_U, SCROLL_V, SCROLL_W, SCROLL_THUMB_H, 256, 256);
        }
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        reconcileSelection();
        updateControls();
        updateStationButtons();
        super.render(graphics, mouseX, mouseY, partialTick);
        int cell = hitCell(mouseX - leftPos, mouseY - topPos);
        int index = scrollRow * COLUMNS + cell;
        var rows = visibleRows();
        if (cell >= 0 && index < rows.size()) renderGoodsTooltip(graphics, rows.get(index), mouseX, mouseY);
    }

    private void renderGoodsTooltip(GuiGraphics graphics, PlayerWarehouseRow row, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(name(row)));
        lines.add(Component.literal(row.cargoGoodId()).withStyle(ChatFormatting.DARK_GRAY));
        if (menu.warehouseType() == PlayerWarehouseType.LIVING) {
            lines.add(Component.translatable(LANG+"living_count",row.units()).withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal((enabled(row)?price(row)+" VB":"---")+" / mob").withStyle(ChatFormatting.GOLD));
            graphics.renderComponentTooltip(font,lines,mouseX,mouseY); return;
        }
        if (menu.warehouseType().cargoKind().isFluid()) {
            lines.add(Component.translatable(LANG + "fluid_amount", row.units(), row.capacity()).withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal((enabled(row) ? price(row) + " VB" : "---") + " / 1000mB").withStyle(ChatFormatting.GOLD));
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
            return;
        }
        var type = ClientItemCargoClassifications.resolve(ItemCargoIcon.itemId(row.cargoGoodId()));
        if (type != null) lines.add(Component.translatable(type.translationKey())
            .withStyle(style -> style.withColor(CargoClassColors.color(type))));
        lines.add(Component.translatable(LANG + "stock_count", row.units()).withStyle(ChatFormatting.GRAY));
        lines.add(enabled(row) ? Component.translatable(LANG + "offer_price", price(row)).append(" / stack ("+row.operationStep()+" pcs)").withStyle(ChatFormatting.GOLD)
            : text("not_listed").withStyle(ChatFormatting.GRAY));
        graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (maxScrollRow(visibleRows().size()) > 0 && mouseX >= leftPos + SCROLL_X - 2
                && mouseX < leftPos + SCROLL_X + SCROLL_W + 2 && mouseY >= topPos + SCROLL_Y
                && mouseY < topPos + SCROLL_Y + SCROLL_H) {
                draggingScroll = true;
                dragScroll(mouseY);
                return true;
            }
            int cell = hitCell(mouseX - leftPos, mouseY - topPos);
            if (cell >= 0) {
                int index = scrollRow * COLUMNS + cell;
                if (index < visibleRows().size()) {
                    var row = visibleRows().get(index);
                    selectedId = row.cargoGoodId();
                    loadEditor(row);
                } else clearSelection();
                updateControls();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (button == 0 && draggingScroll) { dragScroll(mouseY); return true; }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }
    @Override public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) draggingScroll = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        if (overStations(mouseX - leftPos, mouseY - topPos) && dy != 0) {
            stationScroll = Math.clamp(stationScroll + (dy > 0 ? -1 : 1), 0, maxStationScroll(menu.stations().size()));
            updateStationButtons();
            return true;
        }
        if (mouseX >= leftPos + 8 && mouseX < leftPos + 248 && mouseY >= topPos + 42
            && mouseY < topPos + 168 && dy != 0) {
            setScroll(scrollRow + (dy > 0 ? -1 : 1));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, dx, dy);
    }
    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((searchBox.isFocused() || priceBox.isFocused()) && keyCode != 256) {
            if ((keyCode == 257 || keyCode == 335) && priceBox.isFocused()) { submit(true); return true; }
            if (keyCode == 258) return super.keyPressed(keyCode, scanCode, modifiers);
            (priceBox.isFocused() ? priceBox : searchBox).keyPressed(keyCode, scanCode, modifiers);
            return true; // Typing the inventory key must not close this editor.
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void dragScroll(double mouseY) {
        setScroll(scrollRowAt(mouseY - topPos, visibleRows().size()));
    }
    private void setScroll(int row) {
        int next = Math.clamp(row, 0, maxScrollRow(visibleRows().size()));
        if (next != scrollRow) { scrollRow = next; clearSelection(); }
    }
    private void setSort(WarehouseGoodsView.Sort next) {
        descending = next == sort ? !descending : next != WarehouseGoodsView.Sort.NAME;
        sort = next;
        updateSortTooltips();
        scrollRow = 0;
        clearSelection();
    }
    private List<PlayerWarehouseRow> visibleRows() {
        var source = menu.rows();
        long revision = ClientItemCargoClassifications.revision();
        if (source != cachedSource || !search.equals(cachedSearch) || sort != cachedSort
            || descending != cachedDescending || saleMode != cachedSale || revision != cachedClasses) {
            cachedSource = source; cachedSearch = search; cachedSort = sort;
            cachedDescending = descending; cachedSale = saleMode; cachedClasses = revision;
            cachedVisible = WarehouseGoodsView.rows(source, search, sort, descending, saleMode,
                this::name, key -> menu.warehouseType().cargoKind().isFluid()
                    ? menu.warehouseType().id() + " " + Component.translatable(menu.warehouseType().translationKey()).getString()
                    : classification(key));
        }
        return cachedVisible;
    }
    private void reconcileSelection() {
        if (displayedWarehouse != menu.warehouseType()) {
            displayedWarehouse = menu.warehouseType();
            scrollRow = 0;
            draggingScroll = false;
            clearSelection();
        }
        var rows = visibleRows();
        scrollRow = Math.clamp(scrollRow, 0, maxScrollRow(rows.size()));
        if (selectedId.isBlank()) return;
        var row = rows.stream().skip((long)scrollRow * COLUMNS).limit(COLUMNS * VISIBLE_ROWS)
            .filter(value -> value.cargoGoodId().equals(selectedId)).findFirst().orElse(null);
        if (row == null) clearSelection();
        else if (!row.equals(selectedSnapshot) && !dirty) loadEditor(row);
    }
    private void loadEditor(PlayerWarehouseRow row) {
        selectedSnapshot = row;
        priceBox.setValue(enabled(row) ? Integer.toString(price(row)) : "");
        dirty = false;
    }
    private void clearSelection() {
        selectedId = ""; selectedSnapshot = null; dirty = false;
        if (priceBox != null) { priceBox.setValue(""); dirty = false; }
    }
    private void updateControls() {
        boolean selected = selectedSnapshot != null && menu.snapshotReceived() && menu.vaultAvailable()
            ;
        priceBox.setEditable(selected);
        if (!selected && priceBox.isFocused()) priceBox.setFocused(false);
        saveButton.active = selected && selectedSnapshot.units() > 0 && !priceBox.getValue().isBlank();
        removeButton.active = selected && enabled(selectedSnapshot);
        saleMode=menu.saleMode();
        saveButton.active=saveButton.active&&menu.canEditOffers();removeButton.active=removeButton.active&&menu.canEditOffers();priceBox.setEditable(selected&&menu.canEditOffers());
        for (int i = 0; i < sortButtons.size(); i++) sortButtons.get(i).selected = sort.ordinal() == i;
        for (var button : warehouseButtons) {
            button.active = menu.snapshotReceived();
            button.selected = button.warehouseType == menu.warehouseType();
        }
    }
    private void updateSortTooltips() {
        for (int i = 0; i < sortButtons.size(); i++)
            sortButtons.get(i).setTooltip(Tooltip.create(Component.translatable(LANG + "sort_"
                + WarehouseGoodsView.Sort.values()[i].name().toLowerCase(java.util.Locale.ROOT))
                .append(text(descending && sort.ordinal() == i ? "descending" : "ascending"))));
    }
    private void submit(boolean enable) {
        reconcileSelection();
        updateControls();
        if (selectedSnapshot == null || (enable ? !saveButton.active : !removeButton.active)) return;
        int price = enable ? Integer.parseInt(priceBox.getValue()) : 0;
        PacketDistributor.sendToServer(new UpdatePlayerTradeListingPacket(menu.blockPos(), selectedId, saleMode, price, enable));
        if (!enable) priceBox.setValue("");
        dirty = false;
    }
    private boolean enabled(PlayerWarehouseRow row) { return saleMode ? row.salesEnabled() : row.purchasesEnabled(); }
    private int price(PlayerWarehouseRow row) { return saleMode ? row.salePrice() : row.purchasePrice(); }
    private String name(PlayerWarehouseRow row) {
        if(menu.warehouseType()==PlayerWarehouseType.LIVING) return cn.or15.cargoverse.client.gui.LivingWarehouseIcon.name(row.cargoGoodId()).getString();
        if (menu.warehouseType().cargoKind().isFluid()) {
            if (row.cargoGoodId().contains("/variant/") && !row.displayName().isBlank()) return row.displayName();
            return cn.or15.cargoverse.client.gui.FluidWarehouseIcon.sample(row.cargoGoodId()).getHoverName().getString();
        }
        if (row.cargoGoodId().contains("/variant/") && !row.displayName().isBlank()) return row.displayName();
        return new ItemStack(BuiltInRegistries.ITEM.get(ItemCargoIcon.itemId(row.cargoGoodId()))).getHoverName().getString();
    }
    private static String classification(String key) {
        var type = ClientItemCargoClassifications.resolve(ItemCargoIcon.itemId(key));
        return type == null ? "" : type.id() + " " + Component.translatable(type.translationKey()).getString();
    }
    static boolean validPrice(String value) {
        if (value.isEmpty()) return true;
        if (!value.chars().allMatch(c -> c >= '0' && c <= '9')) return false;
        try { return Long.parseLong(value) <= Integer.MAX_VALUE; }
        catch (NumberFormatException invalid) { return false; }
    }
    private static String compact(int value) {
        if (value >= 1_000_000_000) return value / 1_000_000_000 + "B";
        if (value >= 1_000_000) return value / 1_000_000 + "M";
        if (value >= 1_000) return value / 1_000 + "K";
        return Integer.toString(value);
    }
    private static net.minecraft.network.chat.MutableComponent text(String key) { return Component.translatable(LANG + key); }

    private void updateStationButtons() {
        stationScroll = Math.clamp(stationScroll, 0, maxStationScroll(menu.stations().size()));
        for (int i = 0; i < stationButtons.size(); i++) {
            var button = stationButtons.get(i);
            int index = stationScroll + i;
            var station = index < menu.stations().size() ? menu.stations().get(index) : null;
            if (!java.util.Objects.equals(button.station, station)) {
                button.station = station;
                button.visible = station != null;
                button.setMessage(station == null ? Component.empty() : Component.literal(station.name()));
                button.setTooltip(station == null ? null : Tooltip.create(Component.literal(station.name() + "\n"
                    + station.owner() + " · " + station.distance() + "m\n")
                    .append(Component.translatable("screen.cargoverse.terminal_binding.select_hint"))));
            }
            button.visible = station != null;
        }
    }

    private final class StationButton extends Button {
        private PlayerTerminalBindingMenu.Station station;
        StationButton(int row) {
            super(leftPos + STATIONS_X, topPos + STATIONS_Y + row * STATION_STEP, STATION_W, STATION_H,
                Component.empty(), button -> {}, DEFAULT_NARRATION);
            visible = false;
        }
        @Override public void onPress() {
            if (station != null) PacketDistributor.sendToServer(new cn.or15.cargoverse.network.BindPlayerTerminalPacket(
                menu.containerId, station.id().equals(menu.boundStation()) ? null : station.id()));
        }
        @Override protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            // Keep the end cap and selection socket at native resolution while extending the label body.
            int cap = 16, body = STATION_W - cap;
            graphics.blit(ATLAS, getX(), getY(), body, STATION_H, STATION_U, STATION_V,
                STATION_SOURCE_W - cap, STATION_H, 256, 256);
            graphics.blit(ATLAS, getX() + body, getY(), STATION_U + STATION_SOURCE_W - cap,
                STATION_V, cap, STATION_H, 256, 256);
            if (station != null) {
                String name = station.name();
                int available = STATION_W - 24;
                if (font.width(name) > available)
                    name = font.plainSubstrByWidth(name, available - font.width("...")) + "...";
                graphics.drawString(font, name, getX() + 4, getY() + 5, 0x6B4B32, false);
                if (station.id().equals(menu.boundStation()))
                    graphics.blit(ATLAS, getX() + STATION_W - 13, getY() + 4,
                        CONNECTED_U, STATUS_V, CONNECTED_W, STATUS_H, 256, 256);
            }
            if (isHoveredOrFocused()) graphics.renderOutline(getX(), getY(), width, height, 0xFFE1C574);
        }
    }

    private final class AtlasButton extends Button {
        private final int u, v, sw, sh;
        private boolean selected;
        private PlayerWarehouseType warehouseType;
        AtlasButton(int x, int y, int w, int h, int u, int v, int sw, int sh, Component name, Runnable action) {
            super(x, y, w, h, name, button -> action.run(), DEFAULT_NARRATION);
            this.u = u; this.v = v; this.sw = sw; this.sh = sh;
        }
        @Override protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            // Sorting and editing buttons are already painted into the panel background.
            if (u >= 0) graphics.blit(ATLAS, getX(), getY(), width, height, u, v, sw, sh, 256, 256);
            if (warehouseType != null && menu.snapshotReceived()) {
                boolean connected = menu.warehouseConnected(warehouseType);
                graphics.blit(ATLAS, getX() + 10, getY() + 11,
                    connected ? CONNECTED_U : DISCONNECTED_U, STATUS_V,
                    connected ? CONNECTED_W : DISCONNECTED_W, STATUS_H, 256, 256);
            }
            if (!active) graphics.fill(getX(), getY(), getX() + width, getY() + height, 0x88000000);
            if (selected || isHoveredOrFocused())
                graphics.renderOutline(getX(), getY(), width, height, selected ? 0xFFE1C574 : 0xFFFFFFFF);
        }
    }
}

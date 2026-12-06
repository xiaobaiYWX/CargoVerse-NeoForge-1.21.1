package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.blockentity.AutomaticCargoMachineBlockEntity;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
import cn.or15.cargoverse.client.gui.FluidWarehouseIcon;
import cn.or15.cargoverse.client.gui.CargoGuiButton;
import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import cn.or15.cargoverse.client.gui.GuiExitKey;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.client.gui.LivingWarehouseIcon;
import cn.or15.cargoverse.menu.AutomaticCargoLoaderMenu;
import cn.or15.cargoverse.network.ConfigureAutomaticCargoLoaderPacket;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.playertrade.PlayerWarehouseType;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import static cn.or15.cargoverse.client.screen.WarehouseInventoryLayout.*;

public final class AutomaticCargoLoaderScreen extends CargoMenuScreen<AutomaticCargoLoaderMenu> {
    private static final ResourceLocation ATLAS = ResourceLocation.parse("cargoverse:textures/gui/automatic_cargo_loader.png");
    private static final String LANG = "screen.cargoverse.automatic_cargo_loader.";
    private static final int OPTIONS_Y = 171, FILL_X = 12, FIXED_X = 30, AMOUNT_X = 51, APPLY_X = 226;
    private static final int BUTTON_SIZE = 18, AMOUNT_WIDTH = 43, SORT_X = 178, SORT_Y = 19, SORT_STEP = 22;
    private static final int MODES_U = 66, AMOUNT_U = 105, FOOTER_BACKGROUND_U = 150;
    private final GridView view = new GridView();
    private final PlayerWarehouseType[] types = PlayerWarehouseType.values();
    private String selected, search = "";
    private boolean fixed, dragging;
    private int amount, scroll, sort;
    private boolean descending;
    private ScrollInput amountInput;
    private CargoGuiButton applyButton;

    public AutomaticCargoLoaderScreen(AutomaticCargoLoaderMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
        selected = menu.selected();
        fixed = menu.fixed();
        amount = menu.amount();
    }

    @Override protected void init() {
        super.init();
        var searchBox = addRenderableWidget(new EditBox(font, leftPos + SEARCH_X, topPos + 23, SEARCH_W, 12, text("search")));
        searchBox.setBordered(false);
        searchBox.setMaxLength(128);
        searchBox.setHint(text("search"));
        searchBox.setValue(search);
        searchBox.setResponder(value -> { search = value; scroll = 0; });
        amountInput = addRenderableWidget(new ScrollInput(leftPos + AMOUNT_X, topPos + OPTIONS_Y, AMOUNT_WIDTH, BUTTON_SIZE)
            .withRange(1, AutomaticCargoMachineBlockEntity.MAX_AMOUNT + 1).withShiftStep(10)
            .titled(amountTitle()).setState(amount).calling(value -> amount = value));
        updateAmountControl();
        atlasButton(FILL_X, OPTIONS_Y, text("fill"), () -> setFixed(false));
        atlasButton(FIXED_X, OPTIONS_Y, text("fixed"), () -> setFixed(true));
        applyButton = atlasButton(APPLY_X, OPTIONS_Y, text("apply"), this::saveAndExit);
        for (int index = 0; index < types.length; index++) {
            int i = index;
            atlasButton(SORT_X + i * SORT_STEP, SORT_Y, text(i == 0 ? "sort_name" : i == 1 ? "sort_quantity" : "sort_id"),
                () -> sortBy(i));
            atlasButton(typeButtonX(i), TYPE_BUTTON_Y, Component.translatable(types[i].translationKey()), () -> {
                if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i);
            });
        }
    }

    private CargoGuiButton atlasButton(int x, int y, Component label, Runnable action) {
        var button = addRenderableWidget(CargoGuiButton.atlas(leftPos + x, topPos + y, BUTTON_SIZE, BUTTON_SIZE, label, action));
        button.setTooltip(Tooltip.create(label));
        return button;
    }

    @Override protected void saveAndExit() {
        if (selected.isEmpty()) onClose();
        else PacketDistributor.sendToServer(new ConfigureAutomaticCargoLoaderPacket(menu.containerId, selected, fixed, amount));
    }

    @Override protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        sprite(graphics, 0, 0, 0, 0, WIDTH, PANEL_HEIGHT);
        sprite(graphics, TYPE_PANEL_X, PANEL_HEIGHT, TYPE_PANEL_U, TYPE_PANEL_V, TYPE_PANEL_W, TYPE_PANEL_H);
        // Reassemble the footer with the quantity controls at the left. The source strip also contains the unloader's filters.
        graphics.blit(ATLAS, leftPos + FILL_X, topPos + OPTIONS_Y, AMOUNT_U + AMOUNT_WIDTH - FILL_X,
            BUTTON_SIZE, FOOTER_BACKGROUND_U, OPTIONS_Y, 1, BUTTON_SIZE, 256, 256);
        sprite(graphics, FILL_X, OPTIONS_Y, MODES_U, OPTIONS_Y, BUTTON_SIZE * 2, BUTTON_SIZE);
        highlight(graphics, SORT_X + sort * SORT_STEP, SORT_Y);
        highlight(graphics, typeButtonX(menu.warehouseType().ordinal()), TYPE_BUTTON_Y);
        highlight(graphics, fixed ? FIXED_X : FILL_X, OPTIONS_Y);
        if (fixed) {
            sprite(graphics, AMOUNT_X, OPTIONS_Y, AMOUNT_U, OPTIONS_Y, AMOUNT_WIDTH, BUTTON_SIZE);
            GuiButtonFeedback.draw(graphics, leftPos + AMOUNT_X, topPos + OPTIONS_Y, AMOUNT_WIDTH, BUTTON_SIZE,
                amountInput.isMouseOver(mouseX, mouseY));
            AllIcons.I_SCROLL.render(graphics, leftPos + 75, topPos + OPTIONS_Y + 1);
            graphics.drawCenteredString(font, Integer.toString(amount), leftPos + 65, topPos + OPTIONS_Y + 5, 0xFFFFFF);
        }
        if (!selected.isEmpty()) {
            var type = PlayerWarehouseType.require(CargoSelectors.kind(selected).id());
            var row = view.selectedRow;
            if (row == null) row = new PlayerWarehouseRow(selected, 0, 0, 0, 0, false, false, "");
            var label = WarehouseGoodsView.name(type, row);
            graphics.drawString(font, font.plainSubstrByWidth(label, 119), leftPos + 99, topPos + OPTIONS_Y + 5, 0xFFF0D6, true);
        }

        var rows = visibleRows();
        for (int cell = 0; cell < COLUMNS * VISIBLE_ROWS && scroll * COLUMNS + cell < rows.size(); cell++) {
            int x = WarehouseInventoryLayout.x(cell), y = WarehouseInventoryLayout.y(cell);
            var row = rows.get(scroll * COLUMNS + cell);
            sprite(graphics, x, y, 0, 208, CELL_W, CELL_H);
            int ax = leftPos + x, ay = topPos + y;
            if (row.cargoGoodId().equals(selected)) graphics.renderOutline(ax, ay, CELL_W, CELL_H, 0xFFE1C574);
            switch (menu.warehouseType()) {
                case SOLID -> ItemCargoIcon.render(graphics, row.cargoGoodId(), ax + 4, ay + 2, 32);
                case LIQUID -> FluidWarehouseIcon.render(graphics, row.cargoGoodId(), ax + 4, ay + 2, 32);
                case LIVING -> LivingWarehouseIcon.render(graphics, row.cargoGoodId(), ax + 4, ay + 2, 32);
            }
            graphics.drawCenteredString(font, compact(row.units()), ax + CELL_W / 2, ay + 37, 0xFFFFFF);
            GuiButtonFeedback.draw(graphics, ax, ay, CELL_W, CELL_H, over(x, y, CELL_W, CELL_H, mouseX, mouseY));
        }
        if (rows.isEmpty()) {
            var message = !menu.received() ? "loading" : !menu.connected() ? "disconnected" : search.isBlank() ? "empty" : "no_results";
            graphics.drawCenteredString(font, text(message), leftPos + WIDTH / 2, topPos + 98, 0xDDDDDD);
        }
        if (maxScrollRow(rows.size()) > 0) {
            graphics.fill(leftPos + SCROLL_X, topPos + SCROLL_Y,
                leftPos + SCROLL_X + SCROLL_W, topPos + SCROLL_Y + SCROLL_H, 0xFF252525);
            sprite(graphics, SCROLL_X, SCROLL_Y + scrollThumbOffset(scroll, rows.size()), 40, 238, SCROLL_W, SCROLL_THUMB_H);
        }
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 4, 0xFFFFFF, true);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        applyButton.active = !selected.isEmpty();
        super.render(graphics, mouseX, mouseY, partial);
        var row = rowAt(mouseX, mouseY);
        if (row != null) {
            graphics.renderComponentTooltip(font, List.of(Component.literal(WarehouseGoodsView.name(menu.warehouseType(), row)),
                Component.literal(CargoSelectors.quantity(row.cargoGoodId(), row.units()))), mouseX, mouseY);
            return;
        }
        if (fixed && amountInput.isMouseOver(mouseX, mouseY)) {
            graphics.renderTooltip(font, amountInput.getToolTip(), Optional.empty(), mouseX, mouseY);
            return;
        }
        if (!applyButton.active && over(APPLY_X, OPTIONS_Y, BUTTON_SIZE, BUTTON_SIZE, mouseX, mouseY))
            graphics.renderTooltip(font, text("choose"), mouseX, mouseY);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return super.mouseClicked(x, y, button);
        GuiExitKey.blurInputOutside(this, x, y, button);
        var row = rowAt(x, y);
        if (row != null) {
            selected = row.cargoGoodId();
            view.selectedRow = row;
            updateAmountControl();
            return true;
        }
        int count = visibleRows().size();
        if (maxScrollRow(count) > 0 && over(SCROLL_X - 2, SCROLL_Y, SCROLL_W + 4, SCROLL_H, x, y)) {
            scroll = scrollRowAt(y - topPos, count);
            dragging = true;
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (dragging && button == 0) {
            dragging = false;
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (!dragging || button != 0) return super.mouseDragged(x, y, button, dx, dy);
        scroll = scrollRowAt(y - topPos, visibleRows().size());
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (fixed && amountInput.isMouseOver(x, y)) return amountInput.mouseScrolled(x, y, horizontal, vertical);
        if (vertical != 0 && over(GRID_X, GRID_Y, SCROLL_X + SCROLL_W - GRID_X, SCROLL_H, x, y)) {
            int max = maxScrollRow(visibleRows().size());
            scroll = Math.clamp(scroll + (vertical > 0 ? -1 : 1), 0, max);
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override protected void containerTick() {
        super.containerTick();
        amountInput.tick();
    }

    private List<PlayerWarehouseRow> visibleRows() {
        var rows = menu.rows();
        if (view.type != menu.warehouseType()) scroll = 0;
        if (view.source != rows || view.type != menu.warehouseType() || !search.equals(view.search)
            || view.sort != sort || view.descending != descending) {
            view.source = rows;
            view.type = menu.warehouseType();
            view.search = search;
            view.sort = sort;
            view.descending = descending;
            view.rows = WarehouseGoodsView.rows(rows, search, sort == 1 ? WarehouseGoodsView.Sort.QUANTITY : WarehouseGoodsView.Sort.NAME,
                descending, false, row -> WarehouseGoodsView.name(view.type, row),
                key -> view.type == PlayerWarehouseType.SOLID ? WarehouseGoodsView.classification(key) : view.type.id());
            if (sort == 2) {
                var comparator = Comparator.comparing(PlayerWarehouseRow::cargoGoodId);
                view.rows = view.rows.stream().sorted(descending ? comparator.reversed() : comparator).toList();
            }
            rows.stream().filter(row -> row.cargoGoodId().equals(selected)).findFirst().ifPresent(row -> view.selectedRow = row);
        }
        scroll = Math.clamp(scroll, 0, maxScrollRow(view.rows.size()));
        return view.rows;
    }

    private PlayerWarehouseRow rowAt(double x, double y) {
        var rows = visibleRows();
        int cell = hitCell(x - leftPos, y - topPos);
        if (cell < 0) return null;
        int index = scroll * COLUMNS + cell;
        return index < rows.size() ? rows.get(index) : null;
    }

    private void updateAmountControl() {
        amountInput.active = fixed;
        amountInput.visible = fixed;
        amountInput.titled(amountTitle());
        amountInput.onChanged();
    }

    private void setFixed(boolean enabled) {
        fixed = enabled;
        updateAmountControl();
    }

    private void sortBy(int index) {
        descending = sort == index ? !descending : index == 1;
        sort = index;
        scroll = 0;
    }

    private MutableComponent amountTitle() {
        return text(switch (CargoSelectors.kind(selected)) {
            case SOLID -> "amount_items";
            case LIQUID -> "amount_fluid";
            case LIVING -> "amount_living";
        });
    }

    private void highlight(GuiGraphics graphics, int x, int y) { sprite(graphics, x - 2, y - 2, 40, 208, 22, 22); }

    private void sprite(GuiGraphics graphics, int x, int y, int u, int v, int w, int h) {
        graphics.blit(ATLAS, leftPos + x, topPos + y, u, v, w, h, 256, 256);
    }

    private boolean over(int x, int y, int w, int h, double mouseX, double mouseY) {
        double lx = mouseX - leftPos, ly = mouseY - topPos;
        return lx >= x && lx < x + w && ly >= y && ly < y + h;
    }

    private static String compact(int count) {
        if (count >= 1_000_000_000) return count / 1_000_000_000 + "B";
        if (count >= 1_000_000) return count / 1_000_000 + "M";
        return count >= 1_000 ? count / 1_000 + "K" : Integer.toString(count);
    }

    private static MutableComponent text(String key) { return Component.translatable(LANG + key); }

    private static final class GridView {
        private List<PlayerWarehouseRow> source, rows = List.of();
        private PlayerWarehouseType type;
        private PlayerWarehouseRow selectedRow;
        private String search;
        private int sort;
        private boolean descending;
    }
}

package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.network.ConfirmCargoManufacturingOrderPacket;
import cn.or15.cargoverse.network.OpenCargoManufacturingOrderPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/** Player-private material allocation and final manufacturing confirmation. */
public final class CargoManufacturingOrderScreen extends Screen {
    private static final String LANG = "screen.cargoverse.cargo_manufacturing_order.";
    private static final int PANEL_WIDTH = 450;
    private static final int PANEL_HEIGHT = 250;
    private static final int TEXT = 0xFFE8D7B2;
    private static final int MUTED = 0xFF9D927F;
    private static final int GOOD = 0xFF83C56A;
    private static final int BAD = 0xFFE06C75;
    private static final int VISIBLE_SELECTED_ROWS = 8;
    private final OpenCargoManufacturingOrderPacket order;
    private int selectedScroll;

    public CargoManufacturingOrderScreen(OpenCargoManufacturingOrderPacket order) {
        super(Component.translatable(LANG + "title"));
        this.order = order;
    }

    @Override
    protected void init() {
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        Button confirm = Button.builder(Component.translatable(LANG + "confirm"),
            button -> confirm()).pos(left + 104, top + 218).size(116, 20).build();
        confirm.active = order.confirmable();
        addRenderableWidget(confirm);
        addRenderableWidget(Button.builder(Component.translatable(LANG + "cancel"),
            button -> onClose()).pos(left + 230, top + 218).size(116, 20).build());
    }

    private void confirm() {
        if (!order.confirmable()) return;
        PacketDistributor.sendToServer(new ConfirmCargoManufacturingOrderPacket(
            order.platformPos(), order.token()));
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0x99000000);
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        UiSkin.drawCargoVersePanel(graphics, left, top, PANEL_WIDTH, PANEL_HEIGHT);
        graphics.drawCenteredString(font, title, width / 2, top + 11, TEXT);
        graphics.drawString(font, order.containerName(), left + 16, top + 31,
            TEXT, false);
        graphics.drawString(font,
            Component.translatable(LANG + "price", order.price(), order.currencyName()),
            left + 286, top + 31, TEXT, false);
        graphics.drawString(font, order.status(), left + 16, top + 47,
            order.confirmable() ? GOOD : BAD, false);
        graphics.drawString(font, Component.translatable(LANG + "requirements"),
            left + 16, top + 65, MUTED, false);
        graphics.drawString(font, Component.translatable(LANG + "allocation"),
            left + 238, top + 65, MUTED, false);
        if (order.selectedItems().size() > VISIBLE_SELECTED_ROWS) {
            int lastPage = order.selectedItems().size() - VISIBLE_SELECTED_ROWS + 1;
            graphics.drawString(font, (selectedScroll + 1) + "/" + lastPage,
                left + 407, top + 65, MUTED, false);
        }
        renderRequirements(graphics, left + 16, top + 80);
        renderSelected(graphics, left + 238, top + 80);
        this.renderables.forEach(renderable ->
            renderable.render(graphics, mouseX, mouseY, partialTick));
    }

    private void renderRequirements(GuiGraphics graphics, int x, int y) {
        for (int i = 0; i < order.requirements().size(); i++) {
            var row = order.requirements().get(i);
            int rowY = y + i * 17;
            graphics.renderItem(item(row.itemId()), x, rowY - 4);
            int color = row.missing() == 0 ? TEXT : BAD;
            String count = row.allocated() + "/" + row.required();
            graphics.drawString(font, row.label(), x + 20, rowY, color, false);
            graphics.drawString(font, count, x + 172, rowY, color, false);
        }
    }

    private void renderSelected(GuiGraphics graphics, int x, int y) {
        int end = Math.min(order.selectedItems().size(),
            selectedScroll + VISIBLE_SELECTED_ROWS);
        for (int i = selectedScroll; i < end; i++) {
            var row = order.selectedItems().get(i);
            int rowY = y + (i - selectedScroll) * 17;
            graphics.renderItem(item(row.itemId()), x, rowY - 4);
            graphics.drawString(font, row.label(), x + 20, rowY, TEXT, false);
            graphics.drawString(font, "x" + row.count(), x + 180, rowY, TEXT, false);
        }
    }

    private static ItemStack item(String value) {
        ResourceLocation id = ResourceLocation.tryParse(value);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX,
                                 double scrollY) {
        int maximum = Math.max(0, order.selectedItems().size() - VISIBLE_SELECTED_ROWS);
        if (maximum == 0) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        if (mouseX < left + 230 || mouseX >= left + PANEL_WIDTH - 12
            || mouseY < top + 75 || mouseY >= top + 216) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        selectedScroll = Math.max(0, Math.min(maximum,
            selectedScroll + (scrollY < 0 ? 1 : -1)));
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
}

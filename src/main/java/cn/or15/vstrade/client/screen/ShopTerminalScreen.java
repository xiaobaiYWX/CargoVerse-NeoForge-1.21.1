package cn.or15.vstrade.client.screen;

import cn.or15.vstrade.menu.ShopTerminalMenu;
import cn.or15.vstrade.network.TriggerShopCheckoutPacket;
import cn.or15.vstrade.network.UpdateShopTerminalConfigPacket;
import cn.or15.vstrade.shop.ShopCheckoutHelper;
import cn.or15.vstrade.trade.CargoShippingLicense;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public class ShopTerminalScreen extends AbstractContainerScreen<ShopTerminalMenu> {
    private static final int WIDTH = 420;
    private static final int HEIGHT = 350;
    private static final int LIST_X = 15;
    private static final int LIST_Y = 45;
    private static final int LIST_W = 160;
    private static final int LIST_H = 260;
    private static final int PREVIEW_X = 182;
    private static final int PREVIEW_Y = 45;
    private static final int PREVIEW_W = 220;
    private static final int PREVIEW_H = 160;
    private static final int INFO_X = 182;
    private static final int INFO_Y = 213;
    private static final int INFO_W = 220;
    private static final int INFO_H = 70;
    private static final int QTY_X = 183;
    private static final int QTY_Y = 288;
    private static final int QTY_W = 45;
    private static final int QTY_H = 18;
    private static final int MINUS_X = 232;
    private static final int PLUS_X = 254;
    private static final int BUTTON_Y = 287;
    private static final int CART_X = 282;
    private static final int CART_W = 70;
    private static final int CHECKOUT_X = 354;
    private static final int CHECKOUT_W = 49;
    private static final int BUTTON_H = 20;
    private static final int SHOP_ID_X = LIST_X;
    private static final int SHOP_ID_Y = LIST_Y + LIST_H + 20;
    private static final int SHOP_ID_W = 76;
    private static final int SHOP_ID_H = 18;
    private static final int TRADE_POINT_ID_X = SHOP_ID_X + SHOP_ID_W + 8;
    private static final int TRADE_POINT_ID_W = LIST_W - SHOP_ID_W - 8;
    private static final int ENTRY_X = LIST_X + 8;
    private static final int ENTRY_Y = LIST_Y + 26;
    private static final int ENTRY_H = 34;
    private static final int PANEL_INSET = UiSkin.CAROVERSE_PANEL_BORDER;
    private static final int CART_PILE_CENTER_X = PREVIEW_X + PREVIEW_W - 66;
    private static final int CART_PILE_CENTER_Y = PREVIEW_Y + 77;
    private static final int CART_PILE_RADIUS = 52;
    private static final int MAX_CART_PILE_ICONS = 32;
    private static final float CART_PILE_ICON_SCALE = 1.7F;
    private static final int CART_REMOVE_HIT_W = 10;
    private static final int CART_REMOVE_HIT_H = 10;

    private EditBox quantityBox;
    private EditBox shopDefinitionBox;
    private EditBox tradePointIdBox;
    private int selectedIndex = -1;
    private Component feedback = Component.empty();
    private final Map<Integer, Integer> cart = new LinkedHashMap<>();
    private final List<VisualCartIcon> visualCartIcons = new ArrayList<>();
    private int nextVisualCartSlot = 0;

    public ShopTerminalScreen(ShopTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        CaroverseGuiScaleGuard.acquire(WIDTH, HEIGHT);
        this.imageWidth = WIDTH;
        this.imageHeight = HEIGHT;
        this.inventoryLabelY = 10000;
        this.titleLabelY = 10000;
    }

    @Override
    protected void init() {
        super.init();
        this.quantityBox = new EditBox(this.font, this.leftPos + QTY_X, this.topPos + QTY_Y, QTY_W, QTY_H, Component.translatable("screen.cargoverse.shop.quantity"));
        this.quantityBox.setValue("1");
        this.quantityBox.setFilter(value -> value.isEmpty() || value.matches("\\d{0,3}"));
        this.addRenderableWidget(this.quantityBox);
        if (this.menu.isAdminMode()) {
            this.shopDefinitionBox = new EditBox(this.font, this.leftPos + SHOP_ID_X, this.topPos + SHOP_ID_Y, SHOP_ID_W, SHOP_ID_H, Component.translatable("screen.cargoverse.shop.shop_definition_id"));
            this.shopDefinitionBox.setMaxLength(256);
            this.shopDefinitionBox.setValue(this.menu.getShopDefinitionId());
            this.addRenderableWidget(this.shopDefinitionBox);
            this.tradePointIdBox = new EditBox(this.font, this.leftPos + TRADE_POINT_ID_X, this.topPos + SHOP_ID_Y, TRADE_POINT_ID_W, SHOP_ID_H, Component.translatable("screen.cargoverse.shop.tradePointId"));
            this.tradePointIdBox.setMaxLength(64);
            this.tradePointIdBox.setValue(this.menu.getTradePointId());
            this.addRenderableWidget(this.tradePointIdBox);
        }

        this.addRenderableWidget(Button.builder(Component.literal("-"), button -> adjustQuantity(-1))
            .bounds(this.leftPos + MINUS_X, this.topPos + BUTTON_Y, BUTTON_H, BUTTON_H)
            .build());
        this.addRenderableWidget(Button.builder(Component.literal("+"), button -> adjustQuantity(1))
            .bounds(this.leftPos + PLUS_X, this.topPos + BUTTON_Y, BUTTON_H, BUTTON_H)
            .build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.cargoverse.shop.button.add_to_cart"), button -> addSelectedToCart())
            .bounds(this.leftPos + CART_X, this.topPos + BUTTON_Y, CART_W, BUTTON_H)
            .build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.cargoverse.shop.button.checkout"), button -> checkout())
            .bounds(this.leftPos + CHECKOUT_X, this.topPos + BUTTON_Y, CHECKOUT_W, BUTTON_H)
            .build());
    }

    @Override
    public void removed() {
        if (this.menu.isAdminMode()) {
            saveShopDefinitionId();
        }
        super.removed();
        CaroverseGuiScaleGuard.release();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        UiSkin.drawCaroversePanel(graphics, x + LIST_X, y + LIST_Y, LIST_W, LIST_H);
        UiSkin.drawCaroversePanel(graphics, x + PREVIEW_X, y + PREVIEW_Y, PREVIEW_W, PREVIEW_H);
        UiSkin.drawCaroversePanel(graphics, x + INFO_X, y + INFO_Y, INFO_W, INFO_H);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        drawLabel(graphics, "screen.cargoverse.shop.label.trade_list", LIST_X + 8, LIST_Y + 8, 0xFFE8D7B2);
        drawLabel(graphics, "screen.cargoverse.shop.label.preview", PREVIEW_X + 8, PREVIEW_Y + 8, 0xFFE8D7B2);
        drawLabel(graphics, "screen.cargoverse.shop.label.info", INFO_X + 8, INFO_Y + 8, 0xFFE8D7B2);

        renderCommodityList(graphics);

        ShopTerminalMenu.CommodityEntry selected = selectedEntry();
        if (selected == null) {
            Component preview = Component.translatable("screen.cargoverse.shop.placeholder.preview");
            graphics.drawString(this.font, preview, PREVIEW_X + 58, PREVIEW_Y + 72, 0xFFB9C9D9, false);
        } else {
            renderCommodityInfo(graphics, selected);
        }
        renderCart(graphics);

        graphics.drawString(this.font, this.feedback, QTY_X, BUTTON_Y + BUTTON_H + 8, 0xFF9BE087, false);
        if (this.menu.isAdminMode()) {
            graphics.drawString(this.font, Component.translatable("screen.cargoverse.shop.label.shop_definition_id"), SHOP_ID_X, SHOP_ID_Y - 11, 0xFFE8D7B2, false);
            graphics.drawString(this.font, Component.translatable("screen.cargoverse.shop.label.tradePointId"), TRADE_POINT_ID_X, SHOP_ID_Y - 11, 0xFFE8D7B2, false);
        }
    }

    private void drawLabel(GuiGraphics graphics, String key, int x, int y, int color) {
        graphics.drawString(this.font, Component.translatable(key), x, y, color, false);
    }

    private void adjustQuantity(int delta) {
        int quantity;
        try {
            quantity = Integer.parseInt(this.quantityBox.getValue());
        } catch (NumberFormatException ignored) {
            quantity = 1;
        }
        quantity = Math.max(1, Math.min(999, quantity + delta));
        this.quantityBox.setValue(Integer.toString(quantity));
    }

    private int quantity() {
        try {
            return Math.max(1, Math.min(999, Integer.parseInt(this.quantityBox.getValue())));
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

    private void addSelectedToCart() {
        ShopTerminalMenu.CommodityEntry selected = selectedEntry();
        if (selected == null) {
            this.feedback = Component.translatable("screen.cargoverse.shop.feedback.no_selection");
            return;
        }
        if (!CargoShippingLicense.canPurchase(this.menu.getLicenseLevel(), selected.requiredLicense())) {
            this.feedback = Component.translatable("screen.cargoverse.shop.feedback.license_locked", selected.requiredLicense(), this.menu.getLicenseLevel());
            return;
        }
        int addUnits = quantity();
        int existingUnits = this.cart.getOrDefault(selected.index(), 0);
        int maxPurchase = Math.max(0, selected.maxPurchase());
        if (maxPurchase > 0 && existingUnits + addUnits > selected.stockRemaining()) {
            this.feedback = Component.translatable("screen.cargoverse.shop.feedback.purchase_limit");
            return;
        }
        this.cart.put(selected.index(), existingUnits + addUnits);
        addVisualCartIcons(selected, addUnits);
        this.feedback = Component.translatable("screen.cargoverse.shop.feedback.added_to_cart");
    }

    private void addVisualCartIcons(ShopTerminalMenu.CommodityEntry entry, int units) {
        int remainingSlots = MAX_CART_PILE_ICONS - this.visualCartIcons.size();
        if (remainingSlots <= 0) {
            return;
        }
        int iconCount = Math.min(remainingSlots, Math.max(0, entry.count() * units));
        for (int i = 0; i < iconCount; i++) {
            this.visualCartIcons.add(new VisualCartIcon(entry.index(), this.nextVisualCartSlot++));
        }
    }

    private void checkout() {
        if (this.cart.isEmpty()) {
            this.feedback = Component.translatable("screen.cargoverse.shop.feedback.empty_cart");
            return;
        }
        List<ShopCheckoutHelper.CartLine> lines = new ArrayList<>();
        for (Map.Entry<Integer, Integer> entry : this.cart.entrySet()) {
            lines.add(new ShopCheckoutHelper.CartLine(entry.getKey(), entry.getValue()));
        }
        PacketDistributor.sendToServer(new TriggerShopCheckoutPacket(this.menu.getBlockPos(), lines));
        this.feedback = Component.translatable("screen.cargoverse.shop.feedback.checkout_processing");
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.getFocused() instanceof EditBox box && box.isFocused()) {
            if (this.minecraft != null && this.minecraft.options.keyInventory.matches(keyCode, scanCode)) {
                return true;
            }
        }
        if (((this.shopDefinitionBox != null && this.shopDefinitionBox.isFocused()) || (this.tradePointIdBox != null && this.tradePointIdBox.isFocused())) && (keyCode == 257 || keyCode == 335)) {
            saveShopDefinitionId();
            this.feedback = Component.translatable("screen.cargoverse.shop.feedback.saved");
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int localX = (int) mouseX - this.leftPos;
            int localY = (int) mouseY - this.topPos;
            int removeCartIndex = cartRemoveIndexAt(localX, localY);
            if (removeCartIndex >= 0) {
                removeCartLine(removeCartIndex);
                return true;
            }
            int index = commodityIndexAt(localX, localY);
            if (index >= 0) {
                this.selectedIndex = index;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void saveShopDefinitionId() {
        if (this.shopDefinitionBox == null) {
            return;
        }
        String value = this.shopDefinitionBox.getValue() == null ? "" : this.shopDefinitionBox.getValue().trim();
        String tradePointId = this.tradePointIdBox == null || this.tradePointIdBox.getValue() == null ? "" : this.tradePointIdBox.getValue().trim();
        if (!value.equals(this.menu.getShopDefinitionId()) || !tradePointId.equals(this.menu.getTradePointId())) {
            PacketDistributor.sendToServer(new UpdateShopTerminalConfigPacket(this.menu.getBlockPos(), value, tradePointId));
        }
    }

    private void renderCommodityList(GuiGraphics graphics) {
        List<ShopTerminalMenu.CommodityEntry> entries = this.menu.getCommodities();
        if (entries.isEmpty()) {
            Component emptyList = Component.translatable("screen.cargoverse.shop.placeholder.empty_list");
            graphics.drawString(this.font, emptyList, LIST_X + 18, LIST_Y + 118, 0xFFB9C9D9, false);
            return;
        }

        int listBottom = LIST_Y + LIST_H - 8;
        int maxRows = Math.max(0, (listBottom - ENTRY_Y) / ENTRY_H);
        int entryFillLeft = LIST_X + PANEL_INSET;
        int entryFillRight = LIST_X + LIST_W - PANEL_INSET;
        for (int i = 0; i < Math.min(entries.size(), maxRows); i++) {
            ShopTerminalMenu.CommodityEntry entry = entries.get(i);
            int y = ENTRY_Y + i * ENTRY_H;
            if (i == this.selectedIndex) {
                graphics.fill(entryFillLeft, y - 2, entryFillRight, y + ENTRY_H - 4, 0x99446EA6);
            }
            graphics.drawString(this.font, itemName(entry), ENTRY_X, y, 0xFFFFFFFF, false);
            graphics.drawString(this.font,
                Component.translatable("screen.cargoverse.shop.list.price", priceText(entry.currencyId(), entry.price())),
                ENTRY_X,
                y + 12,
                0xFFE8D36A,
                false);
            int iconX = LIST_X + LIST_W - PANEL_INSET - 38;
            renderCommodityIcon(graphics, entry, iconX, y + 6);
            graphics.drawString(this.font, Component.literal("x " + entry.count()), iconX + 19, y + 10, 0xFFFFFFFF, false);
        }
    }

    private void renderCommodityInfo(GuiGraphics graphics, ShopTerminalMenu.CommodityEntry entry) {
        int x = INFO_X + 8;
        int y = INFO_Y + 25;
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.shop.info.item_count", entry.count()), x, y, 0xFFB9C9D9, false);
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.shop.info.required_license", entry.requiredLicense()), x, y + 14, 0xFFB9C9D9, false);
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.shop.info.max_purchase", entry.maxPurchase() <= 0 ? Component.translatable("screen.cargoverse.shop.value.unlimited") : Component.literal(Integer.toString(entry.stockRemaining()))), x, y + 28, 0xFFB9C9D9, false);
    }

    private void renderCart(GuiGraphics graphics) {
        int x = PREVIEW_X + 12;
        int y = PREVIEW_Y + 30;
        renderCartPile(graphics);
        if (this.cart.isEmpty()) {
            graphics.drawString(this.font, Component.translatable("screen.cargoverse.shop.cart.empty"), x, y, 0xFFB9C9D9, false);
            return;
        }
        drawCartTotal(graphics);
        int row = 0;
        for (Map.Entry<Integer, Integer> cartEntry : this.cart.entrySet()) {
            ShopTerminalMenu.CommodityEntry commodity = commodityByIndex(cartEntry.getKey());
            if (commodity == null) {
                continue;
            }
            int lineY = y + row * 12;
            if (lineY > PREVIEW_Y + PREVIEW_H - 18) {
                graphics.drawString(this.font, Component.literal("..."), x, lineY, 0xFFB9C9D9, false);
                break;
            }
            Component line = Component.literal("")
                .append(itemName(commodity))
                .append(Component.literal(" x" + (commodity.count() * cartEntry.getValue())));
            graphics.drawString(this.font, line, x, lineY, 0xFFFFFFFF, false);
            graphics.drawString(this.font, Component.literal("-"), x + this.font.width(line) + 8, lineY, 0xFFFF9A8A, false);
            row++;
        }
    }

    private void drawCartTotal(GuiGraphics graphics) {
        Map<String, Integer> totals = new LinkedHashMap<>();
        for (Map.Entry<Integer, Integer> cartEntry : this.cart.entrySet()) {
            ShopTerminalMenu.CommodityEntry commodity = commodityByIndex(cartEntry.getKey());
            if (commodity == null) {
                continue;
            }
            totals.merge(commodity.currencyId(), commodity.price() * cartEntry.getValue(), Integer::sum);
        }
        int row = 0;
        int y = PREVIEW_Y + PREVIEW_H - 32;
        for (Map.Entry<String, Integer> total : totals.entrySet()) {
            Component line = Component.translatable("screen.cargoverse.shop.cart.total", priceText(total.getKey(), total.getValue()));
            graphics.drawString(this.font, line, PREVIEW_X + 12, y + row * 12, 0xFFE8D36A, false);
            row++;
        }
    }

    private void renderCartPile(GuiGraphics graphics) {
        drawCartPileArea(graphics, CART_PILE_CENTER_X, CART_PILE_CENTER_Y, CART_PILE_RADIUS);
        if (this.cart.isEmpty()) {
            this.visualCartIcons.clear();
            return;
        }
        for (int i = 0; i < this.visualCartIcons.size(); i++) {
            VisualCartIcon icon = this.visualCartIcons.get(i);
            ShopTerminalMenu.CommodityEntry commodity = commodityByIndex(icon.commodityIndex());
            if (commodity == null) {
                continue;
            }
            ItemStack stack = itemStack(commodity.itemId());
            if (stack.isEmpty()) {
                continue;
            }
            drawCartPileIcon(graphics, stack, icon.slot(), i);
        }
    }

    private void drawCartPileArea(GuiGraphics graphics, int centerX, int centerY, int radius) {
        for (int dy = -radius; dy <= radius; dy += 2) {
            int halfWidth = (int) Math.sqrt(radius * radius - dy * dy);
            graphics.fill(centerX - halfWidth, centerY + dy, centerX + halfWidth, centerY + dy + 2, 0x2230180C);
        }
        for (int dy = -radius; dy <= radius; dy += 4) {
            int halfWidth = (int) Math.sqrt(radius * radius - dy * dy);
            graphics.fill(centerX - halfWidth, centerY + dy, centerX + halfWidth, centerY + dy + 1, 0x183A2A18);
        }
    }

    private void drawCartPileIcon(GuiGraphics graphics, ItemStack stack, int slot, int drawIndex) {
        int seed = slot;
        double angle = seed * 2.399963229728653D;
        int densityIndex = Math.floorMod(slot, MAX_CART_PILE_ICONS);
        double normalized = Math.min(1.0D, densityIndex / (double) Math.max(1, MAX_CART_PILE_ICONS - 1));
        double radius = (0.26D + Math.sqrt(normalized) * 0.74D) * CART_PILE_RADIUS * 0.78D;
        double jitterRadius = (noise(seed, 17) - 0.5D) * 14.0D;
        double x = CART_PILE_CENTER_X + Math.cos(angle) * (radius + jitterRadius);
        double y = CART_PILE_CENTER_Y + Math.sin(angle) * (radius + jitterRadius);
        float rotation = (float) (noise(seed, 43) * 24.0D - 12.0D);

        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 160.0D + drawIndex * 8.0D);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(rotation));
        graphics.pose().scale(CART_PILE_ICON_SCALE, CART_PILE_ICON_SCALE, 1.0F);
        graphics.renderItem(stack, -8, -8);
        graphics.pose().popPose();
    }

    private static double noise(int index, int salt) {
        int value = index * 1103515245 + salt * 12345;
        value ^= value >>> 16;
        return (value & 0x7fffffff) / (double) 0x7fffffff;
    }

    private int commodityIndexAt(int localX, int localY) {
        if (localX < ENTRY_X || localX > LIST_X + LIST_W - 8 || localY < ENTRY_Y || localY >= LIST_Y + LIST_H - 8) {
            return -1;
        }
        int index = (localY - ENTRY_Y) / ENTRY_H;
        return index >= 0 && index < this.menu.getCommodities().size() ? index : -1;
    }

    private int cartRemoveIndexAt(int localX, int localY) {
        if (this.cart.isEmpty()) {
            return -1;
        }
        int x = PREVIEW_X + 12;
        int y = PREVIEW_Y + 30;
        int row = 0;
        for (Map.Entry<Integer, Integer> cartEntry : this.cart.entrySet()) {
            ShopTerminalMenu.CommodityEntry commodity = commodityByIndex(cartEntry.getKey());
            if (commodity == null) {
                continue;
            }
            int lineY = y + row * 12;
            if (lineY > PREVIEW_Y + PREVIEW_H - 18) {
                break;
            }
            Component line = Component.literal("")
                .append(itemName(commodity))
                .append(Component.literal(" x" + (commodity.count() * cartEntry.getValue())));
            int removeX = x + this.font.width(line) + 8;
            if (localX >= removeX && localX < removeX + CART_REMOVE_HIT_W && localY >= lineY && localY < lineY + CART_REMOVE_HIT_H) {
                return cartEntry.getKey();
            }
            row++;
        }
        return -1;
    }

    private void removeCartLine(int commodityIndex) {
        if (this.cart.remove(commodityIndex) == null) {
            return;
        }
        this.visualCartIcons.removeIf(icon -> icon.commodityIndex() == commodityIndex);
        this.feedback = Component.empty();
    }

    private ShopTerminalMenu.CommodityEntry selectedEntry() {
        List<ShopTerminalMenu.CommodityEntry> entries = this.menu.getCommodities();
        return this.selectedIndex >= 0 && this.selectedIndex < entries.size() ? entries.get(this.selectedIndex) : null;
    }

    private ShopTerminalMenu.CommodityEntry commodityByIndex(int index) {
        for (ShopTerminalMenu.CommodityEntry entry : this.menu.getCommodities()) {
            if (entry.index() == index) {
                return entry;
            }
        }
        return null;
    }

    public void setFeedback(String message, boolean success) {
        this.feedback = Component.literal(message == null ? "" : message)
            .withStyle(success ? ChatFormatting.GREEN : ChatFormatting.RED);
        if (success) {
            this.cart.clear();
            this.visualCartIcons.clear();
        }
    }

    private Component itemName(ShopTerminalMenu.CommodityEntry entry) {
        if (entry.displayName() != null && !entry.displayName().isBlank()) {
            return Component.literal(entry.displayName());
        }
        return itemName(entry.itemId());
    }

    private void renderCommodityIcon(GuiGraphics graphics, ShopTerminalMenu.CommodityEntry entry, int x, int y) {
        ItemStack stack = itemStack(entry.itemId());
        if (!stack.isEmpty()) {
            graphics.renderItem(stack, x, y);
        }
    }

    private ItemStack itemStack(String itemId) {
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == net.minecraft.world.item.Items.AIR) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(item);
    }

    private Component itemName(String itemId) {
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) {
            return Component.literal(itemId).withStyle(ChatFormatting.RED);
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == net.minecraft.world.item.Items.AIR) {
            return Component.literal(itemId).withStyle(ChatFormatting.RED);
        }
        return Component.translatable(item.getDescriptionId());
    }

    private Component priceText(String currencyId, int price) {
        return Component.literal("")
            .append(itemName(currencyId))
            .append(Component.literal(" x" + price));
    }

    private record VisualCartIcon(int commodityIndex, int slot) {
    }
}

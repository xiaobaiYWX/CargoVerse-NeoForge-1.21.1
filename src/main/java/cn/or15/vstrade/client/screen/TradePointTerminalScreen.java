package cn.or15.vstrade.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import cn.or15.vstrade.menu.TradePointTerminalMenu;
import cn.or15.vstrade.network.UpdateTradePointTerminalConfigPacket;
import cn.or15.vstrade.trade.CargoType;
import cn.or15.vstrade.trade.TradePointEconomyHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Locale;

public class TradePointTerminalScreen extends AbstractContainerScreen<TradePointTerminalMenu> {
    private static final int WIDTH = 760;
    private static final int HEIGHT = 430;
    private static final int GAP = 10;
    private static final int TOP_X = 10;
    private static final int TOP_Y = 8;
    private static final int TOP_W = 740;
    private static final int TOP_H = 116;
    private static final int SUPPLY_X = 10;
    private static final int SUPPLY_Y = 134;
    private static final int SUPPLY_W = 350;
    private static final int SUPPLY_H = 244;
    private static final int INFO_X = 370;
    private static final int INFO_Y = 134;
    private static final int INFO_W = 190;
    private static final int INFO_H = 244;
    private static final int SENSITIVITY_X = 570;
    private static final int SENSITIVITY_Y = 134;
    private static final int SENSITIVITY_W = 180;
    private static final int SENSITIVITY_H = 244;
    private static final int ADMIN_Y = 396;
    private static final int INPUT_W = 250;
    private static final int INPUT_H = 18;
    private static final int PROSPERITY_ICON_SIZE = 52;
    private static final int CARGO_ICON_SIZE = 24;
    private static final int SENSITIVITY_ICON_SIZE = 30;
    private static final int[] PROSPERITY_SOURCE_W = {99, 112, 157, 153, 155, 178};
    private static final int[] PROSPERITY_SOURCE_H = {81, 101, 109, 126, 150, 173};

    private EditBox definitionIdBox;
    private Component feedback = Component.empty();

    public TradePointTerminalScreen(TradePointTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = WIDTH;
        this.imageHeight = HEIGHT;
        this.inventoryLabelY = 10000;
        this.titleLabelY = 10000;
    }

    @Override
    protected void init() {
        super.init();
        if (!this.menu.isAdminMode()) {
            return;
        }
        this.definitionIdBox = new EditBox(this.font, this.leftPos + 300, this.topPos + ADMIN_Y, INPUT_W, INPUT_H, Component.translatable("screen.cargoverse.trade_point.definition_id"));
        this.definitionIdBox.setMaxLength(256);
        this.definitionIdBox.setValue(this.menu.getTradePointDefinitionId());
        this.addRenderableWidget(this.definitionIdBox);

        this.addRenderableWidget(Button.builder(Component.translatable("screen.cargoverse.trade_point.save"), button -> save())
            .bounds(this.leftPos + 560, this.topPos + ADMIN_Y - 1, 82, 20)
            .build());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        UiSkin.drawCaroversePanel(graphics, this.leftPos + TOP_X, this.topPos + TOP_Y, TOP_W, TOP_H);
        UiSkin.drawCaroversePanel(graphics, this.leftPos + SUPPLY_X, this.topPos + SUPPLY_Y, SUPPLY_W, SUPPLY_H);
        UiSkin.drawCaroversePanel(graphics, this.leftPos + INFO_X, this.topPos + INFO_Y, INFO_W, INFO_H);
        UiSkin.drawCaroversePanel(graphics, this.leftPos + SENSITIVITY_X, this.topPos + SENSITIVITY_Y, SENSITIVITY_W, SENSITIVITY_H);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        TradePointEconomyHelper.TradePointSnapshot snapshot = this.menu.getSnapshot();
        renderProsperity(graphics, snapshot);
        renderSupply(graphics, snapshot);
        renderInfo(graphics, snapshot);
        renderSensitivity(graphics, snapshot);
        renderFooter(graphics);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 && this.menu.isAdminMode()) {
            save();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isOverTradePointId(mouseX, mouseY)) {
            copyTradePointId();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void renderProsperity(GuiGraphics graphics, TradePointEconomyHelper.TradePointSnapshot snapshot) {
        int level = Math.max(0, Math.min(5, snapshot.prosperityLevel()));
        for (int i = 0; i <= 5; i++) {
            int x = TOP_X + 38 + i * 115;
            int y = TOP_Y + 14;
            blitProsperityIcon(graphics, i, x, y, PROSPERITY_ICON_SIZE, i <= level);
            Component levelName = Component.translatable("screen.cargoverse.trade_point.prosperity.level." + i);
            drawCentered(graphics, levelName, x + PROSPERITY_ICON_SIZE / 2, y + 60, i <= level ? 0xFFEBD8B5 : 0xFF5D5147);
        }

        int barX = TOP_X + 125;
        int barY = TOP_Y + 90;
        int barW = 510;
        int barH = 14;
        double required = snapshot.nextProsperityExperience();
        double progress = required <= 0.0D || required == Integer.MAX_VALUE ? 1.0D : Math.max(0.0D, Math.min(1.0D, snapshot.prosperityExperience() / required));
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.prosperity.level_label", level), TOP_X + 24, barY + 2, 0xFFE6D65A, false);
        graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF9FB7D9);
        graphics.fill(barX, barY, barX + (int) Math.round(barW * progress), barY + barH, 0xFF4E91F2);
        graphics.drawString(this.font, prosperityXpText(snapshot), barX + barW + 10, barY + 2, 0xFFEFEFEF, false);
    }

    private void renderSupply(GuiGraphics graphics, TradePointEconomyHelper.TradePointSnapshot snapshot) {
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.supply"), SUPPLY_X + 14, SUPPLY_Y + 12, 0xFFEBD8B5, false);
        List<TradePointEconomyHelper.SupplyEntry> entries = snapshot.supplyEntries();
        if (entries.isEmpty()) {
            graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.supply.empty").withStyle(ChatFormatting.GRAY), SUPPLY_X + 16, SUPPLY_Y + 50, 0xFFA0A0A0, false);
            return;
        }
        int rowY = SUPPLY_Y + 36;
        for (int i = 0; i < Math.min(8, entries.size()); i++) {
            TradePointEconomyHelper.SupplyEntry entry = entries.get(i);
            int y = rowY + i * 25;
            blitCargoIcon(graphics, entry.cargoType(), SUPPLY_X + 16, y - 5, CARGO_ICON_SIZE);
            graphics.drawString(this.font, trim(Component.translatable(CargoType.translationKey(entry.cargoType())), 94), SUPPLY_X + 48, y + 2, 0xFFEFEFEF, false);
            drawSupplyBar(graphics, SUPPLY_X + 148, y + 4, 128, 7, entry.supply());
            graphics.drawString(this.font, Component.literal(percent(entry.supply())), SUPPLY_X + 288, y + 1, 0xFFEFEFEF, false);
        }
    }

    private void renderInfo(GuiGraphics graphics, TradePointEconomyHelper.TradePointSnapshot snapshot) {
        drawCentered(graphics, Component.translatable("screen.cargoverse.trade_point.name"), INFO_X + INFO_W / 2, INFO_Y + 18, 0xFFEBD8B5);
        drawCentered(graphics, trim(Component.literal(snapshot.displayName()), INFO_W - 28), INFO_X + INFO_W / 2, INFO_Y + 42, 0xFFFFFFFF);

        int activityBoxX = INFO_X + 42;
        int activityBoxY = INFO_Y + 76;
        graphics.fill(activityBoxX, activityBoxY, activityBoxX + 106, activityBoxY + 52, 0xFF2A2A2A);
        drawCentered(graphics, Component.literal(percent(snapshot.activity())), INFO_X + INFO_W / 2, activityBoxY + 15, 0xFFFFFFFF);
        drawCentered(graphics, Component.translatable("screen.cargoverse.trade_point.activity"), INFO_X + INFO_W / 2, activityBoxY + 62, 0xFFEFEFEF);

        int y = INFO_Y + 164;
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.info.supply_bonus", percent(snapshot.overallSupply())), INFO_X + 16, y, 0xFFEFEFEF, false);
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.info.restock_time", formatTicks(Math.round(snapshot.initialRestockTime() * snapshot.restockTimeModifier()))), INFO_X + 16, y + 16, 0xFFEFEFEF, false);
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.info.display_count", snapshot.displayCount()), INFO_X + 16, y + 32, 0xFFEFEFEF, false);
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.info.next_day", formatTicks(snapshot.ticksToNextDay())), INFO_X + 16, y + 66, 0xFFEFEFEF, false);
    }

    private void renderSensitivity(GuiGraphics graphics, TradePointEconomyHelper.TradePointSnapshot snapshot) {
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.high_sensitivity"), SENSITIVITY_X + 14, SENSITIVITY_Y + 18, 0xFFEBD8B5, false);
        drawCargoTypeGrid(graphics, snapshot.highSensitivityCargoTypes(), SENSITIVITY_X + 16, SENSITIVITY_Y + 42);
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.low_sensitivity"), SENSITIVITY_X + 14, SENSITIVITY_Y + 132, 0xFFEBD8B5, false);
        drawCargoTypeGrid(graphics, snapshot.lowSensitivityCargoTypes(), SENSITIVITY_X + 16, SENSITIVITY_Y + 156);
    }

    private void renderFooter(GuiGraphics graphics) {
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.tradePointId"), SUPPLY_X + 8, INFO_Y + INFO_H + 16, 0xFFEBD8B5, false);
        graphics.drawString(this.font, Component.literal(this.menu.getTradePointId()), SUPPLY_X + 92, INFO_Y + INFO_H + 16, 0xFFFFFFFF, false);
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.definition_id"), INFO_X + 260, INFO_Y + INFO_H + 16, 0xFFEBD8B5, false);
        graphics.drawString(this.font, trim(Component.literal(this.menu.getTradePointDefinitionId()), 168), INFO_X + 374, INFO_Y + INFO_H + 16, 0xFFFFFFFF, false);

        if (this.menu.isAdminMode()) {
            graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.definition_id"), 220, ADMIN_Y + 5, 0xFFEBD8B5, false);
        } else {
            graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.read_only").withStyle(ChatFormatting.GRAY), 220, ADMIN_Y + 5, 0xFFA0A0A0, false);
        }
        if (!this.feedback.getString().isBlank()) {
            graphics.drawString(this.font, this.feedback, 650, ADMIN_Y + 5, 0xFF87D37C, false);
        }
    }

    private void drawSupplyBar(GuiGraphics graphics, int x, int y, int width, int height, double value) {
        double clamped = Math.max(0.0D, Math.min(1.0D, value));
        graphics.fill(x, y, x + width, y + height, 0xFF1E1E1E);
        graphics.fill(x, y, x + (int) Math.round(width * clamped), y + height, 0xFFD7AA4D);
    }

    private void drawCargoTypeGrid(GuiGraphics graphics, List<String> cargoTypes, int x, int y) {
        for (int i = 0; i < Math.min(12, cargoTypes.size()); i++) {
            int col = i % 4;
            int row = i / 4;
            blitCargoIcon(graphics, cargoTypes.get(i), x + col * 36, y + row * 36, SENSITIVITY_ICON_SIZE);
        }
    }

    private void blitCargoIcon(GuiGraphics graphics, String cargoType, int x, int y, int size) {
        String id = CargoType.normalize(cargoType).toLowerCase(Locale.ROOT);
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/cargo_type/" + id + ".png");
        int[] source = cargoIconSourceSize(id);
        graphics.blit(texture, x, y, size, size, 0.0F, 0.0F, source[0], source[1], source[0], source[1]);
    }

    private void blitProsperityIcon(GuiGraphics graphics, int level, int x, int y, int size, boolean active) {
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/prosperity/level_" + level + ".png");
        if (!active) {
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.22F);
        }
        graphics.blit(texture, x, y, size, size, 0.0F, 0.0F, PROSPERITY_SOURCE_W[level], PROSPERITY_SOURCE_H[level], PROSPERITY_SOURCE_W[level], PROSPERITY_SOURCE_H[level]);
        if (!active) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private int[] cargoIconSourceSize(String cargoType) {
        return switch (cargoType) {
            case "agriculture" -> new int[]{53, 57};
            case "chemical" -> new int[]{53, 62};
            case "component" -> new int[]{53, 58};
            case "construction" -> new int[]{53, 58};
            case "data" -> new int[]{51, 61};
            case "electronics" -> new int[]{51, 60};
            case "experimental" -> new int[]{51, 63};
            case "fuel_resource" -> new int[]{51, 58};
            case "livestock" -> new int[]{51, 56};
            case "luxury" -> new int[]{51, 61};
            case "machinery" -> new int[]{54, 61};
            case "medical" -> new int[]{52, 62};
            case "ore" -> new int[]{51, 56};
            case "research_sample" -> new int[]{52, 61};
            case "security" -> new int[]{52, 62};
            case "stone" -> new int[]{53, 59};
            case "structural_module" -> new int[]{51, 62};
            case "supplies" -> new int[]{51, 60};
            case "textile" -> new int[]{51, 55};
            case "wood" -> new int[]{52, 59};
            default -> new int[]{51, 50};
        };
    }

    private void save() {
        if (this.definitionIdBox == null) {
            return;
        }
        PacketDistributor.sendToServer(new UpdateTradePointTerminalConfigPacket(
            this.menu.getBlockPos(),
            this.definitionIdBox.getValue()
        ));
        this.feedback = Component.translatable("screen.cargoverse.trade_point.saved");
    }

    private boolean isOverTradePointId(double mouseX, double mouseY) {
        int x = this.leftPos + SUPPLY_X + 92;
        int y = this.topPos + INFO_Y + INFO_H + 16;
        int w = this.font.width(this.menu.getTradePointId());
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + this.font.lineHeight;
    }

    private void copyTradePointId() {
        String tradePointId = this.menu.getTradePointId();
        if (tradePointId == null || tradePointId.isBlank() || this.minecraft == null) {
            return;
        }
        this.minecraft.keyboardHandler.setClipboard(tradePointId);
        this.feedback = Component.translatable("screen.cargoverse.trade_point.copied");
    }

    private void drawCentered(GuiGraphics graphics, Component text, int centerX, int y, int color) {
        graphics.drawString(this.font, text, centerX - this.font.width(text) / 2, y, color, false);
    }

    private Component trim(Component component, int maxWidth) {
        return Component.literal(this.font.plainSubstrByWidth(component.getString(), maxWidth));
    }

    private Component prosperityXpText(TradePointEconomyHelper.TradePointSnapshot snapshot) {
        if (snapshot.nextProsperityExperience() == Integer.MAX_VALUE) {
            return Component.translatable("screen.cargoverse.trade_point.prosperity.max");
        }
        return Component.literal((int) Math.floor(snapshot.prosperityExperience()) + "/" + snapshot.nextProsperityExperience() + " XP");
    }

    private static String percent(double value) {
        return Math.round(Math.max(0.0D, Math.min(1.0D, value)) * 100.0D) + "%";
    }

    private static String formatTicks(long ticks) {
        long safeTicks = Math.max(0L, ticks);
        long seconds = safeTicks / 20L;
        long minutes = seconds / 60L;
        long remainingSeconds = seconds % 60L;
        return String.format(Locale.ROOT, "%02d:%02d", minutes, remainingSeconds);
    }
}

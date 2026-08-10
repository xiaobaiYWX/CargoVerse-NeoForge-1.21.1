package cn.or15.cargoverse.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import cn.or15.cargoverse.client.ClientTerminalClock;
import cn.or15.cargoverse.client.gui.SegmentedTextureProgressBar;
import cn.or15.cargoverse.client.gui.SolidProgressBar;
import cn.or15.cargoverse.menu.TradePointTerminalMenu;
import cn.or15.cargoverse.network.RequestTradePointStateSyncPacket;
import cn.or15.cargoverse.network.UpdateTradePointTerminalConfigPacket;
import cn.or15.cargoverse.trade.CargoType;
import cn.or15.cargoverse.trade.TradePointEconomyHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Locale;

public class TradePointTerminalScreen extends AbstractContainerScreen<TradePointTerminalMenu> {
    private static final int WIDTH = 620;
    private static final int HEIGHT = 350;
    private static final int PANEL_INSET = 6;
    private static final int TOP_X = 8;
    private static final int TOP_Y = 14;
    private static final int TOP_W = 604;
    private static final int TOP_H = 98;
    private static final int SUPPLY_X = 8;
    private static final int SUPPLY_Y = 120;
    private static final int SUPPLY_W = 300;
    private static final int SUPPLY_H = 190;
    private static final int INFO_X = 316;
    private static final int INFO_Y = 120;
    private static final int INFO_W = 158;
    private static final int INFO_H = 190;
    private static final int SENSITIVITY_X = 482;
    private static final int SENSITIVITY_Y = 120;
    private static final int SENSITIVITY_W = 130;
    private static final int SENSITIVITY_H = 190;
    private static final int FOOTER_Y = 320;
    private static final int INPUT_W = 154;
    private static final int INPUT_H = 18;
    private static final int PROSPERITY_ICON_SIZE = 42;
    private static final int CARGO_ICON_SIZE = 20;
    private static final int OUTPUT_RESOURCE_ICON_SIZE = 20;
    private static final int[] PROSPERITY_SOURCE_W = {99, 112, 157, 153, 155, 178};
    private static final int[] PROSPERITY_SOURCE_H = {81, 101, 109, 126, 150, 173};
    private static final ResourceLocation SUPPLY_BOX = ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/trade_point/supply_box.png");
    private static final SegmentedTextureProgressBar SUPPLY_PROGRESS_BAR = new SegmentedTextureProgressBar(
        SUPPLY_BOX,
        10,
        18,
        18,
        17,
        36,
        30,
        0.24F
    );
    private static final SolidProgressBar OUTPUT_PROGRESS_BAR = new SolidProgressBar(
        93,
        11,
        0xFF2A160B,
        0xFFD19A45,
        0xFF8C5A2F
    );

    private EditBox definitionIdBox;
    private Component feedback = Component.empty();
    private final ClientTerminalClock clock = new ClientTerminalClock();
    private TradePointEconomyHelper.TradePointSnapshot liveSnapshot;
    private long syncedTicksToNextDay;
    private int stateSyncTicks;

    public TradePointTerminalScreen(TradePointTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        CargoVerseGuiScaleGuard.acquire(WIDTH, HEIGHT);
        this.imageWidth = WIDTH;
        this.imageHeight = HEIGHT;
        this.inventoryLabelY = 10000;
        this.titleLabelY = 10000;
        this.liveSnapshot = menu.getSnapshot();
        this.syncedTicksToNextDay = Math.max(0L, this.liveSnapshot.ticksToNextDay());
    }

    @Override
    public void removed() {
        super.removed();
        CargoVerseGuiScaleGuard.release();
    }

    @Override
    protected void init() {
        super.init();
        if (!this.menu.isAdminMode()) {
            return;
        }
        this.definitionIdBox = new EditBox(this.font, this.leftPos + 374, this.topPos + FOOTER_Y - 4, INPUT_W, INPUT_H, Component.translatable("screen.cargoverse.trade_point.definition_id"));
        this.definitionIdBox.setMaxLength(256);
        this.definitionIdBox.setHint(Component.translatable("screen.cargoverse.trade_point.definition_id"));
        this.definitionIdBox.setValue("");
        this.addRenderableWidget(this.definitionIdBox);

        this.addRenderableWidget(Button.builder(Component.translatable("screen.cargoverse.trade_point.save"), button -> save())
            .bounds(this.leftPos + 536, this.topPos + FOOTER_Y - 5, 64, 20)
            .build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.stateSyncTicks > 0) {
            this.stateSyncTicks--;
        }
        if (this.stateSyncTicks <= 0) {
            requestStateSync();
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        UiSkin.drawCargoVersePanel(graphics, this.leftPos + TOP_X, this.topPos + TOP_Y, TOP_W, TOP_H);
        UiSkin.drawCargoVersePanel(graphics, this.leftPos + SUPPLY_X, this.topPos + SUPPLY_Y, SUPPLY_W, SUPPLY_H);
        UiSkin.drawCargoVersePanel(graphics, this.leftPos + INFO_X, this.topPos + INFO_Y, INFO_W, INFO_H);
        UiSkin.drawCargoVersePanel(graphics, this.leftPos + SENSITIVITY_X, this.topPos + SENSITIVITY_Y, SENSITIVITY_W, SENSITIVITY_H);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        TradePointEconomyHelper.TradePointSnapshot snapshot = this.liveSnapshot;
        renderProsperity(graphics, snapshot);
        renderSupply(graphics, snapshot);
        renderInfo(graphics, snapshot);
        renderOutputResources(graphics, snapshot);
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
            int x = TOP_X + 34 + i * 92;
            int y = TOP_Y + 10;
            blitProsperityIcon(graphics, i, x, y, PROSPERITY_ICON_SIZE, i <= level);
            Component levelName = Component.translatable("screen.cargoverse.trade_point.prosperity.level." + i);
            drawCentered(graphics, trim(levelName, 82), x + PROSPERITY_ICON_SIZE / 2, y + 48, i <= level ? 0xFFEBD8B5 : 0xFF5D5147);
        }

        int barX = TOP_X + 112;
        int barY = TOP_Y + 78;
        int barW = 380;
        int barH = 12;
        double required = snapshot.nextProsperityExperience();
        double progress = required <= 0.0D || required == Integer.MAX_VALUE ? 1.0D : Math.max(0.0D, Math.min(1.0D, snapshot.prosperityExperience() / required));
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.prosperity.level_label", level), TOP_X + 18, barY + 2, 0xFFE6D65A, false);
        graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF9FB7D9);
        graphics.fill(barX, barY, barX + (int) Math.round(barW * progress), barY + barH, 0xFF4E91F2);
        graphics.drawString(this.font, prosperityXpText(snapshot), barX + barW + 8, barY + 2, 0xFFEFEFEF, false);
    }

    private void renderSupply(GuiGraphics graphics, TradePointEconomyHelper.TradePointSnapshot snapshot) {
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.supply"), SUPPLY_X + PANEL_INSET, SUPPLY_Y + PANEL_INSET, 0xFFEBD8B5, false);
        List<TradePointEconomyHelper.SupplyEntry> entries = snapshot.supplyEntries();
        if (entries.isEmpty()) {
            graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.supply.empty").withStyle(ChatFormatting.GRAY), SUPPLY_X + PANEL_INSET, SUPPLY_Y + 42, 0xFFA0A0A0, false);
            return;
        }
        int rowY = SUPPLY_Y + 30;
        for (int i = 0; i < Math.min(8, entries.size()); i++) {
            TradePointEconomyHelper.SupplyEntry entry = entries.get(i);
            int y = rowY + i * 19;
            blitCargoIcon(graphics, entry.cargoType(), SUPPLY_X + PANEL_INSET, y - 4, CARGO_ICON_SIZE);
            graphics.drawString(this.font, trim(Component.translatable(CargoType.translationKey(entry.cargoType())), 82), SUPPLY_X + 31, y + 1, 0xFFEFEFEF, false);
            SUPPLY_PROGRESS_BAR.render(graphics, SUPPLY_X + 75, y - 2, entry.supply(), entry.maxSupply());
            graphics.drawString(this.font, Component.literal(String.format(java.util.Locale.ROOT, "%.0f/%.0f", entry.supply(), entry.maxSupply())), SUPPLY_X + 248, y + 3, 0xFFEFEFEF, false);
        }
    }

    private void renderInfo(GuiGraphics graphics, TradePointEconomyHelper.TradePointSnapshot snapshot) {
        drawCentered(graphics, trim(Component.literal(snapshot.displayName()), INFO_W - PANEL_INSET * 2), INFO_X + INFO_W / 2, INFO_Y + 18, 0xFFFFFFFF);

        int activityBoxX = INFO_X + 34;
        int activityBoxY = INFO_Y + 48;
        graphics.fill(activityBoxX, activityBoxY - 9, activityBoxX + 90, activityBoxY + 28, 0xFF2A160B);
        drawCenteredScaled(graphics, Component.literal(percent(snapshot.activity())), INFO_X + INFO_W / 2, activityBoxY + 2, 2.0F, 0xFFFFFFFF);
        drawCentered(graphics, Component.translatable("screen.cargoverse.trade_point.activity"), INFO_X + INFO_W / 2, activityBoxY + 34, 0xFFEFEFEF);

        int y = INFO_Y + 106;
        int x = INFO_X + PANEL_INSET;
        graphics.drawString(this.font, trim(Component.translatable("screen.cargoverse.trade_point.info.recent_trades", snapshot.recentTradeCount()), INFO_W - PANEL_INSET * 2), x, y, 0xFFEFEFEF, false);
        graphics.drawString(this.font, trim(Component.translatable("screen.cargoverse.trade_point.info.restock_time", formatTicks(snapshot.ticksPerDay())), INFO_W - PANEL_INSET * 2), x, y + 14, 0xFFEFEFEF, false);
        graphics.drawString(this.font, trim(Component.translatable("screen.cargoverse.trade_point.info.display_count", snapshot.displayCount()), INFO_W - PANEL_INSET * 2), x, y + 28, 0xFFEFEFEF, false);
        graphics.drawString(this.font, trim(Component.translatable("screen.cargoverse.trade_point.info.next_day", formatTicks(this.clock.remainingTicks(this.syncedTicksToNextDay))), INFO_W - PANEL_INSET * 2), x, y + 42, 0xFFEFEFEF, false);
    }

    private void renderOutputResources(GuiGraphics graphics, TradePointEconomyHelper.TradePointSnapshot snapshot) {
        graphics.drawString(this.font, trim(Component.translatable("screen.cargoverse.trade_point.output_resources"), SENSITIVITY_W - PANEL_INSET * 2), SENSITIVITY_X + PANEL_INSET, SENSITIVITY_Y + PANEL_INSET, 0xFFEBD8B5, false);
        List<TradePointEconomyHelper.SupplyEntry> outputResources = snapshot.outputCargoUnitsEntries();
        if (outputResources.isEmpty()) {
            graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.output_resources.empty").withStyle(ChatFormatting.GRAY), SENSITIVITY_X + PANEL_INSET, SENSITIVITY_Y + 42, 0xFFA0A0A0, false);
            return;
        }
        int rowY = SENSITIVITY_Y + 27;
        for (int i = 0; i < Math.min(6, outputResources.size()); i++) {
            TradePointEconomyHelper.SupplyEntry entry = outputResources.get(i);
            int y = rowY + i * 27;
            blitCargoIcon(graphics, entry.cargoType(), SENSITIVITY_X + PANEL_INSET, y - 5, OUTPUT_RESOURCE_ICON_SIZE);
            Component amount = Component.literal(String.format(
                Locale.ROOT,
                "%.0f/%.0f",
                entry.supply(),
                entry.maxSupply()
            ));
            OUTPUT_PROGRESS_BAR.render(
                graphics,
                this.font,
                SENSITIVITY_X + 31,
                y,
                entry.supply(),
                entry.maxSupply(),
                amount
            );
        }
    }

    private void renderFooter(GuiGraphics graphics) {
        graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.tradePointId"), SUPPLY_X + PANEL_INSET, FOOTER_Y, 0xFFEBD8B5, false);
        graphics.drawString(this.font, trim(Component.literal(this.menu.getTradePointId()), 180), SUPPLY_X + 86, FOOTER_Y, 0xFFFFFFFF, false);

        if (!this.menu.isAdminMode()) {
            graphics.drawString(this.font, Component.translatable("screen.cargoverse.trade_point.read_only").withStyle(ChatFormatting.GRAY), 374, FOOTER_Y, 0xFFA0A0A0, false);
        }
        if (!this.feedback.getString().isBlank()) {
            Component trimmed = trim(this.feedback, 72);
            graphics.drawString(this.font, trimmed, 602 - this.font.width(trimmed), FOOTER_Y - 14, 0xFF87D37C, false);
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
        int x = this.leftPos + SUPPLY_X + 86;
        int y = this.topPos + FOOTER_Y;
        int w = Math.min(180, this.font.width(this.menu.getTradePointId()));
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

    public static void handleStateSync(BlockPos pos, TradePointEconomyHelper.TradePointSnapshot snapshot) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof TradePointTerminalScreen screen && screen.menu.getBlockPos().equals(pos)) {
            screen.applyStateSync(snapshot);
        }
    }

    private void requestStateSync() {
        this.stateSyncTicks = 60;
        PacketDistributor.sendToServer(new RequestTradePointStateSyncPacket(this.menu.getBlockPos()));
    }

    private void applyStateSync(TradePointEconomyHelper.TradePointSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        this.liveSnapshot = snapshot;
        this.syncedTicksToNextDay = Math.max(0L, snapshot.ticksToNextDay());
        this.clock.sync();
    }

    private void drawCentered(GuiGraphics graphics, Component text, int centerX, int y, int color) {
        graphics.drawString(this.font, text, centerX - this.font.width(text) / 2, y, color, false);
    }

    private void drawCenteredScaled(GuiGraphics graphics, Component text, int centerX, int y, float scale, int color) {
        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, 1.0F);
        int scaledX = Math.round((centerX - this.font.width(text) * scale / 2.0F) / scale);
        int scaledY = Math.round(y / scale);
        graphics.drawString(this.font, text, scaledX, scaledY, color, false);
        graphics.pose().popPose();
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
        return ClientTerminalClock.formatTicks(ticks);
    }
}

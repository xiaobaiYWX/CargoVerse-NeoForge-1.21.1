package cn.or15.vstrade.client.screen;

import cn.or15.vstrade.blockentity.AbstractShipSensorBlockEntity;
import cn.or15.vstrade.blockentity.ShipIdentifierBlockEntity;
import cn.or15.vstrade.blockentity.ShipVelocityBlockEntity;
import cn.or15.vstrade.client.preview.ShipSensorRangePreview;
import cn.or15.vstrade.menu.ShipSensorMenu;
import cn.or15.vstrade.network.UpdateShipSensorRadiusPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public class ShipSensorScreen extends AbstractContainerScreen<ShipSensorMenu> {
    private static final int BG_WIDTH = 248;
    private static final int BG_HEIGHT = 236;
    private static final int FIELD_WIDTH = 70;
    private static final int FIELD_HEIGHT = 18;
    private static final ResourceLocation PANEL_TEXTURE = ResourceLocation.fromNamespaceAndPath("vs_trade", "textures/gui/ship_sensor_panel.png");
    private static final ResourceLocation INSET_TEXTURE = ResourceLocation.fromNamespaceAndPath("vs_trade", "textures/gui/ship_sensor_inset.png");
    private EditBox sensorIdBox;
    private EditBox buyTemplateIdBox;
    private EditBox marketIdBox;
    private EditBox radiusBox;
    private EditBox heightBox;
    private Button previewButton;

    public ShipSensorScreen(ShipSensorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = BG_WIDTH;
        this.imageHeight = BG_HEIGHT;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        int left = this.leftPos;
        int top = this.topPos;

        AbstractShipSensorBlockEntity sensor = getSensor();
        String sensorIdText = sensor == null ? "" : sensor.getSensorId();
        String buyTemplateIdText = sensor == null ? "" : sensor.getBuyTemplateId();
        String marketIdText = sensor == null ? "" : sensor.getMarketId();
        String radiusText = sensor == null ? "64" : String.valueOf(sensor.getScanRadius());
        String heightText = sensor == null ? "64" : String.valueOf(sensor.getScanHeight());

        this.sensorIdBox = new EditBox(this.font, left + 58, top + 18, 128, FIELD_HEIGHT, Component.literal("delivery_point_id"));
        this.sensorIdBox.setValue(sensorIdText);
        this.sensorIdBox.setMaxLength(64);
        this.addRenderableWidget(this.sensorIdBox);

        this.buyTemplateIdBox = new EditBox(this.font, left + 94, top + 40, 142, FIELD_HEIGHT, Component.literal("buy_template_id"));
        this.buyTemplateIdBox.setValue(buyTemplateIdText);
        this.buyTemplateIdBox.setMaxLength(128);
        this.addRenderableWidget(this.buyTemplateIdBox);

        this.marketIdBox = new EditBox(this.font, left + 70, top + 62, 166, FIELD_HEIGHT, Component.literal("market_id"));
        this.marketIdBox.setValue(marketIdText);
        this.marketIdBox.setMaxLength(64);
        this.addRenderableWidget(this.marketIdBox);

        this.radiusBox = new EditBox(this.font, left + 70, top + 84, FIELD_WIDTH, FIELD_HEIGHT, Component.literal("radius"));
        this.radiusBox.setValue(radiusText);
        this.radiusBox.setFilter(this::isNumeric);
        this.addRenderableWidget(this.radiusBox);

        this.heightBox = new EditBox(this.font, left + 166, top + 84, FIELD_WIDTH, FIELD_HEIGHT, Component.literal("height"));
        this.heightBox.setValue(heightText);
        this.heightBox.setFilter(this::isNumeric);
        this.addRenderableWidget(this.heightBox);

        this.addRenderableWidget(Button.builder(Component.literal("Apply"), button -> applySettings())
            .pos(left + 192, top + 18).size(44, 20).build());

        this.previewButton = this.addRenderableWidget(Button.builder(previewButtonLabel(), button -> togglePreview())
            .pos(left + 188, top + 178).size(48, 20).build());
    }

    private void applySettings() {
        AbstractShipSensorBlockEntity sensor = getSensor();
        if (sensor == null) {
            return;
        }

        int radius = parseBox(this.radiusBox, sensor.getScanRadius());
        int height = parseBox(this.heightBox, sensor.getScanHeight());
        String sensorId = parseSensorId(this.sensorIdBox, sensor.getSensorId());
        String buyTemplateId = parseTemplateId(this.buyTemplateIdBox, sensor.getBuyTemplateId());
        String marketId = parseMarketId(this.marketIdBox, sensor.getMarketId());
        this.sensorIdBox.setValue(sensorId);
        this.buyTemplateIdBox.setValue(buyTemplateId);
        this.marketIdBox.setValue(marketId);
        this.radiusBox.setValue(String.valueOf(radius));
        this.heightBox.setValue(String.valueOf(height));
        PacketDistributor.sendToServer(new UpdateShipSensorRadiusPacket(this.menu.getBlockPos(), sensorId, buyTemplateId, marketId, radius, height));
        updatePreview(radius, height);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        UiSkin.drawPanel(graphics, PANEL_TEXTURE, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
        UiSkin.drawInset(graphics, INSET_TEXTURE, this.leftPos + 8, this.topPos + 48, this.imageWidth - 16, this.imageHeight - 56);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (this.sensorIdBox != null) this.sensorIdBox.render(graphics, mouseX, mouseY, partialTick);
        if (this.buyTemplateIdBox != null) this.buyTemplateIdBox.render(graphics, mouseX, mouseY, partialTick);
        if (this.radiusBox != null) this.radiusBox.render(graphics, mouseX, mouseY, partialTick);
        if (this.heightBox != null) this.heightBox.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, 10, 6, 0xFFFFFF, false);
        AbstractShipSensorBlockEntity sensor = getSensor();
        if (sensor == null) {
            graphics.drawString(this.font, "No sensor data", 10, 56, 0xFF7777, false);
            return;
        }

        graphics.drawString(this.font, "检测点ID", 12, 24, 0xC8D6F0, false);
        graphics.drawString(this.font, "收购模板ID", 12, 46, 0xC8D6F0, false);
        graphics.drawString(this.font, "市场ID", 12, 68, 0xC8D6F0, false);
        graphics.drawString(this.font, "范围", 12, 88, 0xC8D6F0, false);
        graphics.drawString(this.font, "高度", 146, 88, 0xC8D6F0, false);
        graphics.drawString(this.font, "Preview", 156, 188, 0xC8D6F0, false);
        graphics.drawString(this.font, trim("Ships: " + sensor.getShipCount()), 10, 112, 0xC8D6F0, false);
        String primaryLabel = primaryLabel(sensor.getPrimaryData(), sensor.getPrimaryShipId());
        graphics.drawString(this.font, trim("Primary: " + primaryLabel), 10, 124, 0xC8D6F0, false);

        int y = 138;
        CompoundTag primary = sensor.getPrimaryData();
        if (!primary.isEmpty()) {
            y = drawPrimary(graphics, sensor, primary, y);
            y += 4;
        }

        List<CompoundTag> candidates = sensor.getCandidates();
        int max = Math.min(candidates.size(), 3);
        for (int i = 0; i < max && y < 170; i++) {
            y = drawCandidate(graphics, sensor, candidates.get(i), i, y);
        }
    }

    private int drawPrimary(GuiGraphics graphics, AbstractShipSensorBlockEntity sensor, CompoundTag tag, int y) {
        graphics.drawString(this.font, "Primary", 10, y, 0xFFE38C, false);
        return drawSensorFields(graphics, sensor, tag, y + 10);
    }

    private int drawCandidate(GuiGraphics graphics, AbstractShipSensorBlockEntity sensor, CompoundTag tag, int index, int y) {
        graphics.drawString(this.font, "#" + (index + 1), 10, y, 0xA9B7C6, false);
        return drawSensorFields(graphics, sensor, tag, y + 10);
    }

    private int drawSensorFields(GuiGraphics graphics, AbstractShipSensorBlockEntity sensor, CompoundTag tag, int y) {
        if (sensor instanceof ShipIdentifierBlockEntity) {
            graphics.drawString(this.font, trim(formatShipLabel(tag)), 22, y, 0xFFFFFF, false);
            graphics.drawString(this.font, trim("Pos: " + formatVec3(tag, "Pos")), 22, y + 10, 0xC8D6F0, false);
            graphics.drawString(this.font, "D: " + format(tag.getDouble("Distance")), 22, y + 20, 0xC8D6F0, false);
            return y + 32;
        }

        if (sensor instanceof ShipVelocityBlockEntity) {
            graphics.drawString(this.font, trim(formatShipLabel(tag)), 22, y, 0xFFFFFF, false);
            graphics.drawString(this.font, trim("Vel: " + formatVec3(tag, "Vel")), 22, y + 10, 0xC8D6F0, false);
            graphics.drawString(this.font, trim("Rot: " + formatQuat(tag)), 22, y + 20, 0xC8D6F0, false);
            graphics.drawString(this.font, "D: " + format(tag.getDouble("Distance")), 22, y + 30, 0xC8D6F0, false);
            return y + 42;
        }

        graphics.drawString(this.font, trim(tag.toString()), 22, y, 0xFFFFFF, false);
        return y + 12;
    }

    private AbstractShipSensorBlockEntity getSensor() {
        if (this.minecraft == null || this.minecraft.level == null) {
            return null;
        }
        BlockEntity blockEntity = this.minecraft.level.getBlockEntity(this.menu.getBlockPos());
        return blockEntity instanceof AbstractShipSensorBlockEntity sensor ? sensor : null;
    }

    private String formatVec3(CompoundTag tag, String prefix) {
        return format(tag.getDouble(prefix + "X")) + ", " + format(tag.getDouble(prefix + "Y")) + ", " + format(tag.getDouble(prefix + "Z"));
    }

    private String formatQuat(CompoundTag tag) {
        return format(tag.getDouble("RotX")) + ", " + format(tag.getDouble("RotY")) + ", " + format(tag.getDouble("RotZ")) + ", " + format(tag.getDouble("RotW"));
    }

    private String formatShipLabel(CompoundTag tag) {
        String name = tag.getString("ShipName");
        if (name == null || name.isBlank()) {
            name = "<unnamed>";
        }
        return name + " [ID " + tag.getLong("ShipId") + "]";
    }

    private String primaryLabel(CompoundTag tag, long fallbackId) {
        if (tag != null && !tag.isEmpty()) {
            return formatShipLabel(tag);
        }
        if (fallbackId >= 0L) {
            return "ID " + fallbackId;
        }
        return "None";
    }

    private String format(double value) {
        return String.format("%.2f", value);
    }

    private boolean isNumeric(String text) {
        return text.isEmpty() || text.matches("\\d{0,3}");
    }

    private String parseSensorId(EditBox box, String fallback) {
        if (box == null) {
            return fallback == null ? "" : fallback;
        }

        String value = box.getValue();
        if (value == null) {
            return fallback == null ? "" : fallback;
        }

        value = value.trim();
        if (value.length() > 64) {
            value = value.substring(0, 64);
        }
        return value;
    }

    private String parseTemplateId(EditBox box, String fallback) {
        if (box == null) {
            return fallback == null ? "" : fallback;
        }

        String value = box.getValue();
        if (value == null) {
            return fallback == null ? "" : fallback;
        }

        value = value.trim();
        if (value.length() > 128) {
            value = value.substring(0, 128);
        }
        return value;
    }

    private String parseMarketId(EditBox box, String fallback) {
        if (box == null) {
            return fallback == null ? "" : fallback;
        }

        String value = box.getValue();
        if (value == null) {
            return fallback == null ? "" : fallback;
        }

        value = value.trim();
        if (value.length() > 64) {
            value = value.substring(0, 64);
        }
        return value;
    }

    private int parseBox(EditBox box, int fallback) {
        if (box == null) {
            return fallback;
        }
        try {
            int value = Integer.parseInt(box.getValue());
            return Math.max(1, Math.min(64, value));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private String trim(String text) {
        return this.font.width(text) <= 212 ? text : this.font.plainSubstrByWidth(text, 212);
    }

    private void togglePreview() {
        AbstractShipSensorBlockEntity sensor = getSensor();
        if (sensor == null || this.minecraft == null || this.minecraft.level == null) {
            return;
        }

        if (ShipSensorRangePreview.isActive(this.minecraft.level, this.menu.getBlockPos())) {
            ShipSensorRangePreview.clear();
        } else {
            int radius = parseBox(this.radiusBox, sensor.getScanRadius());
            int height = parseBox(this.heightBox, sensor.getScanHeight());
            ShipSensorRangePreview.show(this.minecraft.level, this.menu.getBlockPos(), radius, height);
        }
        refreshPreviewButton();
    }

    private void updatePreview(int radius, int height) {
        if (this.minecraft == null || this.minecraft.level == null) {
            return;
        }
        if (ShipSensorRangePreview.isActive(this.minecraft.level, this.menu.getBlockPos())) {
            ShipSensorRangePreview.show(this.minecraft.level, this.menu.getBlockPos(), radius, height);
            refreshPreviewButton();
        }
    }

    private void refreshPreviewButton() {
        if (this.previewButton != null) {
            this.previewButton.setMessage(previewButtonLabel());
        }
    }

    private Component previewButtonLabel() {
        boolean enabled = this.minecraft != null
            && this.minecraft.level != null
            && ShipSensorRangePreview.isActive(this.minecraft.level, this.menu.getBlockPos());
        return Component.literal(enabled ? "On" : "Off");
    }
}


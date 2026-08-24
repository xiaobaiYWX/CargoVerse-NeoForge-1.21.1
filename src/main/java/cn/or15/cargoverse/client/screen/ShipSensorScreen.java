package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.blockentity.AbstractShipSensorBlockEntity;
import cn.or15.cargoverse.blockentity.ShipIdentifierBlockEntity;
import cn.or15.cargoverse.blockentity.ShipVelocityBlockEntity;
import cn.or15.cargoverse.client.preview.ShipSensorRangePreview;
import cn.or15.cargoverse.menu.ShipSensorMenu;
import cn.or15.cargoverse.network.UpdateShipSensorRadiusPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public class ShipSensorScreen extends AbstractContainerScreen<ShipSensorMenu> {
    private static final int BG_WIDTH = 165;
    private static final int BG_HEIGHT = 157;
    private static final String LANG = "screen.cargoverse.ship_sensor.";
    private static final int FIELD_WIDTH = 43;
    private static final int FIELD_HEIGHT = 16;
    private EditBox sensorIdBox;
    private EditBox tradePointIdBox;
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
        String tradePointIdText = sensor == null ? "" : sensor.getTradePointId();
        String radiusText = sensor == null ? "64" : String.valueOf(sensor.getScanRadius());
        String heightText = sensor == null ? "64" : String.valueOf(sensor.getScanHeight());

        this.sensorIdBox = new EditBox(this.font, left + 41, top + 12, 84, FIELD_HEIGHT, tr("narration.delivery_point_id"));
        this.sensorIdBox.setMaxLength(64);
        this.sensorIdBox.setValue(sensorIdText);
        this.addRenderableWidget(this.sensorIdBox);

        this.tradePointIdBox = new EditBox(this.font, left + 47, top + 27, 111, FIELD_HEIGHT, tr("narration.tradePointId"));
        this.tradePointIdBox.setMaxLength(64);
        this.tradePointIdBox.setValue(tradePointIdText);
        this.addRenderableWidget(this.tradePointIdBox);

        this.radiusBox = new EditBox(this.font, left + 47, top + 43, FIELD_WIDTH, FIELD_HEIGHT, tr("narration.radius"));
        this.radiusBox.setValue(radiusText);
        this.radiusBox.setFilter(this::isNumeric);
        this.addRenderableWidget(this.radiusBox);

        this.heightBox = new EditBox(this.font, left + 111, top + 43, FIELD_WIDTH, FIELD_HEIGHT, tr("narration.height"));
        this.heightBox.setValue(heightText);
        this.heightBox.setFilter(this::isNumeric);
        this.addRenderableWidget(this.heightBox);

        this.addRenderableWidget(Button.builder(tr("button.apply"), button -> applySettings())
            .pos(left + 128, top + 12).size(30, 16).build());

        this.previewButton = this.addRenderableWidget(Button.builder(previewButtonLabel(), button -> togglePreview())
            .pos(left + 125, top + 135).size(33, 16).build());
    }

    private void applySettings() {
        AbstractShipSensorBlockEntity sensor = getSensor();
        if (sensor == null) {
            return;
        }

        int radius = parseBox(this.radiusBox, sensor.getScanRadius());
        int height = parseBox(this.heightBox, sensor.getScanHeight());
        String sensorId = parseSensorId(this.sensorIdBox, sensor.getSensorId());
        String tradePointId = parseTradePointId(this.tradePointIdBox, sensor.getTradePointId());
        this.sensorIdBox.setValue(sensorId);
        this.tradePointIdBox.setValue(tradePointId);
        this.radiusBox.setValue(String.valueOf(radius));
        this.heightBox.setValue(String.valueOf(height));
        PacketDistributor.sendToServer(new UpdateShipSensorRadiusPacket(this.menu.getBlockPos(), sensorId, tradePointId, radius, height));
        updatePreview(radius, height);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        UiSkin.drawCargoVersePanel(graphics, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
        UiSkin.drawCargoVersePanel(graphics, this.leftPos + 5, this.topPos + 64, this.imageWidth - 10, this.imageHeight - 69);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        CargoCompactText.draw(graphics, this.font, this.title, 7, 4, 0xFFFFFF, false);
        AbstractShipSensorBlockEntity sensor = getSensor();
        if (sensor == null) {
            CargoCompactText.draw(graphics, this.font, trim(text("message.no_sensor_data")), 7, 68, 0xFF7777, false);
            return;
        }

        CargoCompactText.draw(graphics, this.font, text("label.delivery_point_id"), 8, 18, 0xC8D6F0, false);
        CargoCompactText.draw(graphics, this.font, text("label.tradePointId"), 8, 34, 0xC8D6F0, false);
        CargoCompactText.draw(graphics, this.font, text("label.radius"), 8, 50, 0xC8D6F0, false);
        CargoCompactText.draw(graphics, this.font, text("label.height"), 98, 50, 0xC8D6F0, false);
        CargoCompactText.draw(graphics, this.font, trim(text("label.ships", sensor.getShipCount())), 7, 69, 0xC8D6F0, false);
        String primaryLabel = primaryLabel(sensor.getPrimaryData(), sensor.getPrimaryShipId());
        CargoScrollingText.draw(graphics, this.font, text("label.primary_value", primaryLabel),
            7, 80, 145, 0xC8D6F0, false, this.leftPos, this.topPos);

        int y = 92;
        CompoundTag primary = sensor.getPrimaryData();
        if (!primary.isEmpty()) {
            y = drawPrimary(graphics, sensor, primary, y);
            y += 2;
        }

        List<CompoundTag> candidates = sensor.getCandidates();
        int max = Math.min(candidates.size(), 1);
        for (int i = 0; i < max && y < 130; i++) {
            y = drawCandidate(graphics, sensor, candidates.get(i), i, y);
        }
    }

    private int drawPrimary(GuiGraphics graphics, AbstractShipSensorBlockEntity sensor, CompoundTag tag, int y) {
        CargoCompactText.draw(graphics, this.font, text("label.primary"), 7, y, 0xFFE38C, false);
        return drawSensorFields(graphics, sensor, tag, y + 10);
    }

    private int drawCandidate(GuiGraphics graphics, AbstractShipSensorBlockEntity sensor, CompoundTag tag, int index, int y) {
        CargoScrollingText.draw(graphics, this.font, "#" + (index + 1) + " " + formatShipLabel(tag),
            7, y, 145, 0xA9B7C6, false, this.leftPos, this.topPos);
        return y + 10;
    }

    private int drawSensorFields(GuiGraphics graphics, AbstractShipSensorBlockEntity sensor, CompoundTag tag, int y) {
        if (sensor instanceof ShipIdentifierBlockEntity) {
            CargoScrollingText.draw(graphics, this.font, formatShipLabel(tag),
                22, y, 136, 0xFFFFFF, false, this.leftPos, this.topPos);
            CargoCompactText.draw(graphics, this.font, trim(text("label.position", formatVec3(tag, "Pos"))), 22, y + 10, 0xC8D6F0, false);
            CargoCompactText.draw(graphics, this.font, text("label.distance", format(tag.getDouble("Distance"))), 22, y + 20, 0xC8D6F0, false);
            return y + 32;
        }

        if (sensor instanceof ShipVelocityBlockEntity) {
            CargoScrollingText.draw(graphics, this.font, formatShipLabel(tag),
                22, y, 136, 0xFFFFFF, false, this.leftPos, this.topPos);
            CargoCompactText.draw(graphics, this.font, trim(text("label.velocity", formatVec3(tag, "Vel"))), 22, y + 10, 0xC8D6F0, false);
            CargoCompactText.draw(graphics, this.font, text("label.distance", format(tag.getDouble("Distance"))), 22, y + 20, 0xC8D6F0, false);
            return y + 32;
        }

        CargoCompactText.draw(graphics, this.font, trim(tag.toString()), 22, y, 0xFFFFFF, false);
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

    private String formatShipLabel(CompoundTag tag) {
        String name = tag.getString("ShipName");
        if (name == null || name.isBlank()) {
            name = text("value.unnamed");
        }
        return text("value.ship_label", name, tag.getLong("ShipId"));
    }

    private String primaryLabel(CompoundTag tag, long fallbackId) {
        if (tag != null && !tag.isEmpty()) {
            return formatShipLabel(tag);
        }
        if (fallbackId >= 0L) {
            return text("value.id", fallbackId);
        }
        return text("value.none");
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

    private String parseTradePointId(EditBox box, String fallback) {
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
        return CargoCompactText.trim(this.font, text, 145);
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
        return enabled ? tr("button.on") : tr("button.off");
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable(LANG + key, args);
    }

    private static String text(String key, Object... args) {
        return tr(key, args).getString();
    }
}



package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.blockentity.AbstractShipSensorBlockEntity;
import cn.or15.cargoverse.client.preview.ShipSensorRangePreview;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Owns parsing and lifecycle of the in-world ship sensor range preview. */
final class ShipIdentifierRangePreviewController {
    private static final String LANG = "screen.cargoverse.sell_terminal.";
    private final BlockPos pos;

    ShipIdentifierRangePreviewController(BlockPos pos) { this.pos = pos; }

    void toggle(Minecraft minecraft, AbstractShipSensorBlockEntity sensor,
                EditBox offsetX, EditBox offsetY, EditBox offsetZ,
                EditBox widthX, EditBox widthY, EditBox widthZ) {
        if (minecraft == null || minecraft.level == null || sensor == null) return;
        if (ShipSensorRangePreview.isActive(minecraft.level, this.pos)) ShipSensorRangePreview.clear();
        else show(minecraft, sensor, offsetX, offsetY, offsetZ, widthX, widthY, widthZ);
    }

    void update(Minecraft minecraft, int offsetX, int offsetY, int offsetZ,
                int widthX, int widthY, int widthZ) {
        if (minecraft != null && minecraft.level != null
            && ShipSensorRangePreview.isActive(minecraft.level, this.pos))
            ShipSensorRangePreview.show(minecraft.level, this.pos,
                offsetX, offsetY, offsetZ, widthX, widthY, widthZ);
    }

    Component buttonLabel(Minecraft minecraft) {
        boolean active = minecraft != null && minecraft.level != null
            && ShipSensorRangePreview.isActive(minecraft.level, this.pos);
        return CargoTerminalScreenSupport.tr(LANG, active ? "button.hide" : "button.show");
    }

    private void show(Minecraft minecraft, AbstractShipSensorBlockEntity sensor,
                      EditBox offsetX, EditBox offsetY, EditBox offsetZ,
                      EditBox widthX, EditBox widthY, EditBox widthZ) {
        ShipSensorRangePreview.show(minecraft.level, this.pos,
            CargoTerminalScreenSupport.parseInt(offsetX, sensor.getScanOffsetX(), -64, 64),
            CargoTerminalScreenSupport.parseInt(offsetY, sensor.getScanOffsetY(), -64, 64),
            CargoTerminalScreenSupport.parseInt(offsetZ, sensor.getScanOffsetZ(), -64, 64),
            CargoTerminalScreenSupport.parseInt(widthX, sensor.getScanWidthX(), 1, 64),
            CargoTerminalScreenSupport.parseInt(widthY, sensor.getScanWidthY(), 1, 64),
            CargoTerminalScreenSupport.parseInt(widthZ, sensor.getScanWidthZ(), 1, 64));
    }
}

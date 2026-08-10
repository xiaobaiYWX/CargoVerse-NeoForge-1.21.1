package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.blockentity.CargoSpawnerBlockEntity;
import cn.or15.cargoverse.menu.CargoSpawnerMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Reads the live spawner configuration and validates edited offsets. */
final class CargoSpawnerConfigAccess {
    private final CargoSpawnerMenu menu;

    CargoSpawnerConfigAccess(CargoSpawnerMenu menu) { this.menu = menu; }

    String tradePointId() {
        CargoSpawnerBlockEntity spawner = spawner();
        return CargoTerminalScreenSupport.safe(spawner != null ? spawner.getTradePointId() : this.menu.getTradePointId());
    }
    int offsetX() { CargoSpawnerBlockEntity s = spawner(); return s != null ? s.getSpawnOffsetX() : this.menu.getSpawnOffsetX(); }
    int offsetY() { CargoSpawnerBlockEntity s = spawner(); return s != null ? s.getSpawnOffsetY() : this.menu.getSpawnOffsetY(); }
    int offsetZ() { CargoSpawnerBlockEntity s = spawner(); return s != null ? s.getSpawnOffsetZ() : this.menu.getSpawnOffsetZ(); }
    String cargoDefinitionIds() { CargoSpawnerBlockEntity s = spawner(); return s == null ? "" : CargoTerminalScreenSupport.safe(s.getCargoDefinitionIdsRaw()); }
    int displayCount() { CargoSpawnerBlockEntity s = spawner(); return s != null ? s.getDisplayCount() : this.menu.getDisplayCount(); }
    String weights() { CargoSpawnerBlockEntity s = spawner(); return CargoTerminalScreenSupport.safe(s != null ? s.getWeightsRaw() : this.menu.getWeightsRaw()); }
    int parseOffset(EditBox box, int fallback) { return CargoTerminalScreenSupport.parseInt(box, fallback, -64, 64); }

    private CargoSpawnerBlockEntity spawner() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return null;
        BlockEntity blockEntity = minecraft.level.getBlockEntity(this.menu.getBlockPos());
        return blockEntity instanceof CargoSpawnerBlockEntity spawner ? spawner : null;
    }
}

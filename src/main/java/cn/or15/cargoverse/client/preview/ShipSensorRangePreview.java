package cn.or15.cargoverse.client.preview;

import cn.or15.cargoverse.blockentity.AbstractShipSensorBlockEntity;
import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.blockentity.CargoLocatorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public final class ShipSensorRangePreview {
    private static ActivePreview activePreview;

    private ShipSensorRangePreview() {
    }

    public static void show(Level level, BlockPos pos, int radius, int height) {
        show(level, pos, 0, 0, 0, radius, radius, height);
    }

    public static void show(Level level, BlockPos pos, int offsetX, int offsetY, int offsetZ, int radius, int height) {
        show(level, pos, offsetX, offsetY, offsetZ, radius, radius, height);
    }

    public static void show(Level level, BlockPos pos, int offsetX, int offsetY, int offsetZ, int widthX, int widthY, int widthZ) {
        activePreview = new ActivePreview(level.dimension(), pos.immutable(), offsetX, offsetY, offsetZ, widthX, widthY, widthZ);
    }

    public static void clear() {
        activePreview = null;
    }

    public static boolean isActive(Level level, BlockPos pos) {
        return activePreview != null
            && activePreview.dimension().equals(level.dimension())
            && activePreview.pos().equals(pos);
    }

    public static ActivePreview getActivePreview() {
        return activePreview;
    }

    public static void validateCurrentLevel() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || activePreview == null) {
            return;
        }

        if (!activePreview.dimension().equals(minecraft.level.dimension())) {
            activePreview = null;
            return;
        }

        Object blockEntity = minecraft.level.getBlockEntity(activePreview.pos());
        if (!(blockEntity instanceof AbstractShipSensorBlockEntity)
            && !(blockEntity instanceof ContainerLoaderBlockEntity)
            && !(blockEntity instanceof CargoLocatorBlockEntity)) {
            activePreview = null;
        }
    }

    public record ActivePreview(ResourceKey<Level> dimension, BlockPos pos, int offsetX, int offsetY, int offsetZ, int widthX, int widthY, int widthZ) {
    }
}

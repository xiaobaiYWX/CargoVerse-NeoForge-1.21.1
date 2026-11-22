package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.block.TradePointProsperityPanelBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

public enum ProsperityScreenSize {
    SMALL(4, 2), MEDIUM(6, 3), LARGE(8, 4);

    public static final int MAX_WIDTH = 8;
    public static final int MAX_HEIGHT = 4;
    public static final int MAX_AREA = MAX_WIDTH * MAX_HEIGHT;

    private final int width;
    private final int height;

    ProsperityScreenSize(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public int width() { return width; }
    public int height() { return height; }
    public int area() { return width * height; }

    public static ProsperityScreenSize of(int width, int height) {
        for (ProsperityScreenSize size : values()) {
            if (size.width == width && size.height == height) return size;
        }
        return null;
    }

    public BlockPos upperRight(BlockPos anchor, Direction facing) {
        return anchor.relative(facing.getCounterClockWise(), width - 1).above(height - 1);
    }

    public boolean isLoaded(Level level, BlockPos anchor, Direction facing) {
        // The screen is shorter than a chunk and only varies along one horizontal axis.
        BlockPos far = upperRight(anchor, facing);
        return level.getChunkSource().hasChunk(anchor.getX() >> 4, anchor.getZ() >> 4)
            && level.getChunkSource().hasChunk(far.getX() >> 4, far.getZ() >> 4);
    }

    public boolean isIntact(ServerLevel level, BlockPos anchor, Direction facing) {
        Direction right = facing.getCounterClockWise();
        for (int column = -1; column <= width; column++) {
            for (int row = -1; row <= height; row++) {
                boolean outsideColumn = column == -1 || column == width;
                boolean outsideRow = row == -1 || row == height;
                if (outsideColumn && outsideRow) continue;
                boolean expectedPanel = !outsideColumn && !outsideRow;
                if (TradePointProsperityPanelBlock.matches(level, anchor.relative(right, column).above(row), facing)
                    != expectedPanel) return false;
            }
        }
        return true;
    }
}

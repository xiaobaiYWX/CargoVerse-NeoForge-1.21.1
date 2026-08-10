package cn.or15.cargoverse.client.screen;

import net.minecraft.util.Mth;

/** Owns offset, clamping, wheel movement, and hit testing for a vertical list. */
final class CargoScrollArea {
    private final int visibleRows;
    private int itemCount;
    private int offset;

    CargoScrollArea(int visibleRows) {
        this.visibleRows = Math.max(1, visibleRows);
    }

    int offset() { return this.offset; }
    int maxOffset() { return Math.max(0, this.itemCount - this.visibleRows); }

    void reset(int itemCount) {
        this.itemCount = Math.max(0, itemCount);
        this.offset = 0;
    }

    void setItemCount(int itemCount) {
        this.itemCount = Math.max(0, itemCount);
        setOffset(this.offset);
    }

    void setOffset(int offset) {
        this.offset = Mth.clamp(offset, 0, maxOffset());
    }

    boolean scroll(double wheelDelta) {
        int before = this.offset;
        if (wheelDelta > 0) setOffset(this.offset - 1);
        else if (wheelDelta < 0) setOffset(this.offset + 1);
        return before != this.offset;
    }

    int indexAt(int relativeY, int rowHeight) {
        if (relativeY < 0 || rowHeight <= 0) return -1;
        int row = relativeY / rowHeight;
        if (row >= this.visibleRows) return -1;
        int index = this.offset + row;
        return index < this.itemCount ? index : -1;
    }
}

package cn.or15.cargoverse.client.trademap;

/** Immutable world/screen transform shared by terrain, markers and input handling. */
record TradeMapViewport(
    int left,
    int top,
    int right,
    int bottom,
    double centerBlockX,
    double centerBlockZ,
    double scale,
    int anchorTileX,
    int anchorTileZ,
    int anchorScreenX,
    int anchorScreenY,
    int minTileX,
    int maxTileX,
    int minTileZ,
    int maxTileZ
) {
    static TradeMapViewport create(int left, int top, int right, int bottom,
                                   double centerBlockX, double centerBlockZ,
                                   double scale) {
        int centerScreenX = (left + right) / 2;
        int centerScreenY = (top + bottom) / 2;
        int anchorTileX = tileCoordinate(centerBlockX);
        int anchorTileZ = tileCoordinate(centerBlockZ);
        int anchorScreenX = centerScreenX + (int) Math.floor(
            ((double) anchorTileX * TradeMapTile.WORLD_BLOCKS - centerBlockX) * scale);
        int anchorScreenY = centerScreenY + (int) Math.floor(
            ((double) anchorTileZ * TradeMapTile.WORLD_BLOCKS - centerBlockZ) * scale);
        double halfWorldWidth = (right - left) / (2.0D * scale);
        double halfWorldHeight = (bottom - top) / (2.0D * scale);
        return new TradeMapViewport(left, top, right, bottom,
            centerBlockX, centerBlockZ, scale,
            anchorTileX, anchorTileZ, anchorScreenX, anchorScreenY,
            tileCoordinate(centerBlockX - halfWorldWidth),
            tileCoordinate(centerBlockX + halfWorldWidth),
            tileCoordinate(centerBlockZ - halfWorldHeight),
            tileCoordinate(centerBlockZ + halfWorldHeight));
    }

    private static int tileCoordinate(double blockCoordinate) {
        return Math.floorDiv((int) Math.floor(blockCoordinate),
            TradeMapTile.WORLD_BLOCKS);
    }

    int tileScreenPixels() {
        return Math.max(1,
            (int) Math.round(TradeMapTile.WORLD_BLOCKS * this.scale));
    }

    int worldToScreenX(double worldX) {
        return worldToScreen(worldX, this.anchorTileX, this.anchorScreenX);
    }

    int worldToScreenZ(double worldZ) {
        return worldToScreen(worldZ, this.anchorTileZ, this.anchorScreenY);
    }

    private int worldToScreen(double worldCoordinate, int anchorTile,
                              int anchorScreen) {
        double anchorWorld = (double) anchorTile * TradeMapTile.WORLD_BLOCKS;
        return anchorScreen + (int) Math.round(
            (worldCoordinate - anchorWorld) * this.scale);
    }

    double minWorldX() {
        return this.centerBlockX - (this.right - this.left) / (2.0D * this.scale);
    }

    double maxWorldX() {
        return this.centerBlockX + (this.right - this.left) / (2.0D * this.scale);
    }

    double minWorldZ() {
        return this.centerBlockZ - (this.bottom - this.top) / (2.0D * this.scale);
    }

    double maxWorldZ() {
        return this.centerBlockZ + (this.bottom - this.top) / (2.0D * this.scale);
    }

    boolean contains(double screenX, double screenY) {
        return screenX >= this.left && screenX < this.right
            && screenY >= this.top && screenY < this.bottom;
    }

}

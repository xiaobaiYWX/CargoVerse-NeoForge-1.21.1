package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.worldui.SurfaceRect;

import java.util.Objects;

/** A clipped instrument texture region paired with normalized source UV coordinates. */
record InstrumentTextureFragment(SurfaceRect bounds,
                                 float u0, float v0, float u1, float v1) {
    InstrumentTextureFragment {
        Objects.requireNonNull(bounds, "bounds");
    }

    /**
     * Clips a texture-sized rectangle without changing how the remaining pixels sample the source.
     * Returns {@code null} when the rectangles do not overlap.
     */
    static InstrumentTextureFragment clip(SurfaceRect textureBounds,
                                          SurfaceRect clipBounds) {
        Objects.requireNonNull(textureBounds, "textureBounds");
        Objects.requireNonNull(clipBounds, "clipBounds");
        double x0 = Math.max(textureBounds.x(), clipBounds.x());
        double y0 = Math.max(textureBounds.y(), clipBounds.y());
        double x1 = Math.min(textureBounds.right(), clipBounds.right());
        double y1 = Math.min(textureBounds.bottom(), clipBounds.bottom());
        if (x1 <= x0 || y1 <= y0) return null;
        return new InstrumentTextureFragment(
            new SurfaceRect(x0, y0, x1 - x0, y1 - y0),
            normalized(x0, textureBounds.x(), textureBounds.width()),
            normalized(y0, textureBounds.y(), textureBounds.height()),
            normalized(x1, textureBounds.x(), textureBounds.width()),
            normalized(y1, textureBounds.y(), textureBounds.height()));
    }

    int sourceLeft(int textureWidth) {
        return sourceCoordinate(this.u0, textureWidth);
    }

    int sourceTop(int textureHeight) {
        return sourceCoordinate(this.v0, textureHeight);
    }

    int sourceRight(int textureWidth) {
        return sourceCoordinate(this.u1, textureWidth);
    }

    int sourceBottom(int textureHeight) {
        return sourceCoordinate(this.v1, textureHeight);
    }

    private static float normalized(double coordinate, double origin, double size) {
        return (float) ((coordinate - origin) / size);
    }

    private static int sourceCoordinate(float normalized, int textureSize) {
        return Math.round(normalized * textureSize);
    }
}

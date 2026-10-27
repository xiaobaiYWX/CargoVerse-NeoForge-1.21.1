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
        return clipTranslated(textureBounds, clipBounds, 0.0D, 0.0D);
    }

    /**
     * Applies a render-only translation before clipping. The translated source may temporarily
     * leave the non-negative surface coordinate space during an animation; only its visible
     * intersection is materialized as a {@link SurfaceRect}.
     */
    static InstrumentTextureFragment clipTranslated(SurfaceRect textureBounds,
                                                     SurfaceRect clipBounds,
                                                     double offsetX,
                                                     double offsetY) {
        Objects.requireNonNull(textureBounds, "textureBounds");
        Objects.requireNonNull(clipBounds, "clipBounds");
        if (!Double.isFinite(offsetX) || !Double.isFinite(offsetY)) {
            throw new IllegalArgumentException("Texture translation must be finite");
        }
        double translatedX = textureBounds.x() + offsetX;
        double translatedY = textureBounds.y() + offsetY;
        double x0 = Math.max(translatedX, clipBounds.x());
        double y0 = Math.max(translatedY, clipBounds.y());
        double x1 = Math.min(translatedX + textureBounds.width(), clipBounds.right());
        double y1 = Math.min(translatedY + textureBounds.height(), clipBounds.bottom());
        if (x1 <= x0 || y1 <= y0) return null;
        return new InstrumentTextureFragment(
            new SurfaceRect(x0, y0, x1 - x0, y1 - y0),
            normalized(x0, translatedX, textureBounds.width()),
            normalized(y0, translatedY, textureBounds.height()),
            normalized(x1, translatedX, textureBounds.width()),
            normalized(y1, translatedY, textureBounds.height()));
    }

    int sourceLeft(int textureWidth) {
        return sourceCoordinate(this.u0, textureWidth);
    }

    /** Compose scan/clip UVs with a source rectangle inside an atlas. */
    InstrumentTextureFragment within(int u,int v,int width,int height,int textureWidth,int textureHeight) {
        return new InstrumentTextureFragment(bounds,
            (u+u0*width)/textureWidth,(v+v0*height)/textureHeight,
            (u+u1*width)/textureWidth,(v+v1*height)/textureHeight);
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

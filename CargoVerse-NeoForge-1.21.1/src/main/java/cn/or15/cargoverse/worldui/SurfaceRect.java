package cn.or15.cargoverse.worldui;

/** A half-open rectangle in logical surface-canvas coordinates. */
public record SurfaceRect(double x, double y, double width, double height) {
    public SurfaceRect {
        requireFinite("x", x);
        requireFinite("y", y);
        requireFinite("width", width);
        requireFinite("height", height);
        if (x < 0.0D || y < 0.0D) {
            throw new IllegalArgumentException("Surface coordinates cannot be negative");
        }
        if (width <= 0.0D || height <= 0.0D) {
            throw new IllegalArgumentException("Surface rectangle must have positive size");
        }
    }

    public double right() {
        return this.x + this.width;
    }

    public double bottom() {
        return this.y + this.height;
    }

    public boolean contains(double pointX, double pointY) {
        return pointX >= this.x && pointX < right()
            && pointY >= this.y && pointY < bottom();
    }

    public boolean intersects(SurfaceRect other) {
        return this.x < other.right() && right() > other.x
            && this.y < other.bottom() && bottom() > other.y;
    }

    private static void requireFinite(String name, double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
    }
}

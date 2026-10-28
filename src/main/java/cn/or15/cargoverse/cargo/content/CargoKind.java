package cn.or15.cargoverse.cargo.content;

import cn.or15.cargoverse.trade.CargoClass;

/** Runtime representation discriminator; never inferred from an untyped registry ID. */
public enum CargoKind {
    SOLID("solid", CargoClass.SOLID), LIQUID("liquid", CargoClass.LIQUID),
    LIVING("living", CargoClass.LIVING);

    private final String id;
    private final CargoClass form;
    CargoKind(String id, CargoClass form) { this.id = id; this.form = form; }
    public boolean isFluid() { return this==LIQUID; }
    public String id() { return id; }
    public CargoClass form() { return form; }
    public String unit() { return switch (this) { case SOLID -> "pcs"; case LIQUID -> "mB"; case LIVING -> "mob"; }; }
    public CargoMeasure measure() { return switch (this) { case SOLID -> CargoMeasure.ITEMS; case LIQUID -> CargoMeasure.LIQUID; case LIVING -> CargoMeasure.ENTITIES; }; }
    /** Container definitions express fluid capacity in buckets; stored cargo always uses native units. */
    public int nativeCapacity(int capacity) { return measure().nativeAmount(capacity); }
    public static CargoKind require(String id) {
        for (var kind : values()) if (kind.id.equals(id)) return kind;
        throw new IllegalArgumentException("Unknown cargo kind: " + id);
    }
}

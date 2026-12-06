package cn.or15.cargoverse.trade.visual;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** One bounded visual receipt. No inventory, entities, collision or transaction state. */
public record CargoDroneFlight(long startedTick, Vec3 target, boolean collecting) {
    public static final int DURATION = 170;
    public static final int COLLECTION_STAGGER_TICKS = 32;
    public static final CargoDroneFlight IDLE = new CargoDroneFlight(-1, Vec3.ZERO, false);

    public CargoDroneFlight {
        if (target == null || !Double.isFinite(target.x) || !Double.isFinite(target.y)
            || !Double.isFinite(target.z)) throw new IllegalArgumentException("Invalid drone target");
    }

    public boolean active(double now) {
        return startedTick >= 0 && now >= startedTick && now < startedTick + DURATION;
    }

    /** The terminal remains visually occupied until its last staggered drone lands. */
    public boolean playing(double now, int droneCount) {
        int duration = DURATION + (droneCount - 1) * COLLECTION_STAGGER_TICKS;
        return startedTick >= 0 && now >= startedTick && now < startedTick + duration;
    }

    public CargoDroneFlight delayed(int ticks) {
        if (ticks < 0) throw new IllegalArgumentException("Negative flight delay");
        return startedTick < 0 ? this : new CargoDroneFlight(startedTick + ticks, target, collecting);
    }

    /** Dock and target are world coordinates; route is frozen for this receipt. */
    public Pose sample(Vec3 dock, double now) {
        if (!active(now)) return new Pose(dock, dock, !collecting, false);
        double age = now - startedTick;
        Vec3 drone = dronePosition(dock, age);
        if (collecting) {
            if (age < 70) return new Pose(drone, target, false, true);
            Vec3 box = age < 90 ? blend(target.add(0, -.8, 0), drone, (age - 70) / 20) : drone;
            return new Pose(drone, box, true, true);
        }
        if (age < 70) return new Pose(drone, drone, true, true);
        if (age < 90) {
            double fall = (age - 70) / 20;
            return new Pose(drone, drone.lerp(target.add(0, -.8, 0), fall * fall), true, true);
        }
        return new Pose(drone, target, false, true);
    }

    public Vec3 positionAt(Vec3 dock, double now) {
        return active(now) ? dronePosition(dock, now - startedTick) : dock;
    }

    private Vec3 dronePosition(Vec3 dock, double age) {
        var lift = dock.add(0, Math.max(2, target.y - dock.y + 2), 0);
        var hover = target.add(0, 2, 0);
        if (age < 20) return blend(dock, lift, age / 20);
        if (age < 70) return blend(lift, hover, (age - 20) / 50);
        if (age < 90) return hover;
        if (age < 150) return blend(hover, lift, (age - 90) / 60);
        return blend(lift, dock, (age - 150) / 20);
    }

    private static Vec3 blend(Vec3 from, Vec3 to, double value) {
        double t = Math.clamp(value, 0, 1);
        return from.lerp(to, t * t * (3 - 2 * t));
    }

    public CompoundTag write() {
        var tag = new CompoundTag();
        tag.putLong("Started", startedTick);
        tag.putDouble("X", target.x);
        tag.putDouble("Y", target.y);
        tag.putDouble("Z", target.z);
        tag.putBoolean("Collecting", collecting);
        return tag;
    }

    public static CargoDroneFlight read(CompoundTag tag) {
        if (tag == null || !tag.contains("Started")) return IDLE;
        double x = tag.getDouble("X"), y = tag.getDouble("Y"), z = tag.getDouble("Z");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return IDLE;
        return new CargoDroneFlight(tag.getLong("Started"), new Vec3(x, y, z), tag.getBoolean("Collecting"));
    }

    public record Pose(Vec3 drone, Vec3 box, boolean boxVisible, boolean flying) {}
}

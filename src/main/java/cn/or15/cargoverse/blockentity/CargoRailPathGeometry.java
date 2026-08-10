package cn.or15.cargoverse.blockentity;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Sampling and projection for one persisted line-arc-line rail centerline. */
final class CargoRailPathGeometry {
    private static final double PHYSICS_RAIL_NORMAL_OFFSET = 10.0D / 16.0D;

    final Vector3d start;
    final Vector3d startTangent;
    final double totalLength;
    private final Vector3d entry, exit, end, center;
    private final Vector3d startNormal, endNormal, radialStart, radialEnd;
    private final double radius, firstLength, arcLength, lastLength;

    private CargoRailPathGeometry(CargoRailPathSavedData.Path path) {
        this.start = vector(path.startPoint());
        this.entry = vector(path.entry());
        this.exit = vector(path.exit());
        this.end = vector(path.endPoint());
        this.center = vector(path.center());
        this.startNormal = directionVector(path.startFace());
        this.endNormal = directionVector(path.endFace());
        this.radialStart = new Vector3d(this.entry).sub(this.center);
        this.radialEnd = new Vector3d(this.exit).sub(this.center);
        this.radius = path.curved() ? this.radialStart.length() : 0.0D;
        this.firstLength = this.start.distance(this.entry);
        this.arcLength = path.curved() ? this.radius * Math.PI * 0.5D : 0.0D;
        this.lastLength = this.exit.distance(this.end);
        this.totalLength = path.curved()
            ? this.firstLength + this.arcLength + this.lastLength : this.start.distance(this.end);
        this.startTangent = this.firstLength > 1.0E-8D
            ? new Vector3d(this.entry).sub(this.start).normalize()
            : path.curved() ? new Vector3d(this.radialEnd).normalize()
            : new Vector3d(this.end).sub(this.start).normalize();
    }

    static CargoRailPathGeometry create(CargoRailPathSavedData.Path path) {
        return new CargoRailPathGeometry(path);
    }

    Hit sample(double distance) {
        double d = Math.max(0.0D, Math.min(this.totalLength, distance));
        if (!curved()) return sampleLine(this.start, this.end, d, 0, this.startNormal, this.endNormal);
        if (d < this.firstLength && this.firstLength > 1.0E-8D)
            return sampleLine(this.start, this.entry, d, 0, this.startNormal, this.startNormal);
        if (d <= this.firstLength + this.arcLength) {
            double angle = (d - this.firstLength) / this.radius;
            double progress = angle / (Math.PI * 0.5D);
            Vector3d point = new Vector3d(this.center).fma(Math.cos(angle), this.radialStart)
                .fma(Math.sin(angle), this.radialEnd);
            Vector3d tangent = new Vector3d(this.radialStart).mul(-Math.sin(angle))
                .fma(Math.cos(angle), this.radialEnd).normalize();
            Vector3d normal = slerpNormal(this.startNormal, this.endNormal, progress, tangent);
            return new Hit(d, physicalPoint(point, normal), tangent, normal, 0.0D);
        }
        return sampleLine(this.exit, this.end, d - (this.firstLength + this.arcLength),
            this.firstLength + this.arcLength, this.endNormal, this.endNormal);
    }

    Hit project(Vector3d point) {
        if (!curved()) return projectLine(point, this.start, this.end, 0, this.startNormal, this.endNormal);
        Hit best = this.firstLength > 1.0E-8D
            ? projectLine(point, this.start, this.entry, 0, this.startNormal, this.startNormal) : null;
        Vector3d u = new Vector3d(this.radialStart).normalize();
        Vector3d v = new Vector3d(this.radialEnd).normalize();
        Vector3d delta = new Vector3d(point).sub(this.center);
        double angle = Math.max(0, Math.min(Math.PI * 0.5D, Math.atan2(delta.dot(v), delta.dot(u))));
        double progress = angle / (Math.PI * 0.5D);
        Vector3d arcPoint = new Vector3d(this.center).fma(Math.cos(angle), this.radialStart)
            .fma(Math.sin(angle), this.radialEnd);
        Vector3d tangent = new Vector3d(this.radialStart).mul(-Math.sin(angle))
            .fma(Math.cos(angle), this.radialEnd).normalize();
        Vector3d normal = slerpNormal(this.startNormal, this.endNormal, progress, tangent);
        Vector3d physical = physicalPoint(arcPoint, normal);
        best = nearer(best, new Hit(this.firstLength + angle * this.radius, physical, tangent, normal,
            physical.distanceSquared(point)));
        if (this.lastLength > 1.0E-8D)
            best = nearer(best, projectLine(point, this.exit, this.end,
                this.firstLength + this.arcLength, this.endNormal, this.endNormal));
        return best;
    }

    private boolean curved() {
        return this.radius >= 1.0E-8D;
    }

    private static Hit sampleLine(Vector3d from, Vector3d to, double distance, double offset,
                                  Vector3d fromNormal, Vector3d toNormal) {
        Vector3d delta = new Vector3d(to).sub(from);
        double length = delta.length();
        if (length < 1.0E-8D) {
            Vector3d normal = new Vector3d(fromNormal).normalize();
            return new Hit(offset, physicalPoint(from, normal), new Vector3d(1, 0, 0), normal, 0.0D);
        }
        double local = Math.max(0.0D, Math.min(length, distance));
        Vector3d tangent = delta.div(length, new Vector3d());
        Vector3d normal = slerpNormal(fromNormal, toNormal, local / length, tangent);
        return new Hit(offset + local,
            physicalPoint(new Vector3d(from).fma(local, tangent), normal), tangent, normal, 0.0D);
    }

    private static Hit projectLine(Vector3d point, Vector3d from, Vector3d to, double offset,
                                   Vector3d fromNormal, Vector3d toNormal) {
        Vector3d delta = new Vector3d(to).sub(from);
        double length = delta.length();
        if (length < 1.0E-8D) {
            Vector3d normal = new Vector3d(fromNormal).normalize();
            Vector3d physical = physicalPoint(from, normal);
            return new Hit(offset, physical, new Vector3d(1, 0, 0), normal, physical.distanceSquared(point));
        }
        Vector3d tangent = delta.div(length, new Vector3d());
        double distance = Math.max(0, Math.min(length, new Vector3d(point).sub(from).dot(tangent)));
        Vector3d projected = new Vector3d(from).fma(distance, tangent);
        Vector3d normal = slerpNormal(fromNormal, toNormal, distance / length, tangent);
        Vector3d physical = physicalPoint(projected, normal);
        return new Hit(offset + distance, physical, tangent, normal, physical.distanceSquared(point));
    }

    private static Vector3d physicalPoint(Vector3d modelPoint, Vector3d normal) {
        return new Vector3d(modelPoint).fma(-PHYSICS_RAIL_NORMAL_OFFSET, normal);
    }

    private static Vector3d slerpNormal(Vector3d from, Vector3d to, double t, Vector3d tangent) {
        Vector3d normal = new Vector3d(from).mul(1 - t).fma(t, to);
        normal.sub(new Vector3d(tangent).mul(normal.dot(tangent)));
        if (normal.lengthSquared() < 1.0E-8D) normal.set(from);
        return normal.normalize();
    }

    private static Hit nearer(Hit first, Hit second) {
        return first == null || second.distanceSquared < first.distanceSquared ? second : first;
    }

    private static Vector3d vector(Vec3 value) {
        return new Vector3d(value.x, value.y, value.z);
    }

    private static Vector3d directionVector(Direction direction) {
        return new Vector3d(direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }

    static final class Hit {
        final double distanceAlong;
        final Vector3d point;
        final Vector3d tangent;
        final Vector3d normal;
        final double distanceSquared;

        Hit(double distanceAlong, Vector3d point, Vector3d tangent,
            Vector3d normal, double distanceSquared) {
            this.distanceAlong = distanceAlong;
            this.point = point;
            this.tangent = tangent;
            this.normal = normal;
            this.distanceSquared = distanceSquared;
        }
    }
}

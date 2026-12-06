package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.CargoPhysicalState;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;
import java.util.*;

/** Runtime-only loaded coordinates. No commands, recording, force-loading or physics mutation. */
public final class TransportWorldSampler {
    private TransportWorldSampler() {}
    private static final Map<ServerLevel,Cache> CACHES=new WeakHashMap<>();
    public record Sample(Vector3d point,Vector3d velocity,Vector3d gravity,String key,String motionKey,long sequence,
                         boolean moving,Double supportTiltDegrees) {}
    private record Body(Pose3d pose,Vector3d com,Vector3d linear,Vector3d angular,String basis) {}
    private static final class Cache {
        long tick=-1;
        final Map<UUID,Body> bodies=new HashMap<>();
        final Map<CargoPhysicalState,Sample> points=new HashMap<>();
        final Set<CargoPhysicalState> tilted=new HashSet<>();
    }
    public static Sample sample(ServerLevel level,CargoPhysicalState physical) {
        return sample(level,physical,true);
    }
    public static Sample sample(ServerLevel level,CargoPhysicalState physical,boolean needTilt) {
        if(physical==null || !physical.dimensionId().equals(level.dimension().location().toString())) return null;
        long tick=level.getServer().overworld().getGameTime();
        var cache=CACHES.computeIfAbsent(level,ignored->new Cache());
        if(cache.tick!=tick) { cache.bodies.clear(); cache.points.clear(); cache.tilted.clear(); cache.tick=tick; }
        if(cache.points.containsKey(physical)) {
            var old=cache.points.get(physical);
            if(old==null || !needTilt || cache.tilted.contains(physical)) return old;
            Vector3d up=new Vector3d(0,1,0);
            if("sable".equals(physical.physicsProvider())) {
                var body=cache.bodies.get(UUID.fromString(physical.physicsId()));
                if(body==null) return null;
                up=body.pose.orientation().transform(up);
            }
            var gravity=gravity(level,old.point());
            var updated=new Sample(old.point(),old.velocity(),gravity,old.key(),old.motionKey(),old.sequence(),old.moving(),tilt(up,gravity));
            cache.points.put(physical,updated); cache.tilted.add(physical); return updated;
        }
        var sampled=sampleUncached(level,physical,needTilt);
        cache.points.put(physical,sampled); if(needTilt) cache.tilted.add(physical);
        return sampled;
    }
    private static Sample sampleUncached(ServerLevel level,CargoPhysicalState physical,boolean needTilt) {
        if(physical==null || !physical.dimensionId().equals(level.dimension().location().toString())) return null;
        long tick=level.getServer().overworld().getGameTime();
        try {
            if(physical.physicsProvider().isBlank()) {
                var p=physical.origin();
                if(!level.getChunkSource().hasChunk(p.getX()>>4,p.getZ()>>4)) return null;
                var point=new Vector3d(p.getX()+physical.sizeX()/2.0,p.getY()+physical.sizeY()/2.0,p.getZ()+physical.sizeZ()/2.0);
                var gravity=needTilt?gravity(level,point):null;
                if(!finite(point)) return null;
                String key=level.dimension().location()+"/static/"+physical;
                return new Sample(point,new Vector3d(),gravity,key,key,tick,false,needTilt?tilt(new Vector3d(0,1,0),gravity):null);
            }
            if(!"sable".equals(physical.physicsProvider())) return null;
            var id=UUID.fromString(physical.physicsId());
            var cache=CACHES.computeIfAbsent(level,ignored->new Cache());
            Body frame;
            if(cache.bodies.containsKey(id)) frame=cache.bodies.get(id);
            else {
                var sub=SubLevelContainer.getContainer(level).getSubLevel(id);
                frame=null;
                if(sub instanceof ServerSubLevel body && !body.isRemoved()) {
                    var handle=RigidBodyHandle.of(body); var mass=body.getMassTracker();
                    if(handle!=null && handle.isValid() && mass!=null && !mass.isInvalid()) {
                        var pose=new Pose3d(body.logicalPose()); var com=new Vector3d(mass.getCenterOfMass());
                        if(pose.scale().distance(new Vector3d(1,1,1))<1e-9 && pose.rotationPoint().distance(com)<1e-5) {
                            var origin=body.getPlot().getCenterBlock();
                            // Assembly maps the authored template origin to the plot's center block.
                            frame=new Body(pose,com,handle.getLinearVelocity(new Vector3d()),handle.getAngularVelocity(new Vector3d()),
                                level.dimension().location()+"/"+id+"/"+body.getRuntimeId()+"/"+mass.getMass()+"/"
                                    +com.x+"/"+com.y+"/"+com.z+"/"+origin.asLong());
                        }
                    }
                }
                cache.bodies.put(id,frame);
            }
            if(frame==null) return null;
            var body=(ServerSubLevel)SubLevelContainer.getContainer(level).getSubLevel(id);
            if(body==null || body.isRemoved()) return null;
            var origin=body.getPlot().getCenterBlock();
            var local=new Vector3d(origin.getX()+physical.sizeX()/2.0,origin.getY()+physical.sizeY()/2.0,origin.getZ()+physical.sizeZ()/2.0);
            var point=frame.pose.transformPosition(local);
            var worldCom=frame.pose.transformPosition(new Vector3d(frame.com));
            var velocity=new Vector3d(frame.angular).cross(new Vector3d(point).sub(worldCom)).add(frame.linear);
            if(!finite(point) || !finite(velocity) || !finite(frame.angular)) return null;
            var gravity=needTilt?gravity(level,point):null;
            // A changing mass/COM invalidates velocity differencing, NOT a continuous temperature/water window.
            String key=level.dimension().location()+"/"+id+"/"+body.getRuntimeId()+"/"+physical;
            // Rebinding/replacing the authored reference point must also break the velocity baseline,
            // even when the same cached rigid body, mass and center of mass are still available.
            return new Sample(point,velocity,gravity,key,frame.basis+"/"+physical,tick,
                velocity.lengthSquared()>1e-4 || frame.angular.lengthSquared()>1e-4,
                needTilt?tilt(frame.pose.orientation().transform(new Vector3d(0,1,0)),gravity):null);
        } catch(RuntimeException unavailable) { return null; }
    }
    private static final int[][] FACE_PROBES = {{0,0},{-1,-1},{-1,1},{1,-1},{1,1}};

    /** Inspect points inside the cargo footprint, including both horizontal faces on tilted carriers. */
    static Boolean touchesWater(ServerLevel level, CargoPhysicalState physical, Sample sample) {
        var at = cn.or15.cargoverse.cargo.transport.model.TransportEnvironmentSampler.waterAt(level,sample.point());
        if (Boolean.TRUE.equals(at)) return true;
        boolean known = at != null;
        var orientation = physical.physicsProvider().equals("sable")
            ? CACHES.get(level).bodies.get(UUID.fromString(physical.physicsId())).pose().orientation() : null;
        double halfX = Math.max(0, physical.sizeX()/2.0 - .05);
        double halfY = Math.max(0, physical.sizeY()/2.0 - .05);
        double halfZ = Math.max(0, physical.sizeZ()/2.0 - .05);
        var probe = new Vector3d();
        for (int face=-1;face<=1;face+=2) for (var corner : FACE_PROBES) {
            probe.set(corner[0]*halfX,face*halfY,corner[1]*halfZ);
            if (orientation != null) orientation.transform(probe);
            var wet = cn.or15.cargoverse.cargo.transport.model.TransportEnvironmentSampler.waterAt(level,probe.add(sample.point()));
            if (Boolean.TRUE.equals(wet)) return true;
            known &= wet != null;
        }
        return known ? Boolean.FALSE : null;
    }

    private static Vector3d gravity(ServerLevel level,Vector3d point) {
        try { var g=new Vector3d(DimensionPhysicsData.getGravity(level,point)); return finite(g)?g:null; }
        catch(RuntimeException unavailable) { return null; }
    }
    private static Double tilt(Vector3d up,Vector3d gravity) {
        if(gravity==null) return null;
        return cn.or15.cargoverse.cargo.transport.model.TransportMechanics.tilt(
            new cn.or15.cargoverse.cargo.transport.model.TransportMechanics.Vector(up.x,up.y,up.z),
            new cn.or15.cargoverse.cargo.transport.model.TransportMechanics.Vector(gravity.x,gravity.y,gravity.z));
    }
    private static boolean finite(Vector3d v) {
        double max=cn.or15.cargoverse.cargo.transport.model.TransportProperties.MAX_TICKS/100.0;
        return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z)
            && Math.abs(v.x)<=max && Math.abs(v.y)<=max && Math.abs(v.z)<=max;
    }
}

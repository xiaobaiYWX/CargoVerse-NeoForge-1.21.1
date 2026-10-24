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
    public record Sample(Vector3d point,Vector3d velocity,Vector3d gravity,String key,String motionKey,long sequence,boolean moving) {}
    private record Body(Pose3d pose,Vector3d com,Vector3d linear,Vector3d angular,String basis) {}
    private static final class Cache { long tick=-1; final Map<UUID,Body> bodies=new HashMap<>(); }
    public static Sample sample(ServerLevel level,CargoPhysicalState physical) {
        if(physical==null || !physical.dimensionId().equals(level.dimension().location().toString())) return null;
        long tick=level.getServer().overworld().getGameTime();
        try {
            if(physical.physicsProvider().isBlank()) {
                var p=physical.origin();
                if(!level.getChunkSource().hasChunk(p.getX()>>4,p.getZ()>>4)) return null;
                var point=new Vector3d(p.getX()+physical.sizeX()/2.0,p.getY()+physical.sizeY()/2.0,p.getZ()+physical.sizeZ()/2.0);
                var gravity=new Vector3d(DimensionPhysicsData.getGravity(level,point));
                if(!finite(point) || !finite(gravity)) return null;
                String key=level.dimension().location()+"/static/"+physical;
                return new Sample(point,new Vector3d(),gravity,key,key,tick,false);
            }
            if(!"sable".equals(physical.physicsProvider())) return null;
            var id=UUID.fromString(physical.physicsId());
            var cache=CACHES.computeIfAbsent(level,ignored->new Cache());
            if(cache.tick!=tick) { cache.bodies.clear(); cache.tick=tick; }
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
            var gravity=new Vector3d(DimensionPhysicsData.getGravity(level,point));
            if(!finite(gravity)) return null;
            // A changing mass/COM invalidates velocity differencing, NOT a continuous temperature/water window.
            String key=level.dimension().location()+"/"+id+"/"+body.getRuntimeId()+"/"+physical;
            return new Sample(point,velocity,gravity,key,frame.basis,tick,
                velocity.lengthSquared()>1e-4 || frame.angular.lengthSquared()>1e-4);
        } catch(RuntimeException unavailable) { return null; }
    }
    private static boolean finite(Vector3d v) {
        double max=cn.or15.cargoverse.cargo.transport.model.TransportProperties.MAX_TICKS/100.0;
        return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z)
            && Math.abs(v.x)<=max && Math.abs(v.y)<=max && Math.abs(v.z)<=max;
    }
}

package cn.or15.cargoverse.mixin.sable;

import dev.ryanhcode.sable.api.physics.mass.MassTracker;
import org.joml.Matrix3d;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Access used to replace Sable's live tracker with a freshly rebuilt natural
 * mass state before applying or removing the rail COM override.
 *
 * <p>Do not call {@link MassTracker#moveCenterOfMass(Vector3d)} for the rail
 * override: that method applies the parallel-axis theorem and is intended for
 * real block-mass redistribution.</p>
 */
@Mixin(value = MassTracker.class, remap = false)
public interface MassTrackerAccessor {
    @Accessor("mass")
    void cargoverse$setMass(double mass);

    @Accessor("inertiaTensor")
    void cargoverse$setInertiaTensor(Matrix3d inertiaTensor);

    @Accessor("inverseMass")
    void cargoverse$setInverseMass(double inverseMass);

    @Accessor("inverseInertiaTensor")
    void cargoverse$setInverseInertiaTensor(Matrix3d inverseInertiaTensor);

    @Accessor("centerOfMass")
    Vector3d cargoverse$getCenterOfMass();

    @Accessor("centerOfMass")
    void cargoverse$setCenterOfMass(Vector3d centerOfMass);
}

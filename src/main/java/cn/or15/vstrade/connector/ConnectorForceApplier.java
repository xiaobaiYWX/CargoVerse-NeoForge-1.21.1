package cn.or15.vstrade.connector;

import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.properties.ShipTransform;
import org.valkyrienskies.core.impl.game.ships.PhysShipImpl;
import org.valkyrienskies.mod.api.ValkyrienSkies;

/**
 * Adapted from createpropulsion's magnet pair interaction, but with fixed
 * connector roles instead of configurable polarity:
 * - Ship connector A is always polarity +1
 * - Cargo connector B is always polarity -1
 *
 * This keeps the stronger non-linear attraction curve of the original model
 * while preserving our own A/B matching and redstone gating logic.
 */
public final class ConnectorForceApplier {
    private static final double EPSILON = 1.0E-8D;
    private static final double MAX_INTERACTION_DISTANCE_SQ = 1024.0D;
    private static final double BASE_INTERACTION_CONSTANT = 10000.0D;
    private static final double MIN_INTERACTION_DISTANCE_SQ = 0.5D;

    private final Vector3d worldPosA = new Vector3d();
    private final Vector3d worldPosB = new Vector3d();
    private final Vector3d mAHat = new Vector3d();
    private final Vector3d mBHat = new Vector3d();

    private final Vector3d rABVec = new Vector3d();
    private final Vector3d rBAVec = new Vector3d();
    private final Vector3d rBAHat = new Vector3d();

    private final Vector3d forceOnA = new Vector3d();
    private final Vector3d forceTerm1 = new Vector3d();
    private final Vector3d forceTerm2 = new Vector3d();
    private final Vector3d forceTerm3 = new Vector3d();

    private final Vector3d torqueOnADipole = new Vector3d();
    private final Vector3d torqueCrossMAmb = new Vector3d();
    private final Vector3d torqueCrossMArba = new Vector3d();
    private final Vector3d torqueTerm2Scaled = new Vector3d();

    private final Vector3d accumulatedForce = new Vector3d();
    private final Vector3d accumulatedTorque = new Vector3d();
    private final Vector3d tempTorqueFromForce = new Vector3d();
    private final Vector3d worldLeverArmA = new Vector3d();
    private final Vector3d leverArmAShipSpace = new Vector3d();
    private final Vector3d angularDampingTorque = new Vector3d();

    public void apply(Iterable<ConnectorPair> pairs,
                      PhysShipImpl localShip,
                      ShipTransform localTransform,
                      ConnectorConfig config) {
        this.accumulatedForce.zero();
        this.accumulatedTorque.zero();

        Vector3dc localCenterOfMass = localTransform.getPositionInShip();
        for (ConnectorPair pair : pairs) {
            ServerShip otherShipRaw = ValkyrienSkies.api().getServerShipWorld().getLoadedShips().getById(pair.otherShipId());
            if (!(otherShipRaw instanceof LoadedServerShip otherShip)) {
                continue;
            }
            ShipTransform otherTransform = otherShip.getTransform();
            if (otherTransform == null) {
                continue;
            }
            calculateInteraction(pair, localShip, localCenterOfMass, localTransform, otherShip, otherTransform, config);
        }

        if (this.accumulatedForce.lengthSquared() > 1.0E-9D) {
            localShip.applyInvariantForce(this.accumulatedForce);
        }
        if (this.accumulatedTorque.lengthSquared() > 1.0E-9D) {
            localShip.applyInvariantTorque(this.accumulatedTorque);
        }

        if (config.angularDamping() > 0.0D) {
            this.angularDampingTorque.set(localShip.getAngularVelocity()).mul(-config.angularDamping());
            if (this.angularDampingTorque.isFinite() && this.angularDampingTorque.lengthSquared() > 1.0E-9D) {
                localShip.applyInvariantTorque(this.angularDampingTorque);
            }
        }
    }

    private void calculateInteraction(ConnectorPair pair,
                                      PhysShipImpl shipA,
                                      Vector3dc localCenterOfMass,
                                      ShipTransform transformA,
                                      ServerShip shipB,
                                      ShipTransform transformB,
                                      ConnectorConfig config) {
        double powerA = pair.localPower();
        double powerB = pair.otherPower();
        if (powerA <= 0.0D || powerB <= 0.0D) {
            return;
        }

        double normalizedPowerProduct = (powerA / 15.0D) * (powerB / 15.0D);
        double effectiveInteractionConstant =
            BASE_INTERACTION_CONSTANT *
            normalizedPowerProduct *
            config.powerMultiplier();

        this.worldPosA.set(
            pair.localPos().getX() + 0.5D,
            pair.localPos().getY() + 0.5D,
            pair.localPos().getZ() + 0.5D
        );
        transformA.getShipToWorld().transformPosition(this.worldPosA, this.worldPosA);
        toWorldDirection(transformA, pair.localFacing(), this.mAHat);
        this.mAHat.mul(pair.localPolarity());

        this.worldPosB.set(
            pair.otherPos().getX() + 0.5D,
            pair.otherPos().getY() + 0.5D,
            pair.otherPos().getZ() + 0.5D
        );
        transformB.getShipToWorld().transformPosition(this.worldPosB, this.worldPosB);
        toWorldDirection(transformB, pair.otherFacing(), this.mBHat);
        this.mBHat.mul(pair.otherPolarity());
        if (this.mAHat.lengthSquared() <= EPSILON || this.mBHat.lengthSquared() <= EPSILON) {
            return;
        }

        this.worldPosB.sub(this.worldPosA, this.rABVec);
        double rLengthSquared = this.rABVec.lengthSquared();
        if (!Double.isFinite(rLengthSquared) || rLengthSquared > MAX_INTERACTION_DISTANCE_SQ) {
            return;
        }

        double effectiveRSquared = Math.max(rLengthSquared, MIN_INTERACTION_DISTANCE_SQ);
        double effectiveR = Math.sqrt(effectiveRSquared);
        if (effectiveR <= EPSILON) {
            return;
        }

        this.rABVec.negate(this.rBAVec);
        this.rBAVec.normalize(effectiveR, this.rBAHat);

        double forceCoeff = 3.0D * effectiveInteractionConstant * inverseDistanceFourth(effectiveR);
        double torqueCoeff = effectiveInteractionConstant * inverseDistanceFourth(effectiveR);

        double dotMA_RBA = this.mAHat.dot(this.rBAHat);
        double dotMB_RBA = this.mBHat.dot(this.rBAHat);
        double dotMA_MB = this.mAHat.dot(this.mBHat);

        this.mBHat.mul(dotMA_RBA, this.forceTerm1);
        this.mAHat.mul(dotMB_RBA, this.forceTerm2);
        double forceTerm3Scalar = dotMA_MB - 5.0D * dotMA_RBA * dotMB_RBA;
        this.rBAHat.mul(forceTerm3Scalar, this.forceTerm3);

        this.forceTerm1.add(this.forceTerm2, this.forceOnA);
        this.forceOnA.add(this.forceTerm3).mul(forceCoeff);
        if (!this.forceOnA.isFinite()) {
            return;
        }

        this.mAHat.cross(this.mBHat, this.torqueCrossMAmb);
        this.mAHat.cross(this.rBAHat, this.torqueCrossMArba);
        this.torqueCrossMArba.mul(-3.0D * dotMB_RBA, this.torqueTerm2Scaled);
        this.torqueCrossMAmb.add(this.torqueTerm2Scaled, this.torqueOnADipole).mul(torqueCoeff).negate();
        if (!this.torqueOnADipole.isFinite()) {
            return;
        }

        this.leverArmAShipSpace.set(
            pair.localPos().getX() + 0.5D,
            pair.localPos().getY() + 0.5D,
            pair.localPos().getZ() + 0.5D
        ).sub(localCenterOfMass);
        transformA.getShipToWorld().transformDirection(this.leverArmAShipSpace, this.worldLeverArmA);
        this.worldLeverArmA.cross(this.forceOnA, this.tempTorqueFromForce).mul(config.forceInducedTorqueMultiplier());
        if (!this.tempTorqueFromForce.isFinite()) {
            this.tempTorqueFromForce.zero();
        }

        this.accumulatedForce.add(this.forceOnA);
        this.accumulatedTorque.add(this.torqueOnADipole).add(this.tempTorqueFromForce);
    }

    private static double inverseDistanceFourth(double distance) {
        if (distance <= EPSILON) {
            return 0.0D;
        }
        double inv = 1.0D / distance;
        return inv * inv * inv * inv;
    }

    private static void toWorldDirection(ShipTransform transform, net.minecraft.core.Direction facing, Vector3d dest) {
        dest.set(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        transform.getShipToWorld().transformDirection(dest, dest);
        normalizeOrZero(dest);
    }

    private static void normalizeOrZero(Vector3d vec) {
        double lenSq = vec.lengthSquared();
        if (!Double.isFinite(lenSq) || lenSq <= EPSILON) {
            vec.zero();
            return;
        }
        vec.normalize();
    }
}

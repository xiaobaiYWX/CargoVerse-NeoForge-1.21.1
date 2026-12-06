package cn.or15.cargoverse.fluid;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidType;

public final class IndustrialSealantFluidType extends FluidType {
    public IndustrialSealantFluidType() {
        super(Properties.create()
            .descriptionId("block.cargoverse.industrial_sealant")
            .canSwim(false)
            .canDrown(true)
            .pathType(PathType.LAVA)
            .adjacentPathType(null)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL_LAVA)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA)
            .density(3000)
            .viscosity(6000)
            .temperature(1300));
    }

    @Override
    public boolean move(FluidState state, LivingEntity entity, Vec3 input, double gravity) {
        // Apply lava drag here so the vanilla lava-contact damage path stays inactive.
        double startY = entity.getY();
        boolean falling = entity.getDeltaMovement().y <= 0;
        float acceleration = 0.02F;
        if (entity instanceof Player) {
            double baseSpeed = entity.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
            if (baseSpeed > 0) acceleration *= (float) (entity.getAttributeValue(Attributes.MOVEMENT_SPEED) / baseSpeed);
        }
        entity.moveRelative(acceleration, input);
        entity.move(MoverType.SELF, entity.getDeltaMovement());
        Vec3 motion = entity.getDeltaMovement();
        if (entity.getFluidTypeHeight(this) <= entity.getFluidJumpThreshold()) {
            motion = entity.getFluidFallingAdjustedMovement(gravity, falling, motion.multiply(0.5, 0.8F, 0.5));
        } else {
            motion = motion.scale(0.5);
        }
        motion = motion.add(0, -gravity / 4, 0);
        if (entity.horizontalCollision && entity.isFree(motion.x, motion.y + 0.6F - entity.getY() + startY, motion.z)) {
            motion = new Vec3(motion.x, 0.3F, motion.z);
        }
        entity.setDeltaMovement(motion);
        return true;
    }
}

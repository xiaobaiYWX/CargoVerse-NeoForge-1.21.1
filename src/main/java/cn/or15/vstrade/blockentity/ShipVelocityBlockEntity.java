package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

public class ShipVelocityBlockEntity extends AbstractShipSensorBlockEntity {
    public ShipVelocityBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.SHIP_VELOCITY.get(), pos, blockState);
    }

    @Override
    protected CompoundTag buildCandidateTag(ScannedShip scanned) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("ShipId", scanned.shipId());
        tag.putString("ShipName", scanned.slug());
        tag.putString("RawShipName", scanned.rawSlug());
        tag.putString("RuntimeId", scanned.runtimeId());
        tag.putString("OwnerTeamId", scanned.ownerTeamId());
        tag.putString("PresetId", scanned.presetId());
        tag.putString("CargoType", scanned.cargoType());
        tag.putString("CargoLevel", scanned.cargoLevel());
        tag.putString("MissionId", scanned.missionId());
        tag.putDouble("Distance", scanned.distance());
        tag.putDouble("VelX", scanned.velX());
        tag.putDouble("VelY", scanned.velY());
        tag.putDouble("VelZ", scanned.velZ());
        tag.putDouble("RotX", scanned.rotX());
        tag.putDouble("RotY", scanned.rotY());
        tag.putDouble("RotZ", scanned.rotZ());
        tag.putDouble("RotW", scanned.rotW());
        return tag;
    }

    @Override
    protected Component getDisplayTitle() {
        return Component.translatable("block.cargoverse.ship_velocity");
    }
}



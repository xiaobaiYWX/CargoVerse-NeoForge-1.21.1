package cn.or15.vstrade.blockentity;

import dev.simulated_team.simulated.content.blocks.redstone_magnet.MagnetPair;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.joml.Vector3d;

public class CargoDockingPortPair extends MagnetPair<CargoDockingPortBlockEntity> {
    public CargoDockingPortPair(Level level, BlockPos blockPos1, BlockPos blockPos2) {
        super(level, blockPos1, blockPos2);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.alive) {
            return;
        }
        this.tryDock();
    }

    private void tryDock() {
        if (!(this.level.getBlockEntity(this.blockPos1) instanceof CargoDockingPortBlockEntity first)
            || !(this.level.getBlockEntity(this.blockPos2) instanceof CargoDockingPortBlockEntity second)) {
            this.alive = false;
            return;
        }

        if (!first.canPairWith(second)) {
            this.alive = false;
            return;
        }

        if (!CargoDockingPortBlockEntity.directionsOpposed(first, second)
            || !CargoDockingPortBlockEntity.tipsCloseEnough(first, second)) {
            return;
        }

        first.setDock(second);
        this.alive = false;
    }

    static Vector3d relativeTipPosition(CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second, Vector3d target) {
        return MagnetPair.getRelativePosition(first, second, first.getTipPosition(), second.getTipPosition(), target);
    }
}

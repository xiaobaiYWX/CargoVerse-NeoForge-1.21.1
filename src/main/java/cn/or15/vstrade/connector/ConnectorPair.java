package cn.or15.vstrade.connector;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public record ConnectorPair(
    long localShipId,
    BlockPos localPos,
    Direction localFacing,
    int localPower,
    int localPolarity,
    long otherShipId,
    BlockPos otherPos,
    Direction otherFacing,
    int otherPower,
    int otherPolarity
) {
}

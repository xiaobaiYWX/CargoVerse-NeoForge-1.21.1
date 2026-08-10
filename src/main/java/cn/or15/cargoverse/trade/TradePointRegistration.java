package cn.or15.cargoverse.trade;

import net.minecraft.core.BlockPos;

public record TradePointRegistration(String definitionId, String dimensionId, BlockPos pos) {
}

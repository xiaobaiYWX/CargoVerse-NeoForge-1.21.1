package cn.or15.cargoverse.specialorder;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.UUID;

/** Fully resolved and price-locked offer presented at one actual trade point. */
public record SpecialOrderOffer(
    UUID id,
    ResourceLocation definitionId,
    String sourceTradePointId,
    BlockPos sourceCheckpoint,
    String destinationTradePointId,
    ResourceLocation destinationDefinitionId,
    BlockPos destinationCheckpoint,
    double distance,
    double difficulty,
    int timeLimitTicks,
    int voidByteReward,
    int licenseExperienceReward,
    int manufacturerReputationReward,
    List<SpecialOrderDefinition.ResolvedItemReward> itemRewards,
    List<SpecialOrderConstraintSpec> constraints,
    SpecialOrderDefinition.Shipment shipment
) {
    public SpecialOrderOffer {
        sourceCheckpoint = sourceCheckpoint.immutable();
        destinationCheckpoint = destinationCheckpoint.immutable();
        itemRewards = List.copyOf(itemRewards);
        constraints = List.copyOf(constraints);
    }
}

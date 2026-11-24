package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog.AcquisitionEntry;
import net.minecraft.server.level.ServerLevel;

/** Successful sales to server-verified generated stations produce destination-configured licence experience. */
public final class NaturalTransportExperienceService {
    private NaturalTransportExperienceService() {}

    public record Award(double eligibleUnits, int licenseExperience) {
        public static final Award NONE = new Award(0, 0);
    }

    public static Award quote(ServerLevel level, String destinationId, CargoLoad load,
                              int transferredUnits, AcquisitionEntry offer) {
        if (load == null || load.isEmpty() || load.isInvalid() || offer == null
            || !load.goodId().equals(offer.cargoGood().toString())) return Award.NONE;
        if (transferredUnits <= 0 || transferredUnits > load.units())
            throw new IllegalArgumentException("Invalid transport experience quantity");
        var measure=load.content().measure();
        return calculate(transferredUnits, isGeneratedDestination(level, destinationId),
            offer.licenseExperiencePerItem(), measure.transferStep());
    }

    static Award calculate(int transferredUnits, boolean generatedDestination,
                           int licensePerOperation, int operationStep) {
        if (transferredUnits <= 0) throw new IllegalArgumentException("Invalid transport experience quantity");
        if (licensePerOperation < 0 || operationStep < 1) throw new IllegalArgumentException("Invalid experience rate or operation size");
        if (!generatedDestination) return Award.NONE;
        return new Award(transferredUnits / (double) operationStep,
            (int) Math.min(Integer.MAX_VALUE, (long) transferredUnits * licensePerOperation / operationStep));
    }

    private static boolean isGeneratedDestination(ServerLevel level, String pointId) {
        String id = TradePointIds.normalize(pointId);
        if (level == null || id.isBlank() || !TradePointRegistrationService.isActive(level, id)) return false;
        var instance = TradePointStructureInstanceSavedData.get(level).get(id);
        return instance != null && !instance.structureId().isBlank() && !instance.definitionId().isBlank()
            && instance.dimensionId().equals(level.dimension().location().toString());
    }

}

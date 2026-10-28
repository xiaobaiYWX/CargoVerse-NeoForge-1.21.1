package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog.AcquisitionEntry;
import net.minecraft.server.level.ServerLevel;

/** Successful sales to server-verified generated stations produce destination-configured progression. */
public final class NaturalTransportExperienceService {
    private NaturalTransportExperienceService() {}

    public record Award(double eligibleUnits, int licenseExperience, int prosperityExperience) {
        public static final Award NONE = new Award(0, 0, 0);
    }

    public static Award quote(ServerLevel level, String destinationId, CargoLoad load,
                              int transferredUnits, AcquisitionEntry offer) {
        if (load == null || load.isEmpty() || load.isInvalid() || offer == null
            || !load.goodId().equals(offer.cargoGood().toString())) return Award.NONE;
        if (transferredUnits <= 0 || transferredUnits > load.units())
            throw new IllegalArgumentException("Invalid transport experience quantity");
        var measure=load.content().measure();
        if(!isGeneratedDestination(level,destinationId)) return Award.NONE;
        return new Award(measure.operations(transferredUnits),
            (int)Math.min(Integer.MAX_VALUE,(long)transferredUnits*offer.licenseExperiencePerItem()/measure.transferStep()),
            (int)Math.min(Integer.MAX_VALUE,(long)transferredUnits*offer.prosperityExperiencePerItem()/measure.transferStep()));
    }

    static Award calculate(int transferredUnits, boolean generatedDestination,
                           int licensePerItem, int prosperityPerItem) {
        if (transferredUnits <= 0) throw new IllegalArgumentException("Invalid transport experience quantity");
        if (licensePerItem < 0 || prosperityPerItem < 0) throw new IllegalArgumentException("Negative experience rate");
        if (!generatedDestination) return Award.NONE;
        return new Award(transferredUnits, multiply(transferredUnits, licensePerItem),
            multiply(transferredUnits, prosperityPerItem));
    }

    private static boolean isGeneratedDestination(ServerLevel level, String pointId) {
        String id = TradePointIds.normalize(pointId);
        if (level == null || id.isBlank() || !TradePointRegistrationService.isActive(level, id)) return false;
        var instance = TradePointStructureInstanceSavedData.get(level).get(id);
        return instance != null && !instance.structureId().isBlank() && !instance.definitionId().isBlank()
            && instance.dimensionId().equals(level.dimension().location().toString());
    }

    private static int multiply(int units, int rate) {
        return (int)Math.min(Integer.MAX_VALUE, (long) units * rate);
    }
}

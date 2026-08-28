package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.trade.CargoGood;
import cn.or15.cargoverse.trade.CargoClass;

/** Immutable good facts captured when cargo is loaded into a container. */
public record CargoGoodSnapshot(
    String goodId,
    String displayName,
    double unitMass,
    int baseValuePerUnit,
    double licenseExperiencePerUnit,
    double prosperityExperiencePerUnit,
    double baseIntegrity,
    String affixIdsRaw,
    String affixDefinitionsJson
) {
    public static final CargoGoodSnapshot EMPTY = new CargoGoodSnapshot(
        "", "", 0.0D, 0, 0.0D, 0.0D, 0.0D, "", "[]");

    public CargoGoodSnapshot {
        goodId = normalizeGoodId(goodId);
        displayName = safe(displayName);
        unitMass = finite(unitMass);
        baseValuePerUnit = Math.max(0, baseValuePerUnit);
        licenseExperiencePerUnit = finite(licenseExperiencePerUnit);
        prosperityExperiencePerUnit = finite(prosperityExperiencePerUnit);
        baseIntegrity = finite(baseIntegrity);
        affixIdsRaw = safe(affixIdsRaw);
        affixDefinitionsJson = safe(affixDefinitionsJson);
    }

    public boolean isEmpty() { return goodId.isBlank(); }

    public String cargoGood() {
        return CargoGood.normalize(goodId);
    }

    public CargoClass cargoClass() { return CargoGood.cargoClass(goodId); }

    public CargoAffixDefinition affixDefinition(String affixId) {
        return CargoAffixSerialization.find(affixDefinitionsJson, affixId);
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }

    private static String normalizeGoodId(String value) {
        String normalized = CargoGood.normalize(value);
        return CargoGood.NONE.id().equals(normalized) ? "" : normalized;
    }
}

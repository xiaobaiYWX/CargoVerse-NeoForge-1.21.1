package cn.or15.cargoverse.cargo;

import net.minecraft.nbt.CompoundTag;

/** Mutable-in-save cargo contents. Container assets never own cargo affixes directly. */
public record CargoLoad(
    CargoGoodSnapshot good,
    int units,
    double integrity,
    CompoundTag affixState,
    String settlementCurrencyId,
    int acquisitionCost,
    long loadedGameTime,
    String status,
    String invalidReason,
    long statusSinceEpochMillis
) {
    public static final CargoLoad EMPTY = new CargoLoad(
        CargoGoodSnapshot.EMPTY, 0, 0.0D, new CompoundTag(), "", 0, 0L, "active", "", 0L);

    public CargoLoad {
        units = Math.max(0, units);
        good = units <= 0 || good == null || good.isEmpty() ? CargoGoodSnapshot.EMPTY : good;
        integrity = Math.min(good.baseIntegrity(), finite(integrity));
        affixState = affixState == null ? new CompoundTag() : affixState.copy();
        settlementCurrencyId = safe(settlementCurrencyId);
        acquisitionCost = Math.max(0, acquisitionCost);
        loadedGameTime = Math.max(0L, loadedGameTime);
        status = safe(status);
        invalidReason = safe(invalidReason);
        statusSinceEpochMillis = Math.max(0L, statusSinceEpochMillis);
    }

    public boolean isEmpty() {
        return units <= 0 || good.isEmpty();
    }

    public String goodId() { return good.goodId(); }
    public String cargoGood() { return good.cargoGood(); }
    public double maxIntegrity() { return good.baseIntegrity(); }
    public double cargoMass() { return good.unitMass() * units; }
    public int baseBuyPrice() { return safeRound(good.baseValuePerUnit() * (double) units); }
    public int baseSellPrice() { return baseBuyPrice(); }
    public int licenseExperience() { return safeRound(good.licenseExperiencePerUnit() * units); }
    public int tradePointExperience() { return safeRound(good.prosperityExperiencePerUnit() * units); }
    public String currencyId() { return settlementCurrencyId; }
    public String affixIdsRaw() { return good.affixIdsRaw(); }
    public String affixDefinitionsJson() { return good.affixDefinitionsJson(); }
    public String purchaseCurrencyId() { return settlementCurrencyId; }
    public int purchasePrice() { return acquisitionCost; }

    public double integrityRatio() {
        return maxIntegrity() <= 0.0D ? -1.0D : Math.max(0.0D, Math.min(1.0D, integrity / maxIntegrity()));
    }

    public boolean isActive() { return status.isBlank() || "active".equalsIgnoreCase(status); }
    public boolean isInvalid() { return "invalid".equalsIgnoreCase(status); }

    public CargoLoad withIntegrity(double integrity) {
        return new CargoLoad(good, units, integrity, affixState,
            settlementCurrencyId, acquisitionCost, loadedGameTime,
            status, invalidReason, statusSinceEpochMillis);
    }

    public CargoLoad withAffixState(CompoundTag state) {
        return new CargoLoad(good, units, integrity, state, settlementCurrencyId, acquisitionCost, loadedGameTime,
            status, invalidReason, statusSinceEpochMillis);
    }

    public CargoLoad withStatus(String status, String reason) {
        return new CargoLoad(good, units, integrity, affixState, settlementCurrencyId, acquisitionCost, loadedGameTime,
            status, reason, statusSinceEpochMillis);
    }

    public CargoLoad withStatusSince(long epochMillis) {
        return new CargoLoad(good, units, integrity, affixState, settlementCurrencyId, acquisitionCost, loadedGameTime,
            status, invalidReason, epochMillis);
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
    private static int safeRound(double value) {
        return !Double.isFinite(value) || value <= 0.0D ? 0
            : value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.round(value);
    }
}

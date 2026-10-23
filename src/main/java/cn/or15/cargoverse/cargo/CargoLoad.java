package cn.or15.cargoverse.cargo;
import cn.or15.cargoverse.cargo.content.CargoContent;
import cn.or15.cargoverse.cargo.content.CargoIdentity;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
/** Medium-neutral asset envelope. Native identity, amount and frozen rules belong to its content. */
public record CargoLoad(CargoContent content, CompoundTag affixState, int acquisitionCost,
                        String status, String invalidReason, long statusSinceEpochMillis) {
    public static final CargoLoad EMPTY = new CargoLoad(null, new CompoundTag(), 0, "active", "", 0);
    public CargoLoad {
        affixState = affixState == null ? new CompoundTag() : affixState.copy();
        if (acquisitionCost < 0) throw new IllegalArgumentException("Negative cargo acquisition cost");
        if (content != null && (content.amount() <= 0 || affixState.contains("QuarantinedCargoLoad")))
            throw new IllegalArgumentException("Invalid resolved cargo content");
        status = Objects.requireNonNullElse(status, "active");
        invalidReason = Objects.requireNonNullElse(invalidReason, "");
    }
    @Override public CompoundTag affixState() { return affixState.copy(); }
    public boolean isQuarantined() { return affixState.contains("QuarantinedCargoLoad"); }
    public boolean isEmpty() { return content == null && !isQuarantined(); }
    public CargoIdentity identity() {
        if (content == null) throw new IllegalStateException("Unresolved or empty cargo");
        return content.identity();
    }
    public String goodId() { return content == null ? "none" : identity().key().toString(); }
    public String cargoGood() { return goodId(); }
    /** Native amount, not the number of quote/UI steps. */
    public int units() { return content == null ? 0 : content.amount(); }
    public double cargoMass() { return content == null ? 0 : content.cargoMass(); }
    public int capacityIn(CargoContainerSnapshot container) { return content == null ? 0 : content.capacityIn(container); }
    public String displayName() { return content == null ? "" : content.displayName(); }
    public String currencyId() { return "cargoverse:void_byte"; }
    public String settlementCurrencyId() { return currencyId(); }
    public String purchaseCurrencyId() { return currencyId(); }
    public int purchasePrice() { return acquisitionCost; }
    public String affixIdsRaw() { return content == null ? "" : content.transport().affixIdsRaw(); }
    public String affixDefinitionsJson() { return content == null ? "[]" : content.transport().affixDefinitionsJson(); }
    public CargoAffixDefinition affixDefinition(String id) { return CargoAffixSerialization.find(affixDefinitionsJson(), id); }
    public boolean isActive() { return !isInvalid(); }
    public boolean isInvalid() { return "invalid".equals(status); }
    public CargoLoad withContent(CargoContent value) {
        if (value == null) return EMPTY;
        if (content == null || !content.identity().equals(value.identity()) || content.kind() != value.kind()
            || value.amount() > units()) throw new IllegalArgumentException("Cargo growth requires an explicit append operation");
        return new CargoLoad(value, affixState, acquisitionCost,
            status, invalidReason, statusSinceEpochMillis);
    }
    public CargoLoad withAffixState(CompoundTag value) { return new CargoLoad(content, value, acquisitionCost, status, invalidReason, statusSinceEpochMillis); }
    public CargoLoad withStatus(String value, String reason) { return new CargoLoad(content, affixState, acquisitionCost, value, reason, statusSinceEpochMillis); }
    public CargoLoad withStatusSince(long time) { return new CargoLoad(content, affixState, acquisitionCost, status, invalidReason, time); }
}

package cn.or15.cargoverse.cargo;
import cn.or15.cargoverse.cargo.item.ItemCargoLoad;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import cn.or15.cargoverse.cargo.data.ItemCargoOption;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
/** Exact real-item load and frozen transport state; no abstract goods or integrity. */
public record CargoLoad(ItemCargoLoad items, CompoundTag affixState, int acquisitionCost,
                        String status, String invalidReason, long statusSinceEpochMillis) {
    public static final CargoLoad EMPTY = new CargoLoad(null, new CompoundTag(), 0, "active", "", 0);
    public CargoLoad {
        affixState = affixState == null ? new CompoundTag() : affixState.copy();
        if (acquisitionCost < 0) throw new IllegalArgumentException("Negative cargo acquisition cost");
        status = Objects.requireNonNullElse(status, "active");
        invalidReason = Objects.requireNonNullElse(invalidReason, "");
    }
    @Override public CompoundTag affixState() { return affixState.copy(); }
    public boolean isQuarantined() { return affixState.contains("QuarantinedItemLoad"); }
    public boolean isEmpty() { return items == null && !isQuarantined(); }
    public ItemCargoIdentity identity() {
        if (items == null) throw new IllegalStateException("Empty item cargo");
        return items.payload().identity();
    }
    public String goodId() { return items == null ? "none" : identity().key().toString(); }
    public String cargoGood() { return goodId(); }
    public int units() { return items == null ? 0 : items.payload().count(); }
    public double cargoMass() { return items == null ? 0 : items.cargoMass(); }
    public String currencyId() { return "cargoverse:void_byte"; }
    public String settlementCurrencyId() { return currencyId(); }
    public String purchaseCurrencyId() { return currencyId(); }
    public int purchasePrice() { return acquisitionCost; }
    public String affixIdsRaw() { return items == null ? "" : items.transport().affixIdsRaw(); }
    public String affixDefinitionsJson() { return items == null ? "[]" : items.transport().affixDefinitionsJson(); }
    public CargoAffixDefinition affixDefinition(String id) { return CargoAffixSerialization.find(affixDefinitionsJson(), id); }
    public ItemCargoOption option() { return CargoDataReloadListener.INSTANCE.get().option(identity(), items.transport()); }
    public boolean isActive() { return !isInvalid(); }
    public boolean isInvalid() { return "invalid".equals(status); }
    public CargoLoad withItems(ItemCargoLoad value) {
        if (value == null) return EMPTY;
        if (items == null || !items.payload().identity().equals(value.payload().identity())
            || value.payload().count() > units()) throw new IllegalArgumentException("Cargo growth requires an explicit append operation");
        return new CargoLoad(value, affixState, acquisitionCost,
            status, invalidReason, statusSinceEpochMillis);
    }
    public CargoLoad withAffixState(CompoundTag value) { return new CargoLoad(items, value, acquisitionCost, status, invalidReason, statusSinceEpochMillis); }
    public CargoLoad withStatus(String value, String reason) { return new CargoLoad(items, affixState, acquisitionCost, value, reason, statusSinceEpochMillis); }
    public CargoLoad withStatusSince(long time) { return new CargoLoad(items, affixState, acquisitionCost, status, invalidReason, time); }
}

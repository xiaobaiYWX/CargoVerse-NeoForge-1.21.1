package cn.or15.cargoverse.trade.resource;

import cn.or15.cargoverse.cargo.content.CargoIdentity;
import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

/**
 * Native quotation identity dispatch. Unsupported representations are rejected, never looked up as
 * items.
 */
final class CargoQuoteIdentities {
    static CargoIdentity decode(JsonObject row, String context) {
        var kind =
                row.has("type")
                        ? CargoKind.require(CargoDataJson.requiredString(row, "type", context))
                        : CargoKind.SOLID;
        if (kind == CargoKind.LIVING) {
            if (row.has("item") || row.has("fluid") || row.has("components"))
                throw new IllegalArgumentException("Living quotes use species only");
            return new cn.or15.cargoverse.cargo.entity.LivingCargoIdentity(
                    CargoDataJson.requiredResourceLocation(row, "entity", context));
        }
        if (row.has("entity")) throw new IllegalArgumentException("Mixed native quote registries");
        if (kind == CargoKind.LIQUID ? row.has("item") : row.has("fluid"))
            throw new IllegalArgumentException("Mixed native quote registries");
        var id =
                CargoDataJson.requiredResourceLocation(
                        row, kind == CargoKind.LIQUID ? "fluid" : "item", context);
        var encoded =
                JsonOps.INSTANCE.convertTo(
                        NbtOps.INSTANCE, CargoDataJson.optionalObject(row, "components", context));
        if (!(encoded instanceof CompoundTag components))
            throw new IllegalArgumentException("Invalid quote components");
        return kind == CargoKind.LIQUID
                ? new cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity(id, components)
                : new ItemCargoIdentity(id, components);
    }

    static CargoIdentity validate(CargoIdentity identity, CargoDataSet cargo) {
        if (identity instanceof ItemCargoIdentity item) {
            var canonical =
                    ItemCargoIdentity.capture(item.restore(cargo.registries()), cargo.registries());
            cargo.registerIdentity(canonical);
            return canonical;
        }
        if (identity instanceof cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity fluid) {
            var canonical =
                    cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity.capture(
                            fluid.restore(cargo.registries()), cargo.registries());
            return cargo.registerFluid(canonical);
        }
        if (identity instanceof cn.or15.cargoverse.cargo.entity.LivingCargoIdentity living) {
            if (!net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(
                            living.entityType())
                    || cargo.entityProperties(living.entityType()).isEmpty())
                throw new IllegalArgumentException(
                        "Unsupported quote species: " + living.entityType());
            return living;
        }
        throw new IllegalArgumentException(
                "Quote identity not implemented: " + identity.kind().id());
    }

    static void requireStockProjection(CargoIdentity identity) {
        if (!(identity instanceof cn.or15.cargoverse.cargo.entity.LivingCargoIdentity)
                && !(identity instanceof ItemCargoIdentity)
                && !(identity instanceof cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity))
            throw new IllegalArgumentException(
                    "Station stock projection not implemented for " + identity.kind().id());
    }

    private CargoQuoteIdentities() {}
}

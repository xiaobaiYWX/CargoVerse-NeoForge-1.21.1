package cn.or15.cargoverse.trade;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Runtime view of the sales.cargo_pool section embedded in a trade point definition.
 *
 * <p>There is deliberately no standalone JSON parser or reload listener. The
 * only supported data entry point is
 * {@code data/<namespace>/trade_points/type/<category>/*.json}.</p>
 */
public record CargoSaleDefinition(ResourceLocation id, List<CargoEntry> cargo) {
    public CargoSaleDefinition {
        cargo = cargo == null ? List.of() : List.copyOf(cargo);
    }

    public record CargoEntry(
        String cargoDefinitionId,
        int weight,
        boolean alwaysAvailable,
        int requiredProsperity
    ) {
    }
}

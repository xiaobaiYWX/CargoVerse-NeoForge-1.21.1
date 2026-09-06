package cn.or15.cargoverse.locator;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;

/** Human-readable, deterministic identifier derived from type, dimension and block coordinates. */
public record CargoLocatorId(CargoLocatorType type, ResourceLocation dimension,
                             BlockPos pos) {
    public static final int MAX_LENGTH = 192;
    public static final int MAX_BINDING_TEXT_LENGTH = 4096;

    public CargoLocatorId {
        type = type == null ? CargoLocatorType.LOADING : type;
        dimension = dimension == null ? ResourceLocation.withDefaultNamespace(
            "overworld") : dimension;
        pos = pos == null ? BlockPos.ZERO : pos.immutable();
    }

    public static CargoLocatorId at(ServerLevel level, CargoLocatorType type,
                                    BlockPos pos) {
        return new CargoLocatorId(type, level.dimension().location(), pos);
    }

    public String value() {
        return this.type.idPrefix() + '|' + this.dimension + '|'
            + this.pos.getX() + '|' + this.pos.getY() + '|' + this.pos.getZ();
    }

    public static Optional<CargoLocatorId> parse(String value) {
        if (value == null || value.isBlank() || value.length() > MAX_LENGTH) {
            return Optional.empty();
        }
        String[] parts = value.trim().split("\\|", -1);
        if (parts.length != 5) return Optional.empty();
        try {
            ResourceLocation dimension = ResourceLocation.tryParse(parts[1]);
            if (dimension == null) return Optional.empty();
            CargoLocatorType type = CargoLocatorType.fromSerialized(parts[0]);
            if (!type.idPrefix().equals(parts[0])) return Optional.empty();
            return Optional.of(new CargoLocatorId(type, dimension,
                new BlockPos(Integer.parseInt(parts[2]),
                    Integer.parseInt(parts[3]), Integer.parseInt(parts[4]))));
        } catch (RuntimeException ignored) {
            return Optional.empty();
        }
    }
}

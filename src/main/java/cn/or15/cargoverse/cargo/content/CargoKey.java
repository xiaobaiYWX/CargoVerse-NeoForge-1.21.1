package cn.or15.cargoverse.cargo.content;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/** A selector is unique only within its cargo kind. The full native identity remains authoritative. */
public record CargoKey(CargoKind kind, ResourceLocation selector) {
    public CargoKey { Objects.requireNonNull(kind); Objects.requireNonNull(selector); }
}

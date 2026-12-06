package cn.or15.cargoverse.cargo.entity;

import cn.or15.cargoverse.cargo.content.*;
import net.minecraft.resources.ResourceLocation;

/** Species identity only. Individual variants and UUIDs live in the payload. */
public record LivingCargoIdentity(ResourceLocation entityType) implements CargoIdentity {
    public LivingCargoIdentity { java.util.Objects.requireNonNull(entityType); }
    public CargoKind kind() { return CargoKind.LIVING; }
    public ResourceLocation key() { return CargoSelectors.living(entityType); }
}

package cn.or15.cargoverse.cargo.content;

import net.minecraft.resources.ResourceLocation;

/** Exact native identity, independent of quantity, transport conditions and station prices. */
public interface CargoIdentity {
    CargoKind kind();
    ResourceLocation key();
    default CargoKey typedKey() { return new CargoKey(kind(), key()); }
}

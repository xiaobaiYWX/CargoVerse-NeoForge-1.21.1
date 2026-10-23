package cn.or15.cargoverse.cargo.fluid;

import java.util.Objects;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;

/** Exact persistent fluid variant. Amount, transport rules and market prices are not identity. */
public final class FluidCargoIdentity implements cn.or15.cargoverse.cargo.content.CargoIdentity {
    public static final int MAX_COMPONENT_BYTES = 65_536;
    private final ResourceLocation fluidId;
    private final CompoundTag components;

    public FluidCargoIdentity(ResourceLocation fluidId, CompoundTag components) {
        this.fluidId = Objects.requireNonNull(fluidId, "fluidId");
        if (fluidId.equals(ResourceLocation.withDefaultNamespace("empty"))) {
            throw new IllegalArgumentException("Empty fluid cannot be cargo");
        }
        Objects.requireNonNull(components, "components");
        if (components.sizeInBytes() > MAX_COMPONENT_BYTES) {
            throw new IllegalArgumentException("Cargo fluid components exceed size limit");
        }
        this.components = components.copy();
    }

    public static FluidCargoIdentity capture(FluidStack stack, HolderLookup.Provider registries) {
        if (stack.isEmpty()) throw new IllegalArgumentException("Empty fluid");
        if(stack.getFluidHolder().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.FLUID,ResourceLocation.parse("c:gaseous"))))
            throw new IllegalArgumentException("Gaseous fluid requires gas transport");
        Tag encoded = FluidStack.fixedAmountCodec(1).encodeStart(
            registries.createSerializationContext(NbtOps.INSTANCE), stack.copyWithAmount(1)).getOrThrow();
        if (!(encoded instanceof CompoundTag template)) {
            throw new IllegalArgumentException("Fluid template is not a compound");
        }
        ResourceLocation id = ResourceLocation.parse(template.getString("id"));
        var identity = new FluidCargoIdentity(id, template.getCompound("components"));
        if (!FluidStack.isSameFluidSameComponents(stack, identity.restore(registries))) {
            throw new IllegalArgumentException("Cargo fluid components cannot round-trip losslessly");
        }
        return identity;
    }

    public ResourceLocation fluidId() { return fluidId; }
    @Override public cn.or15.cargoverse.cargo.content.CargoKind kind() { return cn.or15.cargoverse.cargo.content.CargoKind.LIQUID; }
    public CompoundTag components() { return components.copy(); }

    /** Stable selector; components, not this digest, remain the authoritative identity. */
    public ResourceLocation key() {
        var base = cn.or15.cargoverse.cargo.content.CargoSelectors.fluid(fluidId);
        if (components.isEmpty()) return base;
        try {
            byte[] hash = java.security.MessageDigest.getInstance("SHA-256")
                .digest(canonical(components).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return ResourceLocation.fromNamespaceAndPath(base.getNamespace(),
                base.getPath() + "/variant/" + java.util.HexFormat.of().formatHex(hash));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static String canonical(Tag tag) {
        if (tag instanceof CompoundTag compound) {
            return compound.getAllKeys().stream().sorted()
                .map(key -> key.length() + ":" + key + canonical(compound.get(key)))
                .collect(java.util.stream.Collectors.joining(",", "{", "}"));
        }
        if (tag instanceof net.minecraft.nbt.ListTag list) {
            return list.stream().map(FluidCargoIdentity::canonical)
                .collect(java.util.stream.Collectors.joining(",", "[", "]"));
        }
        return tag.getId() + ":" + tag;
    }

    /** Strict decode: unknown fluids/components never fall back to an empty or plain fluid. */
    public FluidStack restore(HolderLookup.Provider registries) {
        CompoundTag template = new CompoundTag();
        template.putString("id", fluidId.toString());
        template.put("components", components.copy());
        FluidStack stack = FluidStack.fixedAmountCodec(1).parse(
            registries.createSerializationContext(NbtOps.INSTANCE), template).getOrThrow();
        if (stack.isEmpty()) throw new IllegalArgumentException("Empty fluid");
        return stack.copyWithAmount(1);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof FluidCargoIdentity identity
            && fluidId.equals(identity.fluidId) && components.equals(identity.components);
    }

    @Override
    public int hashCode() { return Objects.hash(fluidId, components); }
}

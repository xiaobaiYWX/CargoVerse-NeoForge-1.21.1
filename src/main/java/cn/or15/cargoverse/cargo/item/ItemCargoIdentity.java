package cn.or15.cargoverse.cargo.item;

import java.util.Objects;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Exact persistent item variant. Count, transport rules and market prices are not identity. */
public final class ItemCargoIdentity implements cn.or15.cargoverse.cargo.content.CargoIdentity {
    public static final int MAX_COMPONENT_BYTES = 65_536;
    private final ResourceLocation itemId;
    private final CompoundTag components;

    public ItemCargoIdentity(ResourceLocation itemId, CompoundTag components) {
        this.itemId = Objects.requireNonNull(itemId, "itemId");
        if (itemId.equals(ResourceLocation.withDefaultNamespace("air"))) {
            throw new IllegalArgumentException("Air cannot be cargo");
        }
        Objects.requireNonNull(components, "components");
        if (components.sizeInBytes() > MAX_COMPONENT_BYTES) {
            throw new IllegalArgumentException("Cargo item components exceed size limit");
        }
        this.components = components.copy();
    }

    public static ItemCargoIdentity capture(ItemStack stack, HolderLookup.Provider registries) {
        ItemCargoAdmission.requirePackable(stack);
        Tag encoded = ItemStack.SINGLE_ITEM_CODEC.encodeStart(
            registries.createSerializationContext(NbtOps.INSTANCE), stack.copyWithCount(1)).getOrThrow();
        if (!(encoded instanceof CompoundTag template)) {
            throw new IllegalArgumentException("Item template is not a compound");
        }
        ResourceLocation id = ResourceLocation.parse(template.getString("id"));
        var identity = new ItemCargoIdentity(id, template.getCompound("components"));
        if (!ItemStack.isSameItemSameComponents(stack, identity.restore(registries))) {
            throw new IllegalArgumentException("Cargo item components cannot round-trip losslessly");
        }
        return identity;
    }

    public ResourceLocation itemId() { return itemId; }
    @Override public cn.or15.cargoverse.cargo.content.CargoKind kind() { return cn.or15.cargoverse.cargo.content.CargoKind.SOLID; }
    public CompoundTag components() { return components.copy(); }

    /** Stable selector; components, not this digest, remain the authoritative identity. */
    public ResourceLocation key() {
        if (components.isEmpty()) return itemId;
        try {
            byte[] hash = java.security.MessageDigest.getInstance("SHA-256")
                .digest(canonical(components).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return ResourceLocation.fromNamespaceAndPath(itemId.getNamespace(),
                itemId.getPath() + "/variant/" + java.util.HexFormat.of().formatHex(hash));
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
            return list.stream().map(ItemCargoIdentity::canonical)
                .collect(java.util.stream.Collectors.joining(",", "[", "]"));
        }
        return tag.getId() + ":" + tag;
    }

    /** Strict decode: unknown items/components never fall back to an empty or plain item. */
    public ItemStack restore(HolderLookup.Provider registries) {
        CompoundTag template = new CompoundTag();
        template.putString("id", itemId.toString());
        template.put("components", components.copy());
        ItemStack stack = ItemStack.STRICT_SINGLE_ITEM_CODEC.parse(
            registries.createSerializationContext(NbtOps.INSTANCE), template).getOrThrow();
        ItemCargoAdmission.requirePackable(stack);
        return stack.copyWithCount(1);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof ItemCargoIdentity identity
            && itemId.equals(identity.itemId) && components.equals(identity.components);
    }

    @Override
    public int hashCode() { return Objects.hash(itemId, components); }
}

package cn.or15.cargoverse.cargo.item;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;

/** One exact variant with integer item count, independent of an item's maximum stack size. */
public record ItemCargoPayload(ItemCargoIdentity identity, int count) {
    public ItemCargoPayload {
        Objects.requireNonNull(identity, "identity");
        if (count <= 0) throw new IllegalArgumentException("Cargo count must be positive");
    }

    public static ItemCargoPayload capture(ItemStack stack, HolderLookup.Provider registries) {
        return new ItemCargoPayload(ItemCargoIdentity.capture(stack, registries), stack.getCount());
    }

    public ItemCargoPayload append(ItemCargoPayload incoming) {
        Objects.requireNonNull(incoming, "incoming");
        if (!identity.equals(incoming.identity)) throw new IllegalArgumentException("Different cargo variants");
        return new ItemCargoPayload(identity, Math.addExact(count, incoming.count));
    }

    public Optional<ItemCargoPayload> remove(int amount) {
        if (amount < 0 || amount > count) throw new IllegalArgumentException("Invalid cargo withdrawal");
        return amount == count ? Optional.empty() : Optional.of(new ItemCargoPayload(identity, count - amount));
    }

    public Optional<ItemCargoPayload> damage(int fixedItemCount) {
        if (fixedItemCount < 0) throw new IllegalArgumentException("Negative cargo damage");
        return remove(Math.min(count, fixedItemCount));
    }

    /** Creates at most one legal output stack; callers remove only what their buffer accepted. */
    public ItemStack outputStack(HolderLookup.Provider registries, int requested) {
        if (requested <= 0 || requested > count) throw new IllegalArgumentException("Invalid output amount");
        ItemStack template = identity.restore(registries);
        return template.copyWithCount(Math.min(requested, template.getMaxStackSize()));
    }
}

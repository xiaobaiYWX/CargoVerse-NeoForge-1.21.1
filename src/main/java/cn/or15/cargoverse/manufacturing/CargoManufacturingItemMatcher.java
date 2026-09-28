package cn.or15.cargoverse.manufacturing;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Plans and applies one whole recipe against a player's 36 carried slots. */
public final class CargoManufacturingItemMatcher {
    private static final int[] SLOT_ORDER = slotOrder();

    private CargoManufacturingItemMatcher() {
    }

    public static Assessment assess(ServerPlayer player,
                                    CargoManufacturingPlatformDefinition.Recipe recipe) {
        if (player == null) return Assessment.UNAVAILABLE;
        List<SlotStack> slots = new ArrayList<>(SLOT_ORDER.length);
        for (int slot : SLOT_ORDER) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (isConsumable(stack)) slots.add(new SlotStack(slot, stack.copy()));
        }
        return assess(slots, recipe);
    }

    /** Pure entry point used by tests and by future non-player inventory adapters. */
    public static Assessment assess(List<SlotStack> input,
                                    CargoManufacturingPlatformDefinition.Recipe recipe) {
        if (recipe == null) return Assessment.UNAVAILABLE;
        List<SlotStack> slots = (input == null ? List.<SlotStack>of() : input)
            .stream().filter(slot -> slot != null && isConsumable(slot.stack()))
            .sorted(Comparator.comparingInt(slot -> slotPriority(slot.slot())))
            .toList();
        var allocation = CargoManufacturingAllocationSolver.solve(slots,
            recipe.itemCosts());
        List<Debit> debits = new ArrayList<>(allocation.debits());
        debits.sort(Comparator.comparingInt((Debit debit) ->
                slotPriority(debit.slot()))
            .thenComparingInt(Debit::costIndex));
        return new Assessment(allocation.sufficient(),
            allocation.requirements(), debits, fingerprint(recipe, debits));
    }

    public static Receipt consume(ServerPlayer player, Assessment assessment) {
        if (player == null || assessment == null || !assessment.sufficient()) {
            return Receipt.failure();
        }
        Map<Integer, ItemStack> removals = new LinkedHashMap<>();
        for (Debit debit : assessment.debits()) {
            removals.merge(debit.slot(), debit.stack().copy(),
                (left, right) -> {
                    if (!ItemStack.isSameItemSameComponents(left, right)) {
                        throw new IllegalStateException(
                            "One inventory slot cannot pay with two item types");
                    }
                    left.grow(right.getCount());
                    return left;
                });
        }
        for (var entry : removals.entrySet()) {
            ItemStack current = player.getInventory().getItem(entry.getKey());
            ItemStack required = entry.getValue();
            if (!isConsumable(current)
                || !ItemStack.isSameItemSameComponents(current, required)
                || current.getCount() < required.getCount()) {
                return Receipt.failure();
            }
        }
        List<Removed> removed = new ArrayList<>();
        for (var entry : removals.entrySet()) {
            int slot = entry.getKey();
            ItemStack amount = entry.getValue();
            ItemStack current = player.getInventory().getItem(slot);
            current.shrink(amount.getCount());
            removed.add(new Removed(slot, amount.copy()));
        }
        player.getInventory().setChanged();
        return Receipt.success(player, removed);
    }

    public static boolean isConsumable(ItemStack stack) {
        return stack != null && !stack.isEmpty()
            && stack.isComponentsPatchEmpty()
            && !stack.getItem().hasCraftingRemainingItem(stack);
    }

    private static String fingerprint(
        CargoManufacturingPlatformDefinition.Recipe recipe,
        List<Debit> debits) {
        StringBuilder value = new StringBuilder(recipe.id());
        debits.forEach(debit -> value.append('|').append(debit.slot())
            .append(':').append(BuiltInRegistries.ITEM.getKey(
                debit.stack().getItem())).append(':')
            .append(debit.stack().getCount()).append('@')
            .append(debit.costIndex()));
        return value.toString();
    }

    private static int[] slotOrder() {
        int[] result = new int[36];
        int index = 0;
        for (int slot = 9; slot < 36; slot++) result[index++] = slot;
        for (int slot = 0; slot < 9; slot++) result[index++] = slot;
        return result;
    }

    private static int slotPriority(int slot) {
        return slot >= 9 && slot < 36 ? slot - 9
            : slot >= 0 && slot < 9 ? 27 + slot : 1000 + slot;
    }

    public record SlotStack(int slot, ItemStack stack) {
        public SlotStack {
            stack = stack == null ? ItemStack.EMPTY : stack.copy();
        }
    }

    public record Debit(int slot, int costIndex, ItemStack stack) {
        public Debit {
            stack = stack == null ? ItemStack.EMPTY : stack.copy();
        }
    }

    public record Requirement(int index,
                              CargoManufacturingPlatformDefinition.Ingredient ingredient,
                              int required, int available, int allocated) {
        public int missing() {
            return Math.max(0, required - allocated);
        }

        public ResourceLocation representative() {
            return ingredient.representative();
        }
    }

    public record Assessment(boolean sufficient,
                             List<Requirement> requirements,
                             List<Debit> debits,
                             String fingerprint) {
        private static final Assessment UNAVAILABLE = new Assessment(false,
            List.of(), List.of(), "");

        public Assessment {
            requirements = List.copyOf(requirements == null
                ? List.of() : requirements);
            debits = List.copyOf(debits == null ? List.of() : debits);
            fingerprint = fingerprint == null ? "" : fingerprint;
        }

        public Map<ResourceLocation, Integer> selectedItems() {
            Map<ResourceLocation, Integer> result = new LinkedHashMap<>();
            for (Debit debit : debits) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(
                    debit.stack().getItem());
                if (id != null) result.merge(id, debit.stack().getCount(),
                    Integer::sum);
            }
            return Map.copyOf(result);
        }
    }

    public static final class Receipt {
        private static final Receipt FAILED = new Receipt(null, List.of(), false);
        private final ServerPlayer player;
        private final List<Removed> removed;
        private final boolean success;
        private boolean closed;

        private Receipt(ServerPlayer player, List<Removed> removed,
                        boolean success) {
            this.player = player;
            this.removed = List.copyOf(removed);
            this.success = success;
        }

        private static Receipt success(ServerPlayer player,
                                       List<Removed> removed) {
            return new Receipt(player, removed, true);
        }

        public static Receipt failure() {
            return FAILED;
        }

        public boolean success() {
            return success;
        }

        public void complete() {
            closed = true;
        }

        public void restore() {
            if (closed || !success || player == null) return;
            closed = true;
            for (int index = removed.size() - 1; index >= 0; index--) {
                Removed entry = removed.get(index);
                ItemStack current = player.getInventory().getItem(entry.slot());
                if (current.isEmpty()) {
                    player.getInventory().setItem(entry.slot(),
                        entry.stack().copy());
                } else if (ItemStack.isSameItemSameComponents(current,
                    entry.stack())) {
                    current.grow(entry.stack().getCount());
                } else {
                    throw new IllegalStateException(
                        "Unable to restore manufacturing material at slot "
                            + entry.slot() + ": expected " + entry.stack()
                            + ", found " + current);
                }
            }
            player.getInventory().setChanged();
        }
    }

    private record Removed(int slot, ItemStack stack) {
    }

}

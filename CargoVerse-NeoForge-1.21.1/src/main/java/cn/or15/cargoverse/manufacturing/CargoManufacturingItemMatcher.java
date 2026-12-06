package cn.or15.cargoverse.manufacturing;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Pure whole-recipe allocation against numbered external-container slots. */
public final class CargoManufacturingItemMatcher {

    private CargoManufacturingItemMatcher() {}

    /** The caller owns extraction and rollback; this method only builds an allocation plan. */
    public static Assessment assess(
            List<SlotStack> input, CargoManufacturingRecipes.Materials recipe) {
        if (recipe == null) return Assessment.UNAVAILABLE;
        List<SlotStack> slots =
                (input == null ? List.<SlotStack>of() : input)
                        .stream()
                                .filter(slot -> slot != null && isConsumable(slot.stack()))
                                .sorted(Comparator.comparingInt(slot -> slot.slot()))
                                .toList();
        var allocation = CargoManufacturingAllocationSolver.solve(slots, recipe.itemCosts());
        List<Debit> debits = new ArrayList<>(allocation.debits());
        debits.sort(
                Comparator.comparingInt((Debit debit) -> debit.slot())
                        .thenComparingInt(Debit::costIndex));
        return new Assessment(allocation.sufficient(), allocation.requirements(), debits);
    }

    public static boolean isConsumable(ItemStack stack) {
        return stack != null
                && !stack.isEmpty()
                && stack.isComponentsPatchEmpty()
                && !stack.getItem().hasCraftingRemainingItem(stack);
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

    public record Requirement(
            int index,
            CargoManufacturingPlatformDefinition.Ingredient ingredient,
            int required,
            int available,
            int allocated) {
        public int missing() {
            return Math.max(0, required - allocated);
        }

        public ResourceLocation representative() {
            return ingredient.representative();
        }
    }

    public record Assessment(
            boolean sufficient, List<Requirement> requirements, List<Debit> debits) {
        private static final Assessment UNAVAILABLE = new Assessment(false, List.of(), List.of());

        public Assessment {
            requirements = List.copyOf(requirements == null ? List.of() : requirements);
            debits = List.copyOf(debits == null ? List.of() : debits);
        }
    }
}

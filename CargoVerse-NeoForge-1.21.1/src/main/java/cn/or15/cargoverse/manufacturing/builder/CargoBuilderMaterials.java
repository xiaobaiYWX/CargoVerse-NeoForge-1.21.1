package cn.or15.cargoverse.manufacturing.builder;

import cn.or15.cargoverse.block.CargoBuilderBlock;
import cn.or15.cargoverse.blockentity.CargoBuilderBlockEntity;
import cn.or15.cargoverse.manufacturing.CargoManufacturingItemMatcher;
import cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes;

import net.minecraft.core.SectionPos;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.*;

/** Read adjacent native inventory; transfer only the planned recipe into construction escrow. */
public final class CargoBuilderMaterials {
    /** Refund to the original supply position, never scan other nearby containers. */
    public static void refundEscrow(CargoBuilderBlockEntity be, net.minecraft.nbt.CompoundTag job) {
        IItemHandler target = null;
        try {
            if (job.contains("SupplyPos")) {
                var pos = net.minecraft.core.BlockPos.of(job.getLong("SupplyPos"));
                var face = net.minecraft.core.Direction.byName(job.getString("SupplyFace"));
                if (face != null && be.getLevel().hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())))
                    target = be.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, face);
            }
        } catch (RuntimeException error) {
            cn.or15.cargoverse.CargoVerseMod.LOGGER.error(
                    "Builder timeout supply lookup failed", error);
        }
        var materials = job.getList("Materials", Tag.TAG_COMPOUND);
        for (int i = 0; i < materials.size(); i++) {
            var left =
                    ItemStack.parseOptional(
                            be.getLevel().registryAccess(), materials.getCompound(i));
            if (target != null) {
                try {
                    for (int slot = 0;
                            slot < Math.min(4096, target.getSlots()) && !left.isEmpty();
                            slot++) left = target.insertItem(slot, left, false);
                } catch (RuntimeException error) {
                    cn.or15.cargoverse.CargoVerseMod.LOGGER.error(
                            "Builder timeout material return failed", error);
                }
            }
            if (!left.isEmpty()) Block.popResource(be.getLevel(), be.getBlockPos(), left);
        }
    }

    public static IItemHandler source(CargoBuilderBlockEntity be) {
        var level = be.getLevel();
        if (level == null || level.isClientSide) return null;
        var front = be.getBlockState().getValue(CargoBuilderBlock.FACING);
        var pos = be.getBlockPos().relative(front.getOpposite());
        if (!level.hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()))) return null;
        return level.getCapability(Capabilities.ItemHandler.BLOCK, pos, front);
    }

    public static CargoManufacturingRecipes.Recipe recipe(CargoBuilderBlockEntity be) {
        var blueprint = be.inputs.getItem(0);
        if (be.busy()) {
            var job = be.job();
            if (job != null)
                blueprint =
                        ItemStack.parseOptional(
                                be.getLevel().registryAccess(), job.getCompound("Blueprint"));
        }
        return CargoManufacturingRecipes.INSTANCE.get(CargoBlueprints.recipe(blueprint));
    }

    public static CargoManufacturingItemMatcher.Assessment assess(CargoBuilderBlockEntity be) {
        var rows = new ArrayList<CargoManufacturingItemMatcher.SlotStack>();
        if (be.busy()) {
            var j = be.job();
            if (j != null) {
                var items = j.getList("Materials", Tag.TAG_COMPOUND);
                for (int i = 0; i < items.size(); i++)
                    rows.add(
                            new CargoManufacturingItemMatcher.SlotStack(
                                    i,
                                    ItemStack.parseOptional(
                                            be.getLevel().registryAccess(), items.getCompound(i))));
            }
        } else {
            var handler = source(be);
            if (handler != null)
                for (int i = 0; i < Math.min(4096, handler.getSlots()); i++)
                    rows.add(
                            new CargoManufacturingItemMatcher.SlotStack(
                                    i,
                                    handler.extractItem(
                                            i, handler.getStackInSlot(i).getCount(), true)));
        }
        var recipe = recipe(be);
        return CargoManufacturingItemMatcher.assess(
                rows, recipe == null ? null : recipe.materials());
    }

    /** Verify extraction before mutation; compensate actual partial withdrawals on refusal. */
    public static boolean take(
            CargoBuilderBlockEntity be,
            IItemHandler source,
            CargoManufacturingItemMatcher.Assessment plan) {
        if (source == null || !plan.sufficient()) return false;
        var needs = new LinkedHashMap<Integer, ItemStack>();
        for (var debit : plan.debits())
            needs.merge(
                    debit.slot(),
                    debit.stack().copy(),
                    (a, b) -> {
                        a.grow(b.getCount());
                        return a;
                    });
        for (var row : needs.entrySet()) {
            var got = source.extractItem(row.getKey(), row.getValue().getCount(), true);
            if (!same(got, row.getValue())) return false;
        }
        var removed = new LinkedHashMap<Integer, ItemStack>();
        try {
            for (var row : needs.entrySet()) {
                var got = source.extractItem(row.getKey(), row.getValue().getCount(), false);
                if (!got.isEmpty()) removed.put(row.getKey(), got.copy());
                if (!same(got, row.getValue())) {
                    restore(be, source, removed);
                    return false;
                }
            }
            return true;
        } catch (RuntimeException failure) {
            restore(be, source, removed);
            cn.or15.cargoverse.CargoVerseMod.LOGGER.error(
                    "Builder material withdrawal failed", failure);
            return false;
        }
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return a.getCount() == b.getCount() && ItemStack.isSameItemSameComponents(a, b);
    }

    private static void restore(
            CargoBuilderBlockEntity be, IItemHandler source, Map<Integer, ItemStack> removed) {
        for (var row : removed.entrySet()) {
            var left = row.getValue();
            try {
                left = source.insertItem(row.getKey(), left, false);
                for (int i = 0; i < Math.min(4096, source.getSlots()) && !left.isEmpty(); i++)
                    if (i != row.getKey()) left = source.insertItem(i, left, false);
            } catch (RuntimeException failure) {
                cn.or15.cargoverse.CargoVerseMod.LOGGER.error(
                        "Builder material return failed", failure);
            }
            if (!left.isEmpty()) Block.popResource(be.getLevel(), be.getBlockPos(), left);
        }
    }

    private CargoBuilderMaterials() {}
}

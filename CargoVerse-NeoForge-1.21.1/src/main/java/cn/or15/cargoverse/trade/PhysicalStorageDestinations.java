package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.entity.LivingCargoEntity;
import cn.or15.cargoverse.cargo.entity.LivingCargoIdentity;
import cn.or15.cargoverse.playertrade.PlayerTradeStorageAccess.EnclosureStorage;
import cn.or15.cargoverse.playertrade.TankFluidTransfer;
import cn.or15.cargoverse.playertrade.VaultItemTransfer;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import static cn.or15.cargoverse.trade.PhysicalTransfer.Admission.accept;
import static cn.or15.cargoverse.trade.PhysicalTransfer.Admission.reject;
import static cn.or15.cargoverse.trade.PhysicalTransfer.Status.*;

/** Native receivers that can be fed by a cargo container or any other physical source. */
public final class PhysicalStorageDestinations {
    private PhysicalStorageDestinations() {}

    public static PhysicalTransfer.Destination<ItemStack> items(Supplier<IItemHandler> storage) {
        return (stock, requested, existingOnly) -> {
            var handler = storage.get();
            if (handler == null || handler.getSlots() == 0) return reject(DESTINATION_UNAVAILABLE);
            var sample = stock.payload();
            if (existingOnly && !hasMatchingStock(handler, sample)) return reject(STOCK_REQUIRED);
            int accepted = VaultItemTransfer.insertable(handler, sample, requested);
            if (accepted == 0) return reject(NO_SPACE);
            return accept(accepted, journal -> {
                var receipt = VaultItemTransfer.execute(handler, sample, accepted, true);
                journal.addCompensation("physical.item_storage", receipt::rollback);
                journal.afterCommit(receipt::complete);
            });
        };
    }

    private static boolean hasMatchingStock(IItemHandler storage, ItemStack sample) {
        for (int slot = 0; slot < storage.getSlots(); slot++) {
            if (ItemStack.isSameItemSameComponents(storage.getStackInSlot(slot), sample)) return true;
        }
        return false;
    }

    public static PhysicalTransfer.Destination<FluidStack> fluids(Supplier<List<IFluidHandler>> storage) {
        return (stock, requested, existingOnly) -> {
            var handlers = storage.get();
            if (handlers.isEmpty()) return reject(DESTINATION_UNAVAILABLE);
            var sample = stock.payload();
            if (existingOnly && !TankFluidTransfer.hasMatchingStock(handlers, sample)) return reject(STOCK_REQUIRED);
            int accepted = TankFluidTransfer.insertable(handlers, sample, requested);
            if (accepted == 0) return reject(NO_SPACE);
            return accept(accepted, journal -> {
                var receipt = TankFluidTransfer.execute(handlers, sample, accepted, true);
                journal.addCompensation("physical.fluid_storage", receipt::rollback);
                journal.afterCommit(receipt::complete);
            });
        };
    }

    /** The payload lists exactly which individuals may move, in withdrawal order. */
    public static PhysicalTransfer.Destination<List<LivingCargoEntity>> enclosures(
            ServerLevel level, Supplier<List<EnclosureStorage>> storage) {
        return (stock, requested, existingOnly) -> {
            var targets = storage.get();
            if (targets.isEmpty()) return reject(DESTINATION_UNAVAILABLE);
            var species = ((LivingCargoIdentity) stock.identity()).entityType();
            if (existingOnly && !EnclosureCargoRelease.hasSpecies(level, targets, species)) return reject(STOCK_REQUIRED);
            var plan = EnclosureCargoRelease.plan(level, targets, stock.payload().subList(0, requested), individual -> true);
            if (plan.releases().isEmpty())
                return reject("living_enclosure_full".equals(plan.reason()) ? NO_SPACE : BLOCKED);
            return accept(plan.releases().size(), EnclosureCargoRelease.placement(level, plan.releases()));
        };
    }
}

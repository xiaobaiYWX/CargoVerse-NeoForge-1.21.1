package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.AutomaticCargoMachineBlockEntity;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.entity.LivingCargoEntity;
import cn.or15.cargoverse.cargo.entity.LivingCargoLoad;
import cn.or15.cargoverse.cargo.fluid.FluidCargoLoad;
import cn.or15.cargoverse.cargo.item.ItemCargoLoad;
import cn.or15.cargoverse.playertrade.PlayerTradeStorageAccess;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

public final class AutomaticCargoUnloading {
    public static boolean canUnload(ServerLevel level, AutomaticCargoMachineBlockEntity machine, long cargoId) {
        return transfer(level, machine, cargoId, false).ready();
    }

    public static boolean unload(ServerLevel level, AutomaticCargoMachineBlockEntity machine, long cargoId) {
        return transfer(level, machine, cargoId, true).moved();
    }

    private static PhysicalTransfer.Result transfer(ServerLevel level, AutomaticCargoMachineBlockEntity machine,
                                                    long cargoId, boolean commit) {
        var asset = cargoId == 0 ? null : CargoInstanceRepository.get(level).peekById(cargoId);
        var content = asset == null ? null : asset.load().content();
        var request = new PhysicalTransfer.Request(machine.fixedAmount() ? machine.amount() : 0, machine.existingOnly());
        return switch (content) {
            case ItemCargoLoad ignored -> {
                var source = new CargoContainerTransferSource<ItemStack>(level, cargoId, current -> {
                    if (!(current instanceof ItemCargoLoad items)) return null;
                    var sample = items.identity().restore(level.registryAccess());
                    return sample.isEmpty() ? null : new PhysicalTransfer.Stock<>(
                        items.identity(), items.measure(), items.amount(), sample);
                });
                var destination = PhysicalStorageDestinations.items(
                    () -> PlayerTradeStorageAccess.itemStorageForTransfer(level, machine.getBlockPos()));
                yield transfer(level, source, destination, request, commit);
            }
            case FluidCargoLoad ignored -> {
                var source = new CargoContainerTransferSource<FluidStack>(level, cargoId, current -> {
                    if (!(current instanceof FluidCargoLoad fluid)) return null;
                    var sample = fluid.identity().restore(level.registryAccess());
                    return sample.isEmpty() ? null : new PhysicalTransfer.Stock<>(
                        fluid.identity(), fluid.measure(), fluid.amount(), sample);
                });
                var destination = PhysicalStorageDestinations.fluids(
                    () -> PlayerTradeStorageAccess.fluids(level, machine.getBlockPos(), true));
                yield transfer(level, source, destination, request, commit);
            }
            case LivingCargoLoad ignored -> {
                var source = new CargoContainerTransferSource<List<LivingCargoEntity>>(level, cargoId, current ->
                    current instanceof LivingCargoLoad living ? new PhysicalTransfer.Stock<>(
                        living.identity(), living.measure(), living.amount(), living.entities().reversed()) : null);
                var destination = PhysicalStorageDestinations.enclosures(level,
                    () -> PlayerTradeStorageAccess.enclosures(level, machine.getBlockPos(), true));
                yield transfer(level, source, destination, request, commit);
            }
            case null, default -> new PhysicalTransfer.Result(PhysicalTransfer.Status.SOURCE_UNAVAILABLE, 0);
        };
    }

    private static <P> PhysicalTransfer.Result transfer(ServerLevel level, PhysicalTransfer.Source<P> source,
            PhysicalTransfer.Destination<P> destination, PhysicalTransfer.Request request, boolean commit) {
        return commit ? PhysicalTransfer.execute(level, source, destination, request)
            : PhysicalTransfer.preview(level, source, destination, request);
    }

    private AutomaticCargoUnloading() {}
}

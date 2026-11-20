package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoLoadMutation;
import cn.or15.cargoverse.cargo.CargoPhysicalRefreshService;
import cn.or15.cargoverse.cargo.content.CargoContent;
import java.util.function.Function;
import net.minecraft.server.level.ServerLevel;

/** Adapts a ledger-backed cargo container to a physical stock source. */
final class CargoContainerTransferSource<P> implements PhysicalTransfer.Source<P> {
    private final ServerLevel level;
    private final CargoInstanceRepository repository;
    private final long containerId;
    private final Function<CargoContent, PhysicalTransfer.Stock<P>> project;
    private CargoContainerInstance inspected;

    CargoContainerTransferSource(ServerLevel level, long containerId,
                                 Function<CargoContent, PhysicalTransfer.Stock<P>> project) {
        this.level = level;
        this.repository = CargoInstanceRepository.get(level);
        this.containerId = containerId;
        this.project = project;
    }

    @Override public PhysicalTransfer.Stock<P> read(boolean committing) {
        var asset = repository.peekById(containerId);
        if (!usable(asset) || !CargoTransferOrderService.availableForImmediateTransfer(level, containerId)) return null;
        if (committing) asset = repository.findById(containerId);
        inspected = asset;
        return usable(asset) ? project.apply(asset.load().content()) : null;
    }

    private static boolean usable(CargoContainerInstance asset) {
        return asset != null && asset.isActive() && !asset.isInvalid() && !asset.load().isInvalid() && asset.hasCargo();
    }

    @Override public void withdraw(PhysicalTransfer.Stock<P> stock, int units, PhysicalTransfer.Journal journal) {
        var before = inspected;
        var updated = before.withLoad(CargoLoadMutation.remove(before.load(), units));
        journal.apply("physical.cargo", () -> repository.save(updated), () -> repository.save(before));
        journal.afterCommit(() -> CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated));
    }
}

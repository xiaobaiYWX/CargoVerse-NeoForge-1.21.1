package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.entity.*;
import cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import cn.or15.cargoverse.cargo.transport.CargoTransportService;
import cn.or15.cargoverse.cargo.transport.model.TransportSession;
import cn.or15.cargoverse.playertrade.*;
import java.util.ArrayList;
import java.util.function.BiConsumer;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Loads one configured native variant through the same physical transaction path as the unloader. */
public final class AutomaticCargoLoading {
    public record Settings(CargoIdentity cargo, boolean fixed, int amount) {
        public static final Settings EMPTY = new Settings(null, false, 1);

        public CompoundTag write() {
            var tag = new CompoundTag();
            tag.putBoolean("Fixed", fixed);
            tag.putInt("Amount", amount);
            switch (cargo) {
                case ItemCargoIdentity item -> {
                    tag.putString("Id", item.itemId().toString());
                    tag.put("Components", item.components());
                }
                case FluidCargoIdentity fluid -> {
                    tag.putString("Id", fluid.fluidId().toString());
                    tag.put("Components", fluid.components());
                }
                case LivingCargoIdentity living -> tag.putString("Id", living.entityType().toString());
                case null, default -> {}
            }
            if (cargo != null) tag.putString("Kind", cargo.kind().id());
            return tag;
        }

        public static Settings read(CompoundTag tag) {
            var id = ResourceLocation.tryParse(tag.getString("Id"));
            if (id == null) return EMPTY;
            var components = tag.getCompound("Components");
            try {
                CargoIdentity cargo = switch (tag.getString("Kind")) {
                    case "solid" -> new ItemCargoIdentity(id, components);
                    case "liquid" -> new FluidCargoIdentity(id, components);
                    case "living" -> new LivingCargoIdentity(id);
                    default -> null;
                };
                return new Settings(cargo, tag.getBoolean("Fixed"), Math.clamp(tag.getInt("Amount"), 1,
                    cn.or15.cargoverse.blockentity.AutomaticCargoMachineBlockEntity.MAX_AMOUNT));
            } catch (IllegalArgumentException invalid) {
                return EMPTY;
            }
        }
    }

    public static CargoIdentity resolve(String key, PlayerWarehouseType type) {
        var id = ResourceLocation.tryParse(key);
        if (id == null || CargoSelectors.kind(key) != type.cargoKind()) return null;
        var data = CargoDataReloadListener.INSTANCE.get();
        return switch (type) {
            case SOLID -> data.good(id).map(option -> option.identity()).orElse(null);
            case LIQUID -> data.fluid(id).orElse(null);
            case LIVING -> {
                var species = CargoSelectors.entityId(key);
                yield data.entityProperties(species).isPresent() ? new LivingCargoIdentity(species) : null;
            }
        };
    }

    public static boolean transfer(ServerLevel level, BlockPos origin, long id, Settings settings, boolean commit) {
        if (settings.cargo() == null || !CargoTransferOrderService.availableForImmediateTransfer(level, id)) return false;
        try {
            return commit ? CargoTradeSerialExecutor.execute(level, () -> transferSelected(level, origin, id, settings, true))
                : transferSelected(level, origin, id, settings, false);
        } catch (RuntimeException failure) {
            cn.or15.cargoverse.CargoVerseMod.LOGGER.error("Automatic loading failed at {}", origin, failure);
            return false;
        }
    }

    private static boolean transferSelected(ServerLevel level, BlockPos origin, long id, Settings settings, boolean commit) {
        var repository = CargoInstanceRepository.get(level);
        var asset = commit ? repository.findById(id) : repository.peekById(id);
        if (asset == null || !asset.isActive() || asset.isInvalid() || asset.load().isInvalid() || asset.load().isQuarantined()
            || asset.hasCargo() && !settings.cargo().equals(asset.load().identity())) return false;
        var data = CargoDataReloadListener.INSTANCE.get();
        var definition = data.container(ResourceLocation.tryParse(asset.containerDefinitionId())).orElse(null);
        if (definition == null) return false;
        var receiver = new Receiver(level, repository, asset, new PhysicalTransfer.Request(settings.fixed() ? settings.amount() : 0, false), commit);
        var equipment = CargoLoadingRules.equipment(asset);
        int current = asset.load().units();
        switch (settings.cargo()) {
            case ItemCargoIdentity item -> {
                var option = data.option(item, data.rules().resolve(item.itemId()));
                int space = equipment.capacityFor(option.transport()) - current;
                if (space <= 0 || CargoLoadingRules.loadingReason(asset, option.id().toString()) != null) return false;
                var handler = PlayerTradeStorageAccess.itemStorageForTransfer(level, origin);
                var sample = item.restore(level.registryAccess());
                long count = 0;
                for (int slot = 0; slot < handler.getSlots(); slot++) {
                    var stored = handler.getStackInSlot(slot);
                    if (!ItemStack.isSameItemSameComponents(stored, sample)) continue;
                    var extracted = handler.extractItem(slot, sample.getMaxStackSize(), true);
                    if (ItemStack.isSameItemSameComponents(extracted, sample)) count += extracted.getCount();
                }
                return receiver.accept(item, option.measure(), (int)Math.min(Integer.MAX_VALUE, count), space,
                    (units, journal) -> {
                        var receipt = VaultItemTransfer.execute(handler, sample, units, false);
                        journal.addCompensation("automatic.load.items", receipt::rollback);
                        journal.afterCommit(receipt::complete);
                    }, units -> CargoLoadAssembler.append(level, asset, definition, option, units, "", 0, level.getGameTime()));
            }
            case FluidCargoIdentity fluid -> {
                var rules = data.fluidTransport(fluid.fluidId());
                int space = equipment.capacityForForm(fluid.kind().form()) - current;
                if (space <= 0 || rules.cargoClass() != fluid.kind().form()
                    || asset.hasCargo() && (!asset.load().content().transport().equals(rules)
                        || !CargoTransportService.compatible(asset, definition, rules.properties()))) return false;
                var handlers = PlayerTradeStorageAccess.fluids(level, origin, true);
                var sample = fluid.restore(level.registryAccess());
                long count = 0;
                for (var handler : handlers) {
                    var drained = handler.drain(sample.copyWithAmount(Integer.MAX_VALUE), IFluidHandler.FluidAction.SIMULATE);
                    if (FluidStack.isSameFluidSameComponents(drained, sample)) count += drained.getAmount();
                }
                return receiver.accept(fluid, CargoMeasure.LIQUID, (int)Math.min(Integer.MAX_VALUE, count), space,
                    (units, journal) -> {
                        var receipt = TankFluidTransfer.execute(handlers, sample, units, false);
                        journal.addCompensation("automatic.load.fluid", receipt::rollback);
                        journal.afterCommit(receipt::complete);
                    }, units -> FluidCargoService.append(level, asset, fluid, units, 0));
            }
            case LivingCargoIdentity living -> {
                var properties = data.entityProperties(living.entityType()).orElse(null);
                var existing = asset.load().content() instanceof LivingCargoLoad load ? load : null;
                var chamber = existing == null ? data.livingChamber(definition.id()).orElse(null) : existing.chamber();
                if (properties == null || chamber == null || existing != null
                    && (!existing.transport().equals(properties.transport()) || existing.spacePerEntity() != properties.spaceUnits()
                        || !CargoTransportService.compatible(asset, definition, properties.transport().properties()))) return false;
                int space = equipment.capacityForForm(living.kind().form()) / properties.spaceUnits() - current;
                if (space <= 0) return false;
                int limit = settings.fixed() ? Math.min(space, settings.amount()) : space;
                var enclosures = PlayerTradeStorageAccess.enclosures(level, origin, true);
                var regions = enclosures.stream()
                    .map(PlayerTradeStorageAccess.EnclosureStorage::region).distinct().toList();
                var mobs = new ArrayList<Mob>();
                var individuals = new ArrayList<LivingCargoEntity>();
                long bytes = existing == null ? 0 : existing.entities().stream().mapToLong(LivingCargoEntity::storedSize).sum();
                for (var mob : PlayerTradeLivingInventory.candidates(level, regions, living.entityType())) {
                    if (!LivingCargoService.authorized(mob) || repository.livingOwner(mob.getUUID()) != null) continue;
                    LivingCargoEntity individual;
                    try {
                        individual = LivingCargoEntity.capture(mob);
                    } catch (IllegalArgumentException unsupported) {
                        continue;
                    }
                    if (!chamber.accepts(individual) || bytes + individual.storedSize() > chamber.maxTotalBytes()) continue;
                    mobs.add(mob);
                    individuals.add(individual);
                    bytes += individual.storedSize();
                    if (mobs.size() == limit) break;
                }
                return receiver.accept(living, CargoMeasure.ENTITIES, individuals.size(), space,
                    (units, journal) -> {
                        var captured = mobs.subList(0, units);
                        var positions = captured.stream().map(Mob::blockPosition).toList();
                        LivingTransferDurability.requireReady(level, positions);
                        journal.afterCommit(() -> {
                            captured.forEach(Mob::discard);
                            LivingTransferDurability.flush(level, positions);
                            EnclosureCargoIntake.animate(enclosures, captured);
                        });
                    }, units -> {
                        var added = individuals.subList(0, units);
                        var load = existing == null
                            ? new LivingCargoLoad(living, added, properties.spaceUnits(), properties.transport(), chamber,
                                TransportSession.draft(properties.transport().properties()))
                            : existing.append(added, properties, equipment);
                        var equipped = CargoEquipmentUpgrade.forLoading(asset);
                        var content = CargoTransportService.prepare(level, equipped, load, definition);
                        return equipped.withLoad(new CargoLoad(content, asset.hasCargo() ? asset.load().affixState() : new CompoundTag(),
                            asset.load().acquisitionCost(), "active", "", 0));
                    });
            }
            default -> { return false; }
        }
    }

    private record Receiver(ServerLevel level, CargoInstanceRepository repository, CargoContainerInstance asset,
                            PhysicalTransfer.Request request, boolean commit) {
        boolean accept(CargoIdentity cargo, CargoMeasure measure, int count, int space,
                       BiConsumer<Integer, PhysicalTransfer.Journal> withdraw, IntFunction<CargoContainerInstance> append) {
            boolean fillItemRemainder = request.groups() != 0 && cargo instanceof ItemCargoIdentity && space < measure.transferStep();
            long required = fillItemRemainder ? space : (long) request.groups() * measure.transferStep();
            if (count < required) return false;
            int available = fillItemRemainder ? space : count;
            var source = new PhysicalTransfer.Source<CargoIdentity>() {
                @Override public PhysicalTransfer.Stock<CargoIdentity> read(boolean committing) {
                    return new PhysicalTransfer.Stock<>(cargo, measure, available, cargo);
                }
                @Override public void withdraw(PhysicalTransfer.Stock<CargoIdentity> stock, int units, PhysicalTransfer.Journal journal) {
                    withdraw.accept(units, journal);
                }
            };
            PhysicalTransfer.Destination<CargoIdentity> destination = (stock, requested, existing) -> {
                int units = Math.min(requested, space);
                return PhysicalTransfer.Admission.accept(units, journal -> {
                    var updated = append.apply(units);
                    boolean durable = cargo instanceof LivingCargoIdentity;
                    journal.apply("automatic.load.cargo", () -> save(updated, durable), () -> save(asset, durable));
                    journal.afterCommit(() -> CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated));
                });
            };
            return commit ? PhysicalTransfer.execute(level, source, destination, request).moved()
                : PhysicalTransfer.preview(level, source, destination, request).ready();
        }

        private void save(CargoContainerInstance value, boolean durable) {
            repository.save(value);
            if (durable) repository.persistLivingTransfer();
        }
    }

    private AutomaticCargoLoading() {}
}

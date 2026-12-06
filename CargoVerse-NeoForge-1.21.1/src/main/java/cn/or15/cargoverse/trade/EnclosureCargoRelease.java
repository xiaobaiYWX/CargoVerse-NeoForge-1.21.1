package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.block.EnclosureCoreBlock;
import cn.or15.cargoverse.blockentity.EnclosureCoreBlockEntity;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.entity.LivingCargoEntity;
import cn.or15.cargoverse.cargo.entity.LivingTransferDurability;
import cn.or15.cargoverse.playertrade.PlayerTradeStorageAccess.EnclosureStorage;
import cn.or15.cargoverse.playertrade.enclosure.EnclosureAdmission;
import cn.or15.cargoverse.playertrade.enclosure.EnclosureEjection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shared world-side placement policy and durable release. No sale, player or cargo-container state. */
public final class EnclosureCargoRelease {
    private static final int MAX_PLACEMENT_CHECKS = 4096;

    public record Release(LivingCargoEntity individual, Vec3 position, AABB bounds, EnclosureCoreBlockEntity core) {}
    private record ReleasePoint(BlockPos pos, EnclosureStorage enclosure) {}
    record Plan(List<Release> releases, String reason) {}
    private EnclosureCargoRelease() {}

    static boolean hasSpecies(ServerLevel level, List<EnclosureStorage> enclosures, ResourceLocation species) {
        for (var enclosure : enclosures) {
            var area = enclosure.region();
            var found = new ArrayList<Mob>(1);
            level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Mob.class), area.bounds(),
                mob -> mob.isAlive() && area.contains(mob.position())
                    && BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).equals(species), found, 1);
            if (!found.isEmpty()) return true;
        }
        return false;
    }

    static Plan plan(ServerLevel level, List<EnclosureStorage> enclosures, List<LivingCargoEntity> individuals,
                     Predicate<LivingCargoEntity> allowed) {
        var admission = new EnclosureAdmission(level, enclosures.stream().map(EnclosureStorage::region).toList());
        if (!admission.hasSpace()) return new Plan(List.of(), "living_enclosure_full");

        var positions = releasePositions(level, enclosures);
        var releases = new ArrayList<Release>();
        int[] budget = {MAX_PLACEMENT_CHECKS};
        for (var individual : individuals) {
            if (!admission.hasSpace()) break;
            if (!allowed.test(individual)) {
                if (releases.isEmpty()) return new Plan(List.of(), "living_not_authorized");
                break;
            }
            var release = locate(level, admission, positions, individual, releases, budget);
            if (release == null) {
                if (releases.isEmpty()) return new Plan(List.of(), "living_release_blocked");
                break;
            }
            releases.add(release);
        }
        return new Plan(List.copyOf(releases), null);
    }

    private static List<ReleasePoint> releasePositions(ServerLevel level, List<EnclosureStorage> enclosures) {
        var positions = new ArrayList<ReleasePoint>();
        // Fixed 3 x 3 drop-off pad, two to four blocks behind each linked core.
        for (var enclosure : enclosures) {
            var core = enclosure.core();
            var facing = core.getBlockState().getValue(EnclosureCoreBlock.FACING);
            for (int depth = 2; depth <= 4; depth++) {
                for (int side : new int[]{0, 1, -1}) {
                    var pos = core.getBlockPos().relative(facing.getOpposite(), depth).relative(facing.getClockWise(), side);
                    if (level.areEntitiesLoaded(ChunkPos.asLong(pos))) positions.add(new ReleasePoint(pos, enclosure));
                }
            }
        }
        return List.copyOf(positions);
    }

    private static Release locate(ServerLevel level, EnclosureAdmission admission, List<ReleasePoint> positions,
                                  LivingCargoEntity individual, List<Release> planned, int[] budget) {
        if (positions.isEmpty() || budget[0] <= 0) return null;
        for (var world : level.getServer().getAllLevels()) if (world.getEntity(individual.uuid()) != null) return null;
        var probe = LivingTransferDurability.restore(level, individual, Vec3.ZERO, UUID.randomUUID());
        for (var point : positions) {
            if (budget[0]-- <= 0) return null;
            var position = Vec3.atBottomCenterOf(point.pos());
            probe.setPos(position);
            var bounds = probe.getBoundingBox();
            if (!point.enclosure().region().contains(bounds) || !level.getWorldBorder().isWithinBounds(bounds)
                || planned.stream().anyMatch(r -> bounds.intersects(r.bounds())) || !level.noCollision(probe, bounds)) continue;
            if (admission.reserve(position, bounds)) return new Release(individual, position, bounds, point.enclosure().core());
        }
        return null;
    }

    static PhysicalTransfer.Placement placement(ServerLevel level, List<Release> releases) {
        return new PhysicalTransfer.Placement() {
            private final List<UUID> tokens = new ArrayList<>(releases.size());
            private boolean persisted;

            @Override public void stage(PhysicalTransfer.Journal journal) {
                LivingTransferDurability.requireReady(level, releases.stream().map(r -> BlockPos.containing(r.position())).toList());
                var repository = CargoInstanceRepository.get(level);
                journal.apply("living.release_intents", () -> {
                    for (var release : releases)
                        tokens.add(LivingTransferDurability.intent(level, release.individual(), release.position()));
                }, () -> {
                    tokens.forEach(repository::completeLivingRelease);
                    if (persisted) repository.persistLivingTransfer();
                });
            }

            @Override public void receive(PhysicalTransfer.Journal journal) {
                var repository = CargoInstanceRepository.get(level);
                // The ledger must contain both the updated cargo and the recovery intents before spawning.
                repository.persistLivingTransfer();
                persisted = true;
                var positions = new ArrayList<BlockPos>(releases.size());
                var batches = new LinkedHashMap<EnclosureCoreBlockEntity, List<Mob>>();
                for (int i = 0; i < releases.size(); i++) {
                    var release = releases.get(i);
                    var mob = LivingTransferDurability.restore(level, release.individual(), release.position(), tokens.get(i));
                    journal.apply("living.spawn", () -> {
                        if (!level.noCollision(mob, mob.getBoundingBox()) || !level.addFreshEntity(mob))
                            throw new IllegalStateException("Native entity release rejected");
                    }, mob::discard);
                    positions.add(mob.blockPosition());
                    batches.computeIfAbsent(release.core(), ignored -> new ArrayList<>()).add(mob);
                }
                LivingTransferDurability.flush(level, positions);
                journal.afterCommit(() -> {
                    tokens.forEach(repository::completeLivingRelease);
                    repository.persistLivingTransfer();
                });
                journal.afterCommit(() -> batches.forEach((core, mobs) -> EnclosureEjection.begin(level, core, mobs)));
            }
        };
    }
}

package cn.or15.cargoverse.player;

import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoContainerDispatchPoints;
import cn.or15.cargoverse.cargo.data.CargoAffixSpec;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.trade.CargoShippingLicense;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.trade.PlayerShippingStyleSavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.TreeSet;

/**
 * Builds the authoritative snapshot consumed by every shipping-profile page.
 * New chapters add their server-side data here instead of coupling it to the
 * item that opens the book.
 */
public final class PlayerShippingProfileViewService {
    private PlayerShippingProfileViewService() {
    }

    public static PlayerShippingProfileViewData create(ServerLevel level,
                                                       ServerPlayer player) {
        PlayerShippingProfileSavedData profiles =
            PlayerShippingProfileSavedData.get(level);
        PlayerCareerStatisticsViewData careerStatistics =
            PlayerCareerStatisticsViewData.from(
                PlayerCareerStatisticsSavedData.get(level).statistics(
                    player.getUUID()));
        if (!profiles.isRegistered(player.getUUID())) {
            return PlayerShippingProfileViewData.unregistered(
                player.getUUID(), player.getGameProfile().getName())
                .withCargoContainers(cargoContainers(level, player))
                .withStarterContainer(starterContainer(level, player))
                .withManufacturers(manufacturers(profiles, player))
                .withCareerStatistics(careerStatistics)
                .withCargoUnits(ownedCargoUnits(level, player));
        }

        int experience = CargoShippingLicenseSavedData.get(level)
            .getExperience(player.getUUID());
        CargoShippingLicense.Progress progress =
            CargoShippingLicense.progress(experience);
        int remainingDispatchPoints = CargoInstanceRepository.get(level)
            .dispatchPointUsage(player.getUUID(), progress.currentLevel())
            .available();
        PlayerProfileDefinition.RadarChart radarConfig =
            PlayerProfileDefinitionReloadListener.INSTANCE.get().radarChart();
        PlayerShippingProfileRadarData radarData =
            PlayerShippingStyleSavedData.get(level).radarData(
                player.getUUID(), radarConfig);

        return profiles.view(player.getUUID(),
            player.getGameProfile().getName(), progress.currentLevel(),
            progress.progressRatio(), remainingDispatchPoints, radarData)
            .withRegisteredPort(issuingAuthority(profiles, player))
            .withCargoContainers(cargoContainers(level, player))
            .withStarterContainer(starterContainer(level, player))
            .withManufacturers(manufacturers(profiles, player))
            .withCareerStatistics(careerStatistics)
            .withCargoUnits(ownedCargoUnits(level, player));
    }

    private static String issuingAuthority(
        PlayerShippingProfileSavedData profiles, ServerPlayer player) {
        ResourceLocation manufacturerId = profiles.licenseManufacturer(
            player.getUUID());
        return CargoDataReloadListener.INSTANCE.get()
            .manufacturer(manufacturerId)
            .map(manufacturer -> manufacturer.displayName().toComponent()
                .getString())
            .orElse("");
    }

    private static List<PlayerShippingProfileManufacturerData> manufacturers(
        PlayerShippingProfileSavedData profiles, ServerPlayer player) {
        CargoDataSet definitions = CargoDataReloadListener.INSTANCE.get();
        return profiles.discoveredManufacturers(player.getUUID()).stream()
            .limit(PlayerShippingProfileManufacturerData.MAX_MANUFACTURERS)
            .map(definitions::manufacturer).flatMap(java.util.Optional::stream)
            .map(manufacturer -> {
                double points = profiles.manufacturerReputation(
                    player.getUUID(), manufacturer.id());
                var reputation = manufacturer.reputation();
                var current = reputation.levelFor(points);
                int nextIndex = current.level() + 1;
                boolean maximum = nextIndex >= reputation.levels().size();
                double nextPoints = maximum
                    ? current.requiredPoints()
                    : reputation.levels().get(nextIndex).requiredPoints();
                return new PlayerShippingProfileManufacturerData(
                    manufacturer.id().toString(), manufacturer.code(),
                    manufacturer.description().toComponent(),
                    current.level(), current.displayName().toComponent(),
                    points, nextPoints, maximum);
            }).toList();
    }

    private static List<PlayerShippingProfileCargoContainerData>
        cargoContainers(ServerLevel level, ServerPlayer player) {
        CargoDataSet definitions = CargoDataReloadListener.INSTANCE.get();
        return CargoInstanceRepository.get(level).ownedBy(player.getUUID())
            .stream().filter(instance -> instance.isActive() && !instance.starterContainer())
            .sorted(Comparator.comparingLong(
                instance -> instance.containerId()))
            .limit(PlayerShippingProfileCargoContainerData.MAX_CONTAINERS)
            .map(instance -> containerData(level, instance, definitions)).toList();
    }

    private static java.util.Map<String, Long> ownedCargoUnits(
        ServerLevel level, ServerPlayer player) {
        var repository = CargoInstanceRepository.get(level);
        java.util.Map<String, Long> units = new java.util.TreeMap<>();
        for (var instance : repository.ownedBy(player.getUUID())) {
            if (!instance.isActive() || !instance.hasCargo()
                || repository.isRemovalPending(instance.containerId())) continue;
            if (instance.load().units() > 0) {
                units.merge(instance.load().goodId(),
                    (long) instance.load().units(), Long::sum);
            }
        }
        return java.util.Map.copyOf(units);
    }

    private static PlayerShippingProfileCargoContainerData starterContainer(
        ServerLevel level, ServerPlayer player) {
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        var entitlement = PlayerShippingProfileSavedData.get(level)
            .starterEntitlement(player.getUUID());
        long registeredId = entitlement == null ? 0L
            : entitlement.containerId();
        var instance = registeredId <= 0L ? null
            : repository.findOwnedById(player.getUUID(), registeredId);
        if (instance == null) {
            instance = repository.ownedBy(player.getUUID()).stream()
                .filter(candidate -> candidate.starterContainer()
                    && !repository.isRemovalPending(candidate.containerId()))
                .sorted(Comparator
                    .comparing((cn.or15.cargoverse.cargo.CargoContainerInstance candidate)
                        -> !candidate.isActive())
                    .thenComparingLong(candidate -> candidate.containerId()))
                .findFirst().orElse(null);
        }
        if (instance != null) return containerData(level, instance, CargoDataReloadListener.INSTANCE.get());
        if (entitlement == null || registeredId <= 0L) return null;
        // Retain a deletable tombstone even if physical-loss handling removed the runtime asset.
        return new PlayerShippingProfileCargoContainerData(registeredId,
            "基础货箱（登记记录）", "S", "none", false, "", null, 0, 0, 0, 0, 0,
            0, 0, List.of(), List.of(), List.of(), CargoStructurePreviewSnapshot.EMPTY);
    }

    private static PlayerShippingProfileCargoContainerData containerData(
        ServerLevel level, cn.or15.cargoverse.cargo.CargoContainerInstance instance,
        CargoDataSet definitions) {
                var physical = instance.physical();
                int capacity = instance.hasCargo()
                    ? instance.container().capacityFor(instance.load().goodId())
                    : instance.container().capacity();
                var affixes = resolvedAffixes(definitions,
                    instance.containerDefinitionId());
                return new PlayerShippingProfileCargoContainerData(
                    instance.containerId(), instance.container().displayName(),
                    instance.container().sizeClass(),
                    instance.hasCargo() ? instance.load().goodId() : "none",
                    physical != null && instance.isActive(),
                    physical == null ? "" : physical.dimensionId(),
                    physical == null ? null : physical.center(),
                    CargoContainerDispatchPoints.pointsFor(instance),
                    instance.hasCargo() ? instance.load().integrity() : 0.0D,
                    instance.hasCargo() ? instance.load().maxIntegrity() : 0.0D,
                    instance.hasCargo() ? instance.load().units() : 0,
                    capacity, instance.container().emptyMass(),
                    instance.totalMass(), affixes.specialDesigns(),
                    affixes.designDefects(),
                    instance.container().allowedCargoClasses(),
                    CargoStructurePreviewSnapshot.read(level, instance));
    }

    private static ContainerAffixes resolvedAffixes(CargoDataSet definitions,
                                                    String definitionId) {
        var id = net.minecraft.resources.ResourceLocation.tryParse(
            definitionId);
        var container = definitions.container(id).orElse(null);
        if (container == null) return ContainerAffixes.EMPTY;
        TreeSet<String> specialDesigns = new TreeSet<>();
        LinkedHashSet<String> designDefects = new LinkedHashSet<>();
        container.specialDesigns().stream().map(Object::toString)
            .forEach(specialDesigns::add);
        container.designDefects().stream().map(CargoAffixSpec::id)
            .map(Object::toString).forEach(designDefects::add);
        return new ContainerAffixes(List.copyOf(specialDesigns),
            List.copyOf(designDefects));
    }

    private record ContainerAffixes(List<String> specialDesigns,
                                    List<String> designDefects) {
        private static final ContainerAffixes EMPTY =
            new ContainerAffixes(List.of(), List.of());
    }
}

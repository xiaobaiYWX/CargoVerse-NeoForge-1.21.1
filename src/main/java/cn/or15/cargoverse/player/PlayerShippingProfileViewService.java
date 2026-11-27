package cn.or15.cargoverse.player;

import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoContainerDispatchPoints;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.trade.CargoShippingLicense;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.trade.PlayerShippingStyleSavedData;
import cn.or15.cargoverse.trade.TradePointDefinitionReloadListener;
import cn.or15.cargoverse.trade.TradePointEconomySavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;

import java.util.Comparator;
import java.util.List;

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
        var statistics = PlayerCareerStatisticsSavedData.get(level).statistics(player.getUUID());
        var careerStatistics = PlayerCareerStatisticsViewData.from(statistics, preferredTradePoint(level, statistics));
        if (!profiles.isRegistered(player.getUUID())) {
            return PlayerShippingProfileViewData.unregistered(
                player.getUUID(), player.getGameProfile().getName())
                .withCargoContainers(cargoContainers(level, player))
                .withStarterContainer(starterContainer(level, player))
                .withManufacturers(manufacturers(profiles, player))
                .withCareerStatistics(careerStatistics);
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
            .withCareerStatistics(careerStatistics);
    }

    private static PlayerCareerStatisticsSavedData.StationTotal preferredTradePoint(
        ServerLevel level, PlayerCareerStatisticsSavedData.Statistics statistics) {
        var preferred = statistics.preferredTradePoint();
        if (preferred == null) return null;
        var economy = TradePointEconomySavedData.get(level);
        if (economy == null) return preferred;
        var station = economy.registrationFor(preferred.tradePointId());
        if (station == null) return preferred;

        var definition = TradePointDefinitionReloadListener.INSTANCE.get(station.definitionId());
        var state = economy.currentState(preferred.tradePointId());
        int prosperity = state == null ? preferred.prosperityLevel() : state.prosperityLevel();
        return new PlayerCareerStatisticsSavedData.StationTotal(
            preferred.tradePointId(), definition.displayName(), prosperity, preferred.amount());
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

    private static PlayerShippingProfileCargoContainerData starterContainer(
        ServerLevel level, ServerPlayer player) {
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        var instance = repository.ownedBy(player.getUUID()).stream()
            .filter(asset -> asset.starterContainer()
                && !repository.isRemovalPending(asset.containerId()))
            .findFirst().orElse(null);
        return instance == null ? null
            : containerData(level, instance, CargoDataReloadListener.INSTANCE.get());
    }

    private static PlayerShippingProfileCargoContainerData containerData(
        ServerLevel level, cn.or15.cargoverse.cargo.CargoContainerInstance instance,
        CargoDataSet definitions) {
                var physical = instance.physical();
                int capacity = instance.hasCargo()
                    ? instance.load().capacityIn(instance.container())
                    : instance.container().allowedCargoClasses().size()==1
                        ? instance.container().capacityForForm(cn.or15.cargoverse.trade.CargoClass.from(instance.container().allowedCargoClasses().getFirst()))
                        : instance.container().capacity();
                var numericSession = instance.load().content()==null?null:instance.load().content().session();
                var definition = definitions.container(ResourceLocation.tryParse(instance.containerDefinitionId())).orElse(null);
                var capabilities = numericSession!=null?numericSession.rules().capabilities()
                    :definition==null?cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.NONE:definition.transportCapabilities();
                return new PlayerShippingProfileCargoContainerData(
                    instance.containerId(), instance.container().displayName(),
                    instance.container().sizeClass(),
                    instance.hasCargo() ? instance.load().goodId() : "none",
                    physical != null && instance.isActive(),
                    physical == null ? "" : physical.dimensionId(),
                    physical == null ? null : physical.center(),
                    CargoContainerDispatchPoints.pointsFor(instance),
                    instance.hasCargo() ? instance.load().units() : 0,
                    capacity, instance.container().emptyMass(),
                    instance.totalMass(), cn.or15.cargoverse.cargo.transport.model.TransportLabels.capabilities(capabilities,true),
                    numericSession==null?List.of():cn.or15.cargoverse.cargo.transport.model.TransportLabels.properties(numericSession.rules().properties()),
                    instance.container().allowedCargoClasses(),
                    CargoStructurePreviewSnapshot.read(level, instance));
    }

}

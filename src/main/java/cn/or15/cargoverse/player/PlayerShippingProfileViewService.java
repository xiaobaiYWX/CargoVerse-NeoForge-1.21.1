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
        if (!profiles.isRegistered(player.getUUID())) {
            return PlayerShippingProfileViewData.unregistered(
                player.getUUID(), player.getGameProfile().getName());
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
            .withCargoContainers(cargoContainers(level, player));
    }

    private static List<PlayerShippingProfileCargoContainerData>
        cargoContainers(ServerLevel level, ServerPlayer player) {
        CargoDataSet definitions = CargoDataReloadListener.INSTANCE.get();
        return CargoInstanceRepository.get(level).ownedBy(player.getUUID())
            .stream().filter(instance -> instance.isActive())
            .sorted(Comparator.comparingLong(
                instance -> instance.containerId()))
            .limit(PlayerShippingProfileCargoContainerData.MAX_CONTAINERS)
            .map(instance -> {
                var physical = instance.physical();
                int capacity = instance.hasCargo()
                    ? instance.container().capacityFor(instance.load().goodId())
                    : instance.container().capacity();
                var traits = resolvedTraits(definitions,
                    instance.containerDefinitionId());
                return new PlayerShippingProfileCargoContainerData(
                    instance.containerId(), instance.container().displayName(),
                    instance.container().sizeClass(),
                    instance.hasCargo() ? instance.load().goodId() : "none",
                    physical != null,
                    physical == null ? "" : physical.dimensionId(),
                    physical == null ? null : physical.center(),
                    CargoContainerDispatchPoints.pointsFor(instance),
                    instance.durability(), instance.maxDurability(),
                    instance.hasCargo() ? instance.load().units() : 0,
                    capacity, instance.container().emptyMass(),
                    instance.totalMass(), traits.specialDesigns(),
                    traits.designDefects(),
                    instance.container().allowedCargoClasses(),
                    CargoStructurePreviewSnapshot.read(level, instance));
            }).toList();
    }

    private static ContainerTraits resolvedTraits(CargoDataSet definitions,
                                                   String definitionId) {
        var id = net.minecraft.resources.ResourceLocation.tryParse(
            definitionId);
        var container = definitions.container(id).orElse(null);
        if (container == null) return ContainerTraits.EMPTY;
        var manufacturer = definitions.manufacturer(container.manufacturer())
            .orElse(null);
        TreeSet<String> specialDesigns = new TreeSet<>();
        LinkedHashSet<String> designDefects = new LinkedHashSet<>();
        if (manufacturer != null) {
            manufacturer.containerTraits().specialDesigns().stream()
                .map(Object::toString).forEach(specialDesigns::add);
            manufacturer.containerTraits().designDefects().stream()
                .map(CargoAffixSpec::id).map(Object::toString)
                .forEach(designDefects::add);
        }
        container.specialDesigns().stream().map(Object::toString)
            .forEach(specialDesigns::add);
        container.designDefects().stream().map(CargoAffixSpec::id)
            .map(Object::toString).forEach(designDefects::add);
        return new ContainerTraits(List.copyOf(specialDesigns),
            List.copyOf(designDefects));
    }

    private record ContainerTraits(List<String> specialDesigns,
                                   List<String> designDefects) {
        private static final ContainerTraits EMPTY =
            new ContainerTraits(List.of(), List.of());
    }
}

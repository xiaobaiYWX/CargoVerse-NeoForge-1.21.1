package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.cargo.item.ItemCargoLoads;

import cn.or15.cargoverse.cargo.CargoContainerInstance;

/** Shared loading preflight and quantity arithmetic used by previews and transactions. */
public final class CargoLoadingRules {
    private CargoLoadingRules() {}

    /** Preview only: failed transfers must never persist an equipment upgrade. */
    public static cn.or15.cargoverse.cargo.CargoContainerSnapshot equipment(CargoContainerInstance asset) {
        return cn.or15.cargoverse.cargo.CargoEquipmentUpgrade.forLoading(asset).container();
    }

    public static boolean acceptsCurrentLoad(String currentCargoGood, int currentUnits, String requestedCargoGood) {
        return currentUnits <= 0 || ItemCargoKey.NONE.id().equals(ItemCargoKey.normalize(currentCargoGood))
            || ItemCargoKey.normalize(currentCargoGood).equals(ItemCargoKey.normalize(requestedCargoGood));
    }

    /** Cheap candidate filter; exact component/capability checks belong to preview and commit preflight. */
    public static boolean acceptsContainer(CargoContainerInstance container,
                                           String requestedCargoGood) {
        var listener = cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE;
        if (listener.revision() == 0) return false;
        var option = listener.get().good(net.minecraft.resources.ResourceLocation.tryParse(requestedCargoGood)).orElse(null);
        if (option == null || option.transport().admissionPolicy()
            == cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy.BLOCKED) return false;
        if (container == null) return true;
        if (container.isInvalid() || container.load().isInvalid()) return false;
        if (container.hasCargo() && !(container.load().content() instanceof cn.or15.cargoverse.cargo.item.ItemCargoLoad)) return false;
        if (container.hasCargo() && (ItemCargoLoads.require(container.load()).transport().schemaVersion() < 3
            || !container.load().identity().equals(option.identity()))) return false;
        return equipment(container).supports(option.transport());
    }

    /** Shared fail-closed preflight before payment, stock extraction or an asset upgrade. */
    public static String loadingReason(CargoContainerInstance container, String requestedCargoGood) {
        var listener = cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE;
        if (listener.revision() == 0) return "rules_unavailable";
        var data = listener.get();
        var option = data.good(net.minecraft.resources.ResourceLocation.tryParse(requestedCargoGood)).orElse(null);
        if (option == null) return "unknown_good";
        try {
            cn.or15.cargoverse.cargo.item.ItemCargoAdmission.requirePackable(
                option.identity().restore(data.registries()), option.transport().admissionPolicy());
        } catch (cn.or15.cargoverse.cargo.item.ItemCargoAdmissionException error) {
            return error.reason();
        } catch (RuntimeException invalid) {
            return "unverifiable_storage";
        }
        if (container == null) return null;
        if (container.isInvalid() || container.load().isInvalid()) return "invalid";
        if (container.hasCargo() && !(container.load().content() instanceof cn.or15.cargoverse.cargo.item.ItemCargoLoad)) return "other_cargo_loaded";
        if (container.hasCargo() && ItemCargoLoads.require(container.load()).transport().schemaVersion() < 3) return "legacy_cargo";
        var prepared = cn.or15.cargoverse.cargo.CargoEquipmentUpgrade.forLoading(container);
        if (!prepared.hasCargo() && prepared.container().allowedCargoClasses().stream()
            .noneMatch(id -> CargoClass.from(id).current())) return "legacy_container";
        if (!prepared.container().supports(option.transport())) return "incompatible_container";
        if (prepared.hasCargo()) {
            if (!prepared.load().identity().equals(option.identity())) return "other_cargo_loaded";
            var definition = data.container(net.minecraft.resources.ResourceLocation.tryParse(prepared.containerDefinitionId())).orElse(null);
            if (definition == null || !prepared.load().content().transport().equals(
                data.transportFor(option.identity().itemId(), definition))) return "transport_changed";
            if(!cn.or15.cargoverse.cargo.transport.CargoTransportService.compatible(prepared,definition,option.transport().properties())) return "transport_changed";
        }
        return null;
    }

    public static int remainingCapacity(int capacity, int currentUnits) {
        return Math.max(0, Math.max(0, capacity) - Math.max(0, currentUnits));
    }

    public static int loadAmount(int capacity, int currentUnits, double availableStock) {
        if (!Double.isFinite(availableStock) || availableStock <= 0.0D) return 0;
        int stock = availableStock >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.floor(availableStock);
        return Math.min(remainingCapacity(capacity, currentUnits), Math.max(0, stock));
    }

}

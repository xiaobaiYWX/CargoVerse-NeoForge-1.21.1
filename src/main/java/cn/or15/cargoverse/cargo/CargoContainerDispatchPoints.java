package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.player.PlayerProfileDefinitionReloadListener;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;

/** Computes dispatch-point occupancy from the authoritative ownership registry. */
public final class CargoContainerDispatchPoints {
    private CargoContainerDispatchPoints() {}

    public static Usage usage(Collection<CargoContainerInstance> owned, String licenseLevel) {
        int occupied = 0;
        if (owned != null) {
            for (CargoContainerInstance instance : owned) {
                if (instance == null || !instance.isActive()) continue;
                occupied = saturatedAdd(occupied, pointsFor(instance));
            }
        }
        int budget = PlayerProfileDefinitionReloadListener.INSTANCE.get()
            .cargoContainerPoints().budget(licenseLevel);
        return new Usage(occupied, budget);
    }

    public static int pointsFor(CargoContainerInstance instance) {
        // The entitlement belongs to the asset, not the model: purchased copies still cost points.
        if (instance == null || instance.starterContainer()) return 0;
        if (instance.containerDefinitionId().startsWith("cargoverse:special_order/")) return 0;
        ResourceLocation id = ResourceLocation.tryParse(instance.containerDefinitionId());
        if (id != null) {
            var definition = CargoDataReloadListener.INSTANCE.get().container(id).orElse(null);
            if (definition != null) return definition.dispatchPoints();
        }
        return Math.max(1, instance.container().dispatchPoints());
    }

    private static int saturatedAdd(int left, int right) {
        long value = (long) left + Math.max(0, right);
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
    }

    public record Usage(int occupied, int budget) {
        public Usage {
            occupied = Math.max(0, occupied);
            budget = Math.max(0, budget);
        }

        public int available() { return Math.max(0, budget - occupied); }
        public boolean canAcquire(int points) {
            return points > 0 && occupied <= budget && points <= budget - occupied;
        }
    }
}

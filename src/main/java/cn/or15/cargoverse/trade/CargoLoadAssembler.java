package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoAffixDefinition;
import cn.or15.cargoverse.cargo.CargoAffixDefinitionParser;
import cn.or15.cargoverse.cargo.CargoAffixHelper;
import cn.or15.cargoverse.cargo.CargoAffixSerialization;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoGoodSnapshot;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoLoadMutation;
import cn.or15.cargoverse.cargo.data.CargoAffixSpec;
import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Builds the immutable cargo snapshot and mutable load state shared by normal
 * purchases and administrator cargo injection.
 */
final class CargoLoadAssembler {
    private CargoLoadAssembler() {
    }

    static CargoContainerInstance append(CargoContainerInstance asset,
                                         CargoContainerDefinition container,
                                         CargoGoodDefinition good,
                                         int addedUnits,
                                         String currencyId,
                                         int acquisitionCost,
                                         long gameTime) {
        Objects.requireNonNull(asset, "asset");
        Objects.requireNonNull(container, "container");
        Objects.requireNonNull(good, "good");
        if (addedUnits <= 0) {
            throw new IllegalArgumentException("addedUnits must be positive");
        }

        return appendWithIntegrity(asset, container, good, addedUnits, 1.0D,
            currencyId, acquisitionCost, gameTime);
    }

    static CargoContainerInstance appendWithIntegrity(
                                         CargoContainerInstance asset,
                                         CargoContainerDefinition container,
                                         CargoGoodDefinition good,
                                         int addedUnits,
                                         double addedIntegrityRatio,
                                         String currencyId,
                                         int acquisitionCost,
                                         long gameTime) {
        Objects.requireNonNull(asset, "asset");
        Objects.requireNonNull(container, "container");
        Objects.requireNonNull(good, "good");
        if (addedUnits <= 0) {
            throw new IllegalArgumentException("addedUnits must be positive");
        }
        CargoLoad previous = asset.load();
        int currentUnits = asset.hasCargo() ? previous.units() : 0;
        List<CargoAffixDefinition> affixes = resolveAffixes(container, good);
        String affixIds = CargoAffixHelper.serializeAffixIds(affixes.stream()
            .map(value -> value.id().getPath()).toList());
        CompoundTag affixState = asset.hasCargo()
            ? previous.affixState() : initialAffixState(gameTime, affixes);
        CargoGoodSnapshot snapshot = new CargoGoodSnapshot(
            good.id().toString(), good.displayName(), good.unitMass(),
            good.baseValue(), good.licenseExperiencePerUnit(),
            good.prosperityExperiencePerUnit(), good.baseIntegrity(),
            affixIds, CargoAffixSerialization.encode(affixes));
        double previousRatio = asset.hasCargo()
            ? previous.integrityRatio() : 1.0D;
        double safeAddedRatio = Double.isFinite(addedIntegrityRatio)
            ? Math.clamp(addedIntegrityRatio, 0.0D, 1.0D) : 0.0D;
        double integrityRatio = (currentUnits * previousRatio
            + addedUnits * safeAddedRatio) / (currentUnits + (double) addedUnits);
        CargoLoad loaded = CargoLoadMutation.append(previous, snapshot,
            addedUnits, integrityRatio, affixState, currencyId,
            acquisitionCost, gameTime);
        return asset.withLoad(loaded);
    }

    private static List<CargoAffixDefinition> resolveAffixes(
        CargoContainerDefinition container, CargoGoodDefinition good) {
        Map<ResourceLocation, CargoAffixSpec> specs = new LinkedHashMap<>();
        good.transportRequirements().forEach(value -> specs.put(value.id(), value));
        container.specialDesigns().forEach(specs::remove);
        container.designDefects().forEach(value -> specs.put(value.id(), value));
        List<CargoAffixDefinition> definitions = new ArrayList<>();
        for (CargoAffixSpec spec : specs.values()) {
            definitions.add(CargoAffixDefinitionParser.parse(container.id(), spec));
        }
        return List.copyOf(definitions);
    }

    private static CompoundTag initialAffixState(
        long gameTime, List<CargoAffixDefinition> affixes) {
        CompoundTag root = new CompoundTag();
        for (CargoAffixDefinition affix : affixes) {
            if (!"time_limit".equals(affix.type())) continue;
            CompoundTag state = new CompoundTag();
            state.putLong("deadlineGameTime", saturatedAdd(gameTime,
                Math.max(20, affix.paramAsInt("time_limit_ticks", 24_000))));
            root.put(affix.id().toString(), state);
        }
        return root;
    }

    private static long saturatedAdd(long left, long right) {
        return right > 0L && left > Long.MAX_VALUE - right
            ? Long.MAX_VALUE : left + right;
    }
}

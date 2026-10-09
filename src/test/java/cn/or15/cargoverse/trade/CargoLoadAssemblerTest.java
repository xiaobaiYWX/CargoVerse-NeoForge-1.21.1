package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.data.CargoAffixSpec;
import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import cn.or15.cargoverse.currency.CurrencyIds;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CargoLoadAssemblerTest {
    @Test
    void createsSnapshotAndPreservesFirstLoadTimeAcrossAppends() {
        CargoContainerDefinition container = container(List.of());
        CargoGoodDefinition good = good();
        CargoContainerInstance empty = emptyAsset();

        CargoContainerInstance first = CargoLoadAssembler.append(empty,
            container, good, 3, CurrencyIds.VOID_BYTE.toString(), 30, 100L);
        CargoContainerInstance second = CargoLoadAssembler.append(first,
            container, good, 2, CurrencyIds.VOID_BYTE.toString(), 20, 200L);

        assertEquals(5, second.load().units());
        assertEquals(50, second.load().acquisitionCost());
        assertEquals(100L, second.load().loadedGameTime());
        assertEquals(good.id().toString(), second.load().goodId());
        assertEquals(good.displayName(), second.load().good().displayName());
        assertEquals(good.baseIntegrity(), second.load().integrity());
    }

    @Test
    void initializesResolvedTimeLimitStateOnce() {
        CargoAffixSpec timeLimit = CargoAffixSpec.fromJson(
            JsonParser.parseString("""
                {"id":"cargoverse:time_limit","time_limit_ticks":40}
                """).getAsJsonObject(), "test");
        CargoContainerInstance loaded = CargoLoadAssembler.append(emptyAsset(),
            container(List.of(timeLimit)), good(), 1,
            CurrencyIds.VOID_BYTE.toString(), 0, 100L);

        var state = loaded.load().affixState();
        assertFalse(state.isEmpty());
        assertEquals(140L, state.getCompound("cargoverse:time_limit")
            .getLong("deadlineGameTime"));
    }

    private static CargoContainerInstance emptyAsset() {
        CargoContainerSnapshot snapshot = new CargoContainerSnapshot(
            "Test", "", "test:template", "test:manufacturer", "S",
            1, 20, 2.0D, List.of(CargoClass.RAW_RESOURCE.id()), List.of(),
            CurrencyIds.VOID_BYTE.toString(), 0);
        return new CargoContainerInstance(1L, UUID.randomUUID(), "instance",
            "test:container", snapshot, CargoLoad.EMPTY, null, "active", "",
            0L, 0L, BlockPos.ZERO);
    }

    private static CargoContainerDefinition container(
        List<CargoAffixSpec> defects) {
        return new CargoContainerDefinition(
            ResourceLocation.parse("test:container"), 1,
            ResourceLocation.parse("test:template"),
            ResourceLocation.parse("test:manufacturer"), "Test", "",
            CargoContainerDefinition.SizeClass.S, CurrencyIds.VOID_BYTE, 1,
            20, 2.0D, Set.of(CargoClass.RAW_RESOURCE), Map.of(), Set.of(),
            defects, Set.of());
    }

    private static CargoGoodDefinition good() {
        return new CargoGoodDefinition(
            ResourceLocation.parse("test:raw_resource/test_ore"), 1,
            "Test Ore", null, 0, CurrencyIds.VOID_BYTE, 2.5D, 10,
            1.0D, 1.0D, 100.0D, List.of());
    }
}

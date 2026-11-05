package cn.or15.cargoverse.manufacturing.builder;

import cn.or15.cargoverse.cargo.transport.model.TransportLabels;
import cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.trade.CargoContainerOfferService;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/**
 * Read-only, server-resolved blueprint data. Does not reserve assets or assess player materials.
 */
public record CargoBlueprintDetails(
        String name,
        String description,
        String medium,
        int capacity,
        double mass,
        int dispatch,
        List<String> abilities,
        List<Material> materials,
        CargoStructurePreviewSnapshot preview) {
    public record Material(String item, int count) {}

    public CargoBlueprintDetails {
        abilities = List.copyOf(abilities);
        materials = List.copyOf(materials);
    }

    public static Optional<CargoBlueprintDetails> resolve(ServerLevel level, ItemStack blueprint) {
        var recipe = CargoManufacturingRecipes.INSTANCE.get(CargoBlueprints.recipe(blueprint));
        if (recipe == null) return Optional.empty();
        return CargoContainerOfferService.resolve(recipe.container().toString())
                .map(
                        offer -> {
                            var container = offer.container();
                            var materials =
                                    recipe.materials().itemCosts().stream()
                                            .map(
                                                    cost ->
                                                            new Material(
                                                                    cost.ingredient()
                                                                            .representative()
                                                                            .toString(),
                                                                    cost.count()))
                                            .toList();
                            return new CargoBlueprintDetails(
                                    offer.displayName(),
                                    offer.description(),
                                    container.allowedCargoClasses().iterator().next().id(),
                                    offer.stats().capacity(),
                                    offer.stats().emptyMass(),
                                    container.dispatchPoints(),
                                    TransportLabels.capabilities(
                                            container.transportCapabilities(), false),
                                    materials,
                                    CargoStructurePreviewSnapshot.readTemplate(
                                            level, container.template()));
                        });
    }

    public void write(FriendlyByteBuf b) {
        b.writeUtf(name, 512);
        b.writeUtf(description, 16384);
        b.writeUtf(medium, 32);
        b.writeVarInt(capacity);
        b.writeDouble(mass);
        b.writeVarInt(dispatch);
        b.writeVarInt(abilities.size());
        abilities.forEach(a -> b.writeUtf(a, 512));
        b.writeVarInt(materials.size());
        for (var m : materials) {
            b.writeUtf(m.item(), 256);
            b.writeVarInt(m.count());
        }
        CargoStructurePreviewSnapshot.write(b, preview);
    }

    public static CargoBlueprintDetails read(FriendlyByteBuf b) {
        String name = b.readUtf(512), description = b.readUtf(16384), medium = b.readUtf(32);
        int capacity = b.readVarInt();
        double mass = b.readDouble();
        int dispatch = b.readVarInt();
        int count = bounded(b.readVarInt(), 32);
        List<String> abilities = new ArrayList<>();
        for (int i = 0; i < count; i++) abilities.add(b.readUtf(512));
        count = bounded(b.readVarInt(), 8);
        List<Material> materials = new ArrayList<>();
        for (int i = 0; i < count; i++) materials.add(new Material(b.readUtf(256), b.readVarInt()));
        return new CargoBlueprintDetails(
                name,
                description,
                medium,
                capacity,
                mass,
                dispatch,
                abilities,
                materials,
                CargoStructurePreviewSnapshot.read(b));
    }

    private static int bounded(int count, int max) {
        if (count < 0 || count > max)
            throw new IllegalArgumentException("Invalid blueprint list size");
        return count;
    }
}

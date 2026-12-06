package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes;
import cn.or15.cargoverse.manufacturing.builder.CargoBlueprints;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.trade.CargoContainerOfferService;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Supplies blueprints from the catalog directly to a creative player or operator. */
public final class CargoBlueprintPrinterMenu extends AbstractContainerMenu {
    public record Entry(String id, String name) {}

    public final List<Entry> entries;
    private final BlockPos pos;

    public static boolean allowed(Player player) {
        return !player.isSpectator() && (player.isCreative() || player.hasPermissions(2));
    }

    public static List<Entry> catalog() {
        return CargoManufacturingRecipes.INSTANCE.ids().stream()
                .sorted()
                .map(
                        id -> {
                            var recipe = CargoManufacturingRecipes.INSTANCE.get(id);
                            var offer =
                                    CargoContainerOfferService.resolve(
                                                    recipe.container().toString())
                                            .orElse(null);
                            return offer == null || offer.container().isStarter()
                                    ? null
                                    : new Entry(id.toString(), offer.container().displayName());
                        })
                .filter(Objects::nonNull)
                .limit(4096)
                .toList();
    }

    public CargoBlueprintPrinterMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos(), readCatalog(buf));
    }

    private static List<Entry> readCatalog(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        if (count < 0 || count > 4096)
            throw new IllegalArgumentException("Blueprint catalog too large");
        var entries = new ArrayList<Entry>();
        for (int i = 0; i < count; i++) entries.add(new Entry(buf.readUtf(256), buf.readUtf(256)));
        return entries;
    }

    public CargoBlueprintPrinterMenu(int id, Inventory inv, BlockPos pos, List<Entry> entries) {
        super(ModMenus.CARGO_BLUEPRINT_PRINTER.get(), id);
        this.pos = pos.immutable();
        this.entries = List.copyOf(entries);
        for (int y = 0; y < 3; y++)
            for (int x = 0; x < 9; x++)
                addSlot(new Slot(inv, 9 + y * 9 + x, 8 + x * 18, 170 + y * 18));
        for (int x = 0; x < 9; x++) addSlot(new Slot(inv, x, 8 + x * 18, 228));
    }

    @Override
    public boolean stillValid(Player player) {
        return allowed(player)
                && player.mayBuild()
                && player.distanceToSqr(pos.getCenter()) <= 64
                && player.level().getBlockState(pos).is(ModBlocks.CARGO_BLUEPRINT_PRINTER.get());
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (player.level().isClientSide
                || !stillValid(player)
                || button < 1
                || button > entries.size()) return false;
        var entry = entries.get(button - 1);
        var recipe =
                CargoManufacturingRecipes.INSTANCE.get(
                        ResourceLocation.parse(entry.id()));
        if (recipe == null
                || CargoContainerOfferService.resolve(recipe.container().toString())
                        .filter(offer -> !offer.container().isStarter()).isEmpty())
            return false;
        var inventory = player.getInventory();
        var blueprint = CargoBlueprints.create(entry.id());
        // Inventory.add may silently discard items when a creative inventory is full.
        if (inventory.getFreeSlot() < 0 && inventory.getSlotWithRemainingSpace(blueprint) < 0)
            return false;
        if (!inventory.add(blueprint)) return false;
        broadcastChanges();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}

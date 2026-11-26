package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes;
import cn.or15.cargoverse.manufacturing.builder.*;
import cn.or15.cargoverse.registry.*;
import cn.or15.cargoverse.trade.CargoContainerOfferService;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/** Creative/operator test tool: full live blueprint catalog and a temporary output slot. */
public final class CargoBlueprintPrinterMenu extends AbstractContainerMenu {
    public record Entry(String id, String name) {}

    public final List<Entry> entries;
    private final BlockPos pos;
    private final SimpleContainer paper = new SimpleContainer(1);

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
        addSlot(
                new Slot(paper, 0, 26, 33) {
                    @Override
                    public boolean mayPlace(ItemStack item) {
                        return false;
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }
                });
        for (int y = 0; y < 3; y++)
            for (int x = 0; x < 9; x++)
                addSlot(new Slot(inv, 9 + y * 9 + x, 8 + x * 18, 138 + y * 18));
        for (int x = 0; x < 9; x++) addSlot(new Slot(inv, x, 8 + x * 18, 196));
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
                || button > entries.size()
                || !paper.getItem(0).isEmpty()) return false;
        var entry = entries.get(button - 1);
        var recipe =
                CargoManufacturingRecipes.INSTANCE.get(
                        net.minecraft.resources.ResourceLocation.parse(entry.id()));
        if (recipe == null
                || CargoContainerOfferService.resolve(recipe.container().toString())
                        .filter(offer -> !offer.container().isStarter()).isEmpty())
            return false;
        paper.setItem(0, CargoBlueprints.create(entry.id()));
        broadcastChanges();
        return true;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide) clearContainer(player, paper);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var item = slot.getItem();
        var previous = item.copy();
        if (index == 0) {
            if (!moveItemStackTo(item, 1, 37, true)) return ItemStack.EMPTY;
        } else return ItemStack.EMPTY;
        if (item.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return previous;
    }
}

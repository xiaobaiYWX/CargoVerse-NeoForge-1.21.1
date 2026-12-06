package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.CargoBuilderBlockEntity;
import cn.or15.cargoverse.manufacturing.builder.*;
import cn.or15.cargoverse.registry.ModMenus;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** Blueprint and material cards are read-only projections; this menu never holds inputs. */
public final class CargoBuilderMenu extends AbstractContainerMenu {
    public final CargoBuilderBlockEntity builder;
    private final SimpleContainer blueprintDisplay = new SimpleContainer(1);
    private final ContainerData rows = new SimpleContainerData(25);

    public CargoBuilderMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(
                id,
                inv,
                inv.player.level().getBlockEntity(buf.readBlockPos())
                                instanceof CargoBuilderBlockEntity be
                        ? be
                        : null);
    }

    public CargoBuilderMenu(int id, Inventory inv, CargoBuilderBlockEntity be) {
        super(ModMenus.CARGO_BUILDER.get(), id);
        builder = be;
        addSlot(
                new Slot(blueprintDisplay, 0, 31, 24) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }

                    @Override
                    public boolean mayPickup(Player player) {
                        return false;
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }
                });
        addDataSlots(rows);
        refreshRows();
    }

    private void refreshRows() {
        if (builder == null || builder.getLevel() == null || builder.getLevel().isClientSide)
            return;
        blueprintDisplay.setItem(0,builder.displayedBlueprint());
        if (builder.busy() && builder.job() != null && builder.job().contains("GuiMaterials")) {
            var frozen = builder.job().getList("GuiMaterials", net.minecraft.nbt.Tag.TAG_COMPOUND);
            rows.set(0, Math.min(8, frozen.size()));
            for (int i = 0; i < 8; i++) {
                var row = frozen.getCompound(i);
                var id = net.minecraft.resources.ResourceLocation.tryParse(row.getString("Item"));
                rows.set(
                        1 + i * 3,
                        id == null
                                ? 0
                                : BuiltInRegistries.ITEM.getId(BuiltInRegistries.ITEM.get(id)));
                rows.set(2 + i * 3, row.getInt("Required"));
                rows.set(3 + i * 3, row.getInt("Required"));
            }
            return;
        }
        var assessment = CargoBuilderMaterials.assess(builder);
        rows.set(0, assessment.requirements().size());
        for (int i = 0; i < 8; i++) {
            if (i < assessment.requirements().size()) {
                var r = assessment.requirements().get(i);
                rows.set(
                        1 + i * 3,
                        BuiltInRegistries.ITEM.getId(
                                BuiltInRegistries.ITEM.get(r.representative())));
                rows.set(2 + i * 3, r.required());
                rows.set(3 + i * 3, r.allocated());
            } else {
                rows.set(1 + i * 3, 0);
                rows.set(2 + i * 3, 0);
                rows.set(3 + i * 3, 0);
            }
        }
    }

    public int rowCount() {
        return rows.get(0);
    }

    public int required(int row) {
        return rows.get(2 + row * 3);
    }

    public int stored(int row) {
        return rows.get(3 + row * 3);
    }

    public ItemStack icon(int row) {
        return new ItemStack(BuiltInRegistries.ITEM.byId(rows.get(1 + row * 3) & 65535));
    }

    @Override
    public void broadcastChanges() {
        refreshRows();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player p) {
        return builder != null
                && !builder.isRemoved()
                && p.level() == builder.getLevel()
                && p.distanceToSqr(builder.getBlockPos().getCenter()) <= 64
                && builder.access(p);
    }

    @Override
    public boolean clickMenuButton(Player p, int button) {
        return false;
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        // Reject pickup, hotbar swaps, creative cloning, throwing and drag operations.
        if (slot >= 0) return;
        super.clicked(slot, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        return ItemStack.EMPTY;
    }
}

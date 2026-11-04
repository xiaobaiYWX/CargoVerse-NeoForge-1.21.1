package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.CargoBuilderBlockEntity;
import cn.or15.cargoverse.manufacturing.builder.CargoBlueprints;
import cn.or15.cargoverse.registry.*;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class CargoBuilderMenu extends AbstractContainerMenu {
    public final CargoBuilderBlockEntity builder;

    public CargoBuilderMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(
                id,
                inv,
                inv.player.level().getBlockEntity(buf.readBlockPos())
                                instanceof CargoBuilderBlockEntity found
                        ? found
                        : null);
    }

    public CargoBuilderMenu(int id, Inventory inv, CargoBuilderBlockEntity be) {
        super(ModMenus.CARGO_BUILDER.get(), id);
        builder = be;
        Container items = be == null ? new SimpleContainer(37) : be.inputs;
        addSlot(
                new Slot(items, 0, 8, 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return builder != null
                                && !builder.busy()
                                && CargoBlueprints.recipe(stack) != null;
                    }

                    @Override
                    public boolean mayPickup(Player player) {
                        return builder != null && !builder.busy();
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }
                });
        for (int y = 0; y < 4; y++)
            for (int x = 0; x < 9; x++)
                addSlot(new Slot(items, 1 + y * 9 + x, 8 + x * 18, 45 + y * 18));
        for (int y = 0; y < 3; y++)
            for (int x = 0; x < 9; x++)
                addSlot(new Slot(inv, 9 + y * 9 + x, 8 + x * 18, 145 + y * 18));
        for (int x = 0; x < 9; x++) addSlot(new Slot(inv, x, 8 + x * 18, 203));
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
        if (button != 0
                || !stillValid(p)
                || !(p instanceof net.minecraft.server.level.ServerPlayer server)) return false;
        return builder.start(server);
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        if (!stillValid(p) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(p)) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var old = stack.copy();
        if (index < 37) {
            if (!moveItemStackTo(stack, 37, 73, true)) return ItemStack.EMPTY;
        } else if (CargoBlueprints.recipe(stack) != null && !builder.busy()) {
            if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 1, 37, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return old;
    }
}

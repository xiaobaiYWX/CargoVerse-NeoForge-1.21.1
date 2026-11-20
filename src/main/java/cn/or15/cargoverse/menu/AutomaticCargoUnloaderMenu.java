package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.blockentity.AutomaticCargoUnloaderBlockEntity;
import cn.or15.cargoverse.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

public final class AutomaticCargoUnloaderMenu extends AbstractContainerMenu {
    private final AutomaticCargoUnloaderBlockEntity machine;
    private final DataSlot settings = DataSlot.standalone();

    public AutomaticCargoUnloaderMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory.player.level().getBlockEntity(buffer.readBlockPos()) instanceof AutomaticCargoUnloaderBlockEntity machine ? machine : null,
            buffer.readVarInt());
    }

    public AutomaticCargoUnloaderMenu(int id, AutomaticCargoUnloaderBlockEntity machine) {
        this(id, machine, settingsOf(machine));
    }

    private AutomaticCargoUnloaderMenu(int id, AutomaticCargoUnloaderBlockEntity machine, int initialSettings) {
        super(ModMenus.AUTOMATIC_CARGO_UNLOADER.get(), id);
        this.machine = machine;
        settings.set(initialSettings);
        addDataSlot(settings);
    }

    public static int encode(boolean existingOnly, boolean fixedAmount, int amount) {
        return (amount << 2) | (fixedAmount ? 2 : 0) | (existingOnly ? 1 : 0);
    }

    public static int settingsOf(AutomaticCargoUnloaderBlockEntity machine) {
        return encode(machine.existingOnly(), machine.fixedAmount(), machine.amount());
    }
    public boolean existingOnly() { return (settings.get() & 1) != 0; }
    public boolean fixedAmount() { return (settings.get() & 2) != 0; }
    public int amount() { return settings.get() >>> 2; }

    @Override public void broadcastChanges() {
        if (machine != null && machine.getLevel() != null && !machine.getLevel().isClientSide) settings.set(settingsOf(machine));
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        int amount = id >>> 2;
        if (!(player instanceof ServerPlayer) || !stillValid(player) || amount < 1
            || amount > AutomaticCargoUnloaderBlockEntity.MAX_AMOUNT) return false;
        machine.configure((id & 1) != 0, (id & 2) != 0, amount);
        player.closeContainer();
        return true;
    }

    @Override public boolean stillValid(Player player) {
        return machine != null && (player.level().isClientSide || player instanceof ServerPlayer server && machine.canConfigure(server));
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}

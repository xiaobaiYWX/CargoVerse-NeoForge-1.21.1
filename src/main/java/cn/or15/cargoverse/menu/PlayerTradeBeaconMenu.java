package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.trademap.TradeMapMarkerNames;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import static cn.or15.cargoverse.menu.BeaconSettingsLayout.*;

/** One per-viewer temporary compass, never stored in the tower or a capability. */
public final class PlayerTradeBeaconMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final PlayerTradePointAuxiliaryBlockEntity beacon;
    private final UUID openedCoreId;
    private final SimpleContainer compass = new SimpleContainer(1);
    private final String initialName;

    public PlayerTradeBeaconMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos(), buffer.readUtf(TradeMapMarkerNames.MAX_NAME_LENGTH));
    }
    private PlayerTradeBeaconMenu(int id, Inventory inventory, BlockPos pos, String name) {
        this(id, inventory, inventory.player.level().getBlockEntity(pos)
            instanceof PlayerTradePointAuxiliaryBlockEntity found ? found : null, pos, name);
    }
    public PlayerTradeBeaconMenu(int id, Inventory inventory, PlayerTradePointAuxiliaryBlockEntity beacon) {
        this(id, inventory, beacon, beacon.getBlockPos(), beacon.markerName());
    }
    private PlayerTradeBeaconMenu(int id, Inventory inventory, PlayerTradePointAuxiliaryBlockEntity beacon,
                                   BlockPos pos, String name) {
        super(ModMenus.PLAYER_TRADE_BEACON.get(), id);
        this.pos = pos.immutable();
        this.beacon = beacon;
        this.initialName = TradeMapMarkerNames.normalizeName(name);
        this.openedCoreId = beacon == null ? null : beacon.tradePointId();
        addSlot(new Slot(compass, 0, COMPASS_X, COMPASS_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.is(Items.COMPASS); }
            @Override public int getMaxStackSize() { return 1; }
        });
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, HOTBAR_Y));
    }
    public BlockPos blockPos() { return pos; }
    public String initialName() { return initialName; }

    @Override public boolean stillValid(Player player) {
        if (player.isSpectator() || player.distanceToSqr(pos.getCenter()) > 64) return false;
        if (player.level().isClientSide) return true;
        if (beacon == null || beacon.isRemoved() || !player.level().hasChunkAt(pos)
            || player.level().getBlockEntity(pos) != beacon
            || !(beacon.getBlockState().getBlock() instanceof PlayerTradeBeaconBlock)
            || !beacon.isWorldUiStructureValid()
            || !PlayerTradeFacilityAccess.isStatic(player.level(),pos)
            || !Objects.equals(openedCoreId,beacon.tradePointId())) return false;
        var core = beacon.core();
        return openedCoreId == null || core != null && core.canManage(player);
    }
    public boolean bindCompass(ServerPlayer player) {
        if (!stillValid(player)) return false;
        ItemStack stack = compass.getItem(0);
        if (!stack.is(Items.COMPASS) || stack.getCount() != 1) return false;
        // Reuse vanilla rendering, glint, translated item name and dimension behavior.
        // The target is a tower, not a lodestone POI: tracked=false prevents vanilla tick from clearing it.
        stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(
            Optional.of(GlobalPos.of(player.level().dimension(),pos)), false));
        compass.setChanged();
        broadcastChanges();
        player.playNotifySound(SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1, 1);
        player.displayClientMessage(Component.translatable("message.cargoverse.player_trade_beacon.compass_bound"),true);
        return true;
    }
    public boolean saveName(ServerPlayer player, String name) {
        if (!stillValid(player)) return false;
        beacon.updateBeaconBroadcastName(player,name);
        return true;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index == 0) {
            if (!moveItemStackTo(stack,1,slots.size(),true)) return ItemStack.EMPTY;
        } else if (!stack.is(Items.COMPASS) || !moveItemStackTo(stack,0,1,false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player,stack);
        return original;
    }
    @Override public void removed(Player player) {
        super.removed(player); // Vanilla returns a carried stack, including an unbound compass on the cursor.
        if (!player.level().isClientSide) clearContainer(player,compass);
    }
}

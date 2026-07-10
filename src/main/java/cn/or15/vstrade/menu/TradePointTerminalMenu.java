package cn.or15.vstrade.menu;

import cn.or15.vstrade.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public class TradePointTerminalMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final String instanceId;
    private final String tradePointId;
    private final String tradePointDefinitionId;
    private final int prosperityLevel;
    private final double activity;
    private final boolean adminMode;

    public TradePointTerminalMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(containerId, inventory, buf.readBlockPos(), buf.readUtf(64), buf.readUtf(64), buf.readUtf(256), buf.readVarInt(), buf.readDouble(), buf.readBoolean());
    }

    public TradePointTerminalMenu(int containerId, Inventory inventory, BlockPos blockPos, String instanceId, String tradePointId, String tradePointDefinitionId, int prosperityLevel, double activity, boolean adminMode) {
        super(ModMenus.TRADE_POINT_TERMINAL.get(), containerId);
        this.blockPos = blockPos;
        this.instanceId = instanceId == null ? "" : instanceId;
        this.tradePointId = tradePointId == null ? "" : tradePointId;
        this.tradePointDefinitionId = tradePointDefinitionId == null ? "" : tradePointDefinitionId;
        this.prosperityLevel = Math.max(0, prosperityLevel);
        this.activity = Math.max(0.0D, activity);
        this.adminMode = adminMode;
    }

    public static void writeSnapshot(FriendlyByteBuf buf, BlockPos blockPos, String instanceId, String tradePointId, String tradePointDefinitionId, int prosperityLevel, double activity, boolean adminMode) {
        buf.writeBlockPos(blockPos);
        buf.writeUtf(instanceId == null ? "" : instanceId, 64);
        buf.writeUtf(tradePointId == null ? "" : tradePointId, 64);
        buf.writeUtf(tradePointDefinitionId == null ? "" : tradePointDefinitionId, 256);
        buf.writeVarInt(Math.max(0, prosperityLevel));
        buf.writeDouble(Math.max(0.0D, activity));
        buf.writeBoolean(adminMode);
    }

    public BlockPos getBlockPos() { return this.blockPos; }
    public String getInstanceId() { return this.instanceId; }
    public String getTradePointId() { return this.tradePointId; }
    public String getTradePointDefinitionId() { return this.tradePointDefinitionId; }
    public int getProsperityLevel() { return this.prosperityLevel; }
    public double getActivity() { return this.activity; }
    public boolean isAdminMode() { return this.adminMode; }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }
}

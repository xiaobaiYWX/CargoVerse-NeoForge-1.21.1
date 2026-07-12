package cn.or15.vstrade.menu;

import cn.or15.vstrade.registry.ModMenus;
import cn.or15.vstrade.trade.TradePointEconomyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class TradePointTerminalMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final String instanceId;
    private final String tradePointId;
    private final String tradePointDefinitionId;
    private final int prosperityLevel;
    private final double activity;
    private final boolean adminMode;
    private final TradePointEconomyHelper.TradePointSnapshot snapshot;

    public TradePointTerminalMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(containerId, inventory, buf.readBlockPos(), buf.readUtf(64), buf.readUtf(64), buf.readUtf(256), readSnapshot(buf), buf.readBoolean());
    }

    public TradePointTerminalMenu(int containerId, Inventory inventory, BlockPos blockPos, String instanceId, String tradePointId, String tradePointDefinitionId, int prosperityLevel, double activity, boolean adminMode) {
        this(containerId, inventory, blockPos, instanceId, tradePointId, tradePointDefinitionId, TradePointEconomyHelper.TradePointSnapshot.empty(tradePointDefinitionId, prosperityLevel, activity), adminMode);
    }

    public TradePointTerminalMenu(int containerId,
                                  Inventory inventory,
                                  BlockPos blockPos,
                                  String instanceId,
                                  String tradePointId,
                                  String tradePointDefinitionId,
                                  TradePointEconomyHelper.TradePointSnapshot snapshot,
                                  boolean adminMode) {
        super(ModMenus.TRADE_POINT_TERMINAL.get(), containerId);
        this.blockPos = blockPos;
        this.instanceId = instanceId == null ? "" : instanceId;
        this.tradePointId = tradePointId == null ? "" : tradePointId;
        this.tradePointDefinitionId = tradePointDefinitionId == null ? "" : tradePointDefinitionId;
        this.snapshot = snapshot == null ? TradePointEconomyHelper.TradePointSnapshot.empty(this.tradePointDefinitionId, 0, 0.0D) : snapshot;
        this.prosperityLevel = Math.max(0, this.snapshot.prosperityLevel());
        this.activity = Math.max(0.0D, this.snapshot.activity());
        this.adminMode = adminMode;
    }

    public static void writeSnapshot(FriendlyByteBuf buf,
                                     BlockPos blockPos,
                                     String instanceId,
                                     String tradePointId,
                                     String tradePointDefinitionId,
                                     TradePointEconomyHelper.TradePointSnapshot snapshot,
                                     boolean adminMode) {
        buf.writeBlockPos(blockPos);
        buf.writeUtf(instanceId == null ? "" : instanceId, 64);
        buf.writeUtf(tradePointId == null ? "" : tradePointId, 64);
        buf.writeUtf(tradePointDefinitionId == null ? "" : tradePointDefinitionId, 256);
        writeSnapshotData(buf, snapshot == null ? TradePointEconomyHelper.TradePointSnapshot.empty(tradePointDefinitionId, 0, 0.0D) : snapshot);
        buf.writeBoolean(adminMode);
    }

    private static void writeSnapshotData(FriendlyByteBuf buf, TradePointEconomyHelper.TradePointSnapshot snapshot) {
        buf.writeUtf(snapshot.displayName() == null ? "" : snapshot.displayName(), 256);
        buf.writeVarInt(Math.max(0, snapshot.prosperityLevel()));
        buf.writeDouble(Math.max(0.0D, snapshot.prosperityExperience()));
        buf.writeVarInt(Math.max(0, snapshot.nextProsperityExperience()));
        buf.writeDouble(Math.max(0.0D, snapshot.activity()));
        buf.writeVarInt(Math.max(0, snapshot.recentTradeCount()));
        buf.writeVarLong(Math.max(0L, snapshot.ticksToNextDay()));
        buf.writeVarInt(Math.max(1, snapshot.initialRestockTime()));
        buf.writeDouble(Math.max(0.0D, snapshot.restockTimeModifier()));
        buf.writeVarInt(Math.max(1, snapshot.initialListCount()));
        buf.writeVarInt(Math.max(0, snapshot.displayCount()));
        buf.writeDouble(Math.max(0.0D, snapshot.overallSupply()));
        writeSupplyEntries(buf, snapshot.supplyEntries());
        writeStrings(buf, snapshot.highSensitivityCargoTypes(), 32);
        writeStrings(buf, snapshot.lowSensitivityCargoTypes(), 32);
    }

    private static TradePointEconomyHelper.TradePointSnapshot readSnapshot(FriendlyByteBuf buf) {
        String displayName = buf.readUtf(256);
        int prosperityLevel = buf.readVarInt();
        double prosperityExperience = buf.readDouble();
        int nextProsperityExperience = buf.readVarInt();
        double activity = buf.readDouble();
        int recentTradeCount = buf.readVarInt();
        long ticksToNextDay = buf.readVarLong();
        int initialRestockTime = buf.readVarInt();
        double restockTimeModifier = buf.readDouble();
        int initialListCount = buf.readVarInt();
        int displayCount = buf.readVarInt();
        double overallSupply = buf.readDouble();
        List<TradePointEconomyHelper.SupplyEntry> supplyEntries = readSupplyEntries(buf);
        List<String> highSensitivityCargoTypes = readStrings(buf);
        List<String> lowSensitivityCargoTypes = readStrings(buf);
        return new TradePointEconomyHelper.TradePointSnapshot(
            displayName,
            prosperityLevel,
            prosperityExperience,
            nextProsperityExperience,
            activity,
            recentTradeCount,
            ticksToNextDay,
            initialRestockTime,
            restockTimeModifier,
            initialListCount,
            displayCount,
            overallSupply,
            supplyEntries,
            highSensitivityCargoTypes,
            lowSensitivityCargoTypes
        );
    }

    private static void writeSupplyEntries(FriendlyByteBuf buf, List<TradePointEconomyHelper.SupplyEntry> entries) {
        List<TradePointEconomyHelper.SupplyEntry> safeEntries = entries == null ? List.of() : entries;
        buf.writeVarInt(Math.min(64, safeEntries.size()));
        for (int i = 0; i < Math.min(64, safeEntries.size()); i++) {
            TradePointEconomyHelper.SupplyEntry entry = safeEntries.get(i);
            buf.writeUtf(entry.cargoType() == null ? "" : entry.cargoType(), 32);
            buf.writeDouble(Math.max(0.0D, Math.min(1.0D, entry.supply())));
        }
    }

    private static List<TradePointEconomyHelper.SupplyEntry> readSupplyEntries(FriendlyByteBuf buf) {
        int count = Math.min(64, Math.max(0, buf.readVarInt()));
        List<TradePointEconomyHelper.SupplyEntry> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            out.add(new TradePointEconomyHelper.SupplyEntry(buf.readUtf(32), buf.readDouble()));
        }
        return List.copyOf(out);
    }

    private static void writeStrings(FriendlyByteBuf buf, List<String> values, int maxLength) {
        List<String> safeValues = values == null ? List.of() : values;
        buf.writeVarInt(Math.min(64, safeValues.size()));
        for (int i = 0; i < Math.min(64, safeValues.size()); i++) {
            buf.writeUtf(safeValues.get(i) == null ? "" : safeValues.get(i), maxLength);
        }
    }

    private static List<String> readStrings(FriendlyByteBuf buf) {
        int count = Math.min(64, Math.max(0, buf.readVarInt()));
        List<String> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            out.add(buf.readUtf(32));
        }
        return List.copyOf(out);
    }

    public BlockPos getBlockPos() { return this.blockPos; }
    public String getInstanceId() { return this.instanceId; }
    public String getTradePointId() { return this.tradePointId; }
    public String getTradePointDefinitionId() { return this.tradePointDefinitionId; }
    public int getProsperityLevel() { return this.prosperityLevel; }
    public double getActivity() { return this.activity; }
    public TradePointEconomyHelper.TradePointSnapshot getSnapshot() { return this.snapshot; }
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

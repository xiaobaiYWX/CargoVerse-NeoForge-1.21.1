package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.network.dto.TradePointSnapshot;
import cn.or15.cargoverse.network.dto.TradePointSupplyEntry;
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
    private final String tradePointId;
    private final String tradePointDefinitionId;
    private final int prosperityLevel;
    private final boolean adminMode;
    private final TradePointSnapshot snapshot;

    public TradePointTerminalMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(containerId, inventory, buf.readBlockPos(), buf.readUtf(64), buf.readUtf(256), readSnapshot(buf), buf.readBoolean());
    }

    public TradePointTerminalMenu(int containerId,
                                  Inventory inventory,
                                  BlockPos blockPos,
                                  String tradePointId,
                                  String tradePointDefinitionId,
                                  TradePointSnapshot snapshot,
                                  boolean adminMode) {
        super(ModMenus.TRADE_POINT_TERMINAL.get(), containerId);
        this.blockPos = blockPos;
        this.tradePointId = tradePointId == null ? "" : tradePointId;
        this.tradePointDefinitionId = tradePointDefinitionId == null ? "" : tradePointDefinitionId;
        this.snapshot = snapshot == null ? TradePointSnapshot.empty(this.tradePointDefinitionId, 0, 0.0D) : snapshot;
        this.prosperityLevel = Math.max(0, this.snapshot.prosperityLevel());
        this.adminMode = adminMode;
    }

    public static void writeSnapshot(FriendlyByteBuf buf,
                                     BlockPos blockPos,
                                     String tradePointId,
                                     String tradePointDefinitionId,
                                     TradePointSnapshot snapshot,
                                     boolean adminMode) {
        buf.writeBlockPos(blockPos);
        buf.writeUtf(tradePointId == null ? "" : tradePointId, 64);
        buf.writeUtf(tradePointDefinitionId == null ? "" : tradePointDefinitionId, 256);
        writeSnapshotData(buf, snapshot == null ? TradePointSnapshot.empty(tradePointDefinitionId, 0, 0.0D) : snapshot);
        buf.writeBoolean(adminMode);
    }

    public static void writeSnapshotData(FriendlyByteBuf buf, TradePointSnapshot snapshot) {
        buf.writeUtf(snapshot.displayName() == null ? "" : snapshot.displayName(), 256);
        buf.writeVarInt(Math.max(0, snapshot.prosperityLevel()));
        buf.writeDouble(Math.max(0.0D, snapshot.prosperityExperience()));
        buf.writeVarInt(Math.max(0, snapshot.nextProsperityExperience()));
        buf.writeDouble(Math.max(0.0D, snapshot.activity()));
        buf.writeDouble(Math.max(0, snapshot.currentDayTradeValue()));
        buf.writeVarLong(Math.max(0L, snapshot.ticksToNextDay()));
        buf.writeVarLong(Math.max(1L, snapshot.ticksPerDay()));
        writeSupplyEntries(buf, snapshot.supplyEntries());
        writeSupplyEntries(buf, snapshot.outputCargoUnitsEntries());
        writeStrings(buf, snapshot.outputResources(), 256);
        writeStrings(buf, snapshot.consumedResources(), 256);
    }

    public static TradePointSnapshot readSnapshot(FriendlyByteBuf buf) {
        String displayName = buf.readUtf(256);
        int prosperityLevel = buf.readVarInt();
        double prosperityExperience = buf.readDouble();
        int nextProsperityExperience = buf.readVarInt();
        double activity = buf.readDouble();
        double currentDayTradeValue = buf.readDouble();
        long ticksToNextDay = buf.readVarLong();
        long ticksPerDay = buf.readVarLong();
        List<TradePointSupplyEntry> supplyEntries = readSupplyEntries(buf);
        List<TradePointSupplyEntry> outputCargoUnitsEntries = readSupplyEntries(buf);
        List<String> outputResources = readStrings(buf);
        List<String> consumedResources = readStrings(buf);
        return new TradePointSnapshot(
            displayName,
            prosperityLevel,
            prosperityExperience,
            nextProsperityExperience,
            activity,
            currentDayTradeValue,
            ticksToNextDay,
            ticksPerDay,
            supplyEntries,
            outputCargoUnitsEntries,
            outputResources,
            consumedResources
        );
    }

    private static void writeSupplyEntries(FriendlyByteBuf buf, List<TradePointSupplyEntry> entries) {
        List<TradePointSupplyEntry> safeEntries = entries == null ? List.of() : entries;
        buf.writeVarInt(cn.or15.cargoverse.network.CargoGoodNetworkLimits.goodsCount(safeEntries.size()));
        for (int i = 0; i < cn.or15.cargoverse.network.CargoGoodNetworkLimits.goodsCount(safeEntries.size()); i++) {
            TradePointSupplyEntry entry = safeEntries.get(i);
            buf.writeUtf(entry.cargoGood() == null ? "" : entry.cargoGood(), 256);
            buf.writeDouble(Math.max(0.0D, entry.supply()));
            buf.writeDouble(Math.max(0.0D, entry.maxSupply()));
        }
    }

    private static List<TradePointSupplyEntry> readSupplyEntries(FriendlyByteBuf buf) {
        int count = cn.or15.cargoverse.network.CargoGoodNetworkLimits.goodsCount(buf.readVarInt());
        List<TradePointSupplyEntry> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            out.add(new TradePointSupplyEntry(buf.readUtf(256), buf.readDouble(), buf.readDouble()));
        }
        return List.copyOf(out);
    }

    private static void writeStrings(FriendlyByteBuf buf, List<String> values, int maxLength) {
        List<String> safeValues = values == null ? List.of() : values;
        buf.writeVarInt(cn.or15.cargoverse.network.CargoGoodNetworkLimits.goodsCount(safeValues.size()));
        for (int i = 0; i < cn.or15.cargoverse.network.CargoGoodNetworkLimits.goodsCount(safeValues.size()); i++) {
            buf.writeUtf(safeValues.get(i) == null ? "" : safeValues.get(i), maxLength);
        }
    }

    private static List<String> readStrings(FriendlyByteBuf buf) {
        int count = cn.or15.cargoverse.network.CargoGoodNetworkLimits.goodsCount(buf.readVarInt());
        List<String> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            out.add(buf.readUtf(256));
        }
        return List.copyOf(out);
    }

    public BlockPos getBlockPos() { return this.blockPos; }
    public String getTradePointId() { return this.tradePointId; }
    public String getTradePointDefinitionId() { return this.tradePointDefinitionId; }
    public int getProsperityLevel() { return this.prosperityLevel; }
    public TradePointSnapshot getSnapshot() { return this.snapshot; }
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

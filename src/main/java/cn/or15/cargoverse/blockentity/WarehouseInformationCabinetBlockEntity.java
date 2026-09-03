package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.WarehouseInformationCabinetBlock;
import cn.or15.cargoverse.network.dto.TradePointSupplyEntry;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.CargoGood;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointSnapshotFactory;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.terminal.WarehouseInformationCabinetSurfaces;
import cn.or15.cargoverse.worldui.terminal.WarehouseInformationCabinetWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Trade-point-bound inventory snapshot controller for the warehouse cabinet. */
public final class WarehouseInformationCabinetBlockEntity extends BlockEntity
    implements WorldUiController, TradePointInstanceBindingTarget {
    private static final int REFRESH_INTERVAL = 20;
    private static final int MAX_SYNCED_ENTRIES = 64;
    private static final int ENTRIES_PER_PAGE = 4;
    private String tradePointId = "";
    private long uiRevision;
    private List<TradePointSupplyEntry> inputEntries = List.of();
    private List<TradePointSupplyEntry> outputEntries = List.of();
    private int inputPage;
    private int outputPage;
    private boolean inputSelected = true;

    public WarehouseInformationCabinetBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WAREHOUSE_INFORMATION_CABINET.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  WarehouseInformationCabinetBlockEntity cabinet) {
        if (!(level instanceof ServerLevel)
            || (level.getGameTime() + pos.asLong()) % REFRESH_INTERVAL != 0L) return;
        cabinet.refreshInventory();
    }

    @Override
    public void bindTradePointInstance(String id) {
        setTradePointId(id);
    }

    public String tradePointId() {
        return TradePointIds.normalize(this.tradePointId);
    }

    public boolean hasTradePointBinding() {
        return !tradePointId().isBlank();
    }

    public boolean setTradePointId(String id) {
        String normalized = TradePointIds.normalize(id);
        if (normalized.equals(tradePointId())) return false;
        this.tradePointId = normalized;
        this.inputEntries = List.of();
        this.outputEntries = List.of();
        this.inputPage = 0;
        this.outputPage = 0;
        this.inputSelected = true;
        this.uiRevision++;
        refreshInventory();
        markUpdated();
        return true;
    }

    public List<TradePointSupplyEntry> inputEntries() {
        return this.inputEntries;
    }

    public List<TradePointSupplyEntry> outputEntries() {
        return this.outputEntries;
    }

    public int inputPage() {
        return clampedPage(this.inputPage, this.inputEntries.size());
    }

    public int outputPage() {
        return clampedPage(this.outputPage, this.outputEntries.size());
    }

    public boolean inputSelected() {
        return this.inputSelected;
    }

    public boolean selectInput() {
        return hasTradePointBinding() && selectMode(true);
    }

    public boolean selectOutput() {
        return hasTradePointBinding() && selectMode(false);
    }

    public boolean changeSelectedPage(int delta) {
        return hasTradePointBinding() && changePage(this.inputSelected, delta);
    }

    public long uiRevision() {
        return this.uiRevision;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel) refreshInventory();
    }

    @Override
    public boolean isWorldUiStructureValid() {
        return this.level != null && WarehouseInformationCabinetBlock.isComplete(
            this.level, this.worldPosition, getBlockState());
    }

    @Override
    public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        BlockState state = getBlockState();
        net.minecraft.core.Direction facing = state.hasProperty(
            WarehouseInformationCabinetBlock.FACING)
            ? state.getValue(WarehouseInformationCabinetBlock.FACING)
            : net.minecraft.core.Direction.NORTH;
        return new WorldUiTargetSnapshot(this.worldPosition,
            WarehouseInformationCabinetWorldUi.DEFINITION_ID, this.uiRevision,
            WarehouseInformationCabinetSurfaces.create(this.worldPosition, facing));
    }

    @Override
    protected void saveAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("TradePointId", this.tradePointId);
        tag.putLong("UiRevision", this.uiRevision);
        tag.putInt("InputPage", inputPage());
        tag.putInt("OutputPage", outputPage());
        tag.putBoolean("InputSelected", this.inputSelected);
    }

    @Override
    protected void loadAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        this.inputPage = Math.max(0, tag.getInt("InputPage"));
        this.outputPage = Math.max(0, tag.getInt("OutputPage"));
        this.inputSelected = !tag.contains("InputSelected")
            || tag.getBoolean("InputSelected");
        if (tag.contains("UiInputEntries", Tag.TAG_LIST)) {
            this.inputEntries = readEntries(tag.getList(
                "UiInputEntries", Tag.TAG_COMPOUND));
        }
        if (tag.contains("UiOutputEntries", Tag.TAG_LIST)) {
            this.outputEntries = readEntries(tag.getList(
                "UiOutputEntries", Tag.TAG_COMPOUND));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.put("UiInputEntries", writeEntries(this.inputEntries));
        tag.put("UiOutputEntries", writeEntries(this.outputEntries));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void refreshInventory() {
        if (!(this.level instanceof ServerLevel serverLevel)) return;
        if (!cn.or15.cargoverse.trade.TradePointRegistrationService.isActive(
            serverLevel, tradePointId())) {
            clearInventory();
            return;
        }
        var snapshot = TradePointSnapshotFactory.create(serverLevel, tradePointId());
        List<TradePointSupplyEntry> nextInputs = normalizeEntries(
            snapshot.supplyEntries());
        List<TradePointSupplyEntry> nextOutputs = normalizeEntries(
            snapshot.outputCargoUnitsEntries());
        if (nextInputs.equals(this.inputEntries)
            && nextOutputs.equals(this.outputEntries)) return;
        this.inputEntries = nextInputs;
        this.outputEntries = nextOutputs;
        this.inputPage = inputPage();
        this.outputPage = outputPage();
        this.uiRevision++;
        markUpdated();
    }

    private void clearInventory() {
        if (this.inputEntries.isEmpty() && this.outputEntries.isEmpty()
            && this.inputPage == 0 && this.outputPage == 0) return;
        this.inputEntries = List.of();
        this.outputEntries = List.of();
        this.inputPage = 0;
        this.outputPage = 0;
        this.uiRevision++;
        markUpdated();
    }

    private boolean changePage(boolean input, int delta) {
        if (delta == 0) return false;
        List<TradePointSupplyEntry> entries = input
            ? this.inputEntries : this.outputEntries;
        int pages = pageCount(entries.size());
        if (pages <= 1) return false;
        int current = input ? inputPage() : outputPage();
        int next = Math.floorMod(current + Integer.signum(delta), pages);
        if (input) this.inputPage = next;
        else this.outputPage = next;
        this.uiRevision++;
        markUpdated();
        return true;
    }

    private boolean selectMode(boolean input) {
        if (this.inputSelected == input) return false;
        this.inputSelected = input;
        this.uiRevision++;
        markUpdated();
        return true;
    }

    private static int clampedPage(int page, int entryCount) {
        return Math.min(Math.max(0, page), pageCount(entryCount) - 1);
    }

    private static int pageCount(int entryCount) {
        return Math.max(1, (Math.max(0, entryCount) + ENTRIES_PER_PAGE - 1)
            / ENTRIES_PER_PAGE);
    }

    private void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(),
                getBlockState(), 3);
        }
    }

    private static List<TradePointSupplyEntry> normalizeEntries(
        List<TradePointSupplyEntry> entries) {
        if (entries == null || entries.isEmpty()) return List.of();
        return entries.stream()
            .filter(java.util.Objects::nonNull)
            .map(entry -> new TradePointSupplyEntry(
                CargoGood.normalize(entry.cargoGood()),
                finiteNonNegative(entry.supply()),
                finiteNonNegative(entry.maxSupply())))
            .filter(entry -> !CargoGood.NONE.id().equals(entry.cargoGood()))
            .sorted(Comparator.comparing(TradePointSupplyEntry::cargoGood))
            .limit(MAX_SYNCED_ENTRIES)
            .toList();
    }

    private static ListTag writeEntries(List<TradePointSupplyEntry> entries) {
        ListTag result = new ListTag();
        entries.forEach(entry -> {
            CompoundTag row = new CompoundTag();
            row.putString("CargoGood", entry.cargoGood());
            row.putDouble("Supply", entry.supply());
            row.putDouble("MaxSupply", entry.maxSupply());
            result.add(row);
        });
        return result;
    }

    private static List<TradePointSupplyEntry> readEntries(ListTag tags) {
        List<TradePointSupplyEntry> result = new ArrayList<>();
        for (int index = 0; index < Math.min(tags.size(), MAX_SYNCED_ENTRIES); index++) {
            CompoundTag row = tags.getCompound(index);
            result.add(new TradePointSupplyEntry(row.getString("CargoGood"),
                row.getDouble("Supply"), row.getDouble("MaxSupply")));
        }
        return normalizeEntries(result);
    }

    private static double finiteNonNegative(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }
}

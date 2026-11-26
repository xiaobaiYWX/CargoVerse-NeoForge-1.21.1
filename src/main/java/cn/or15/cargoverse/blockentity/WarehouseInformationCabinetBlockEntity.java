package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.WarehouseInformationCabinetBlock;
import cn.or15.cargoverse.cargo.CargoNumbers;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.ItemCargoKey;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointDefinition;
import cn.or15.cargoverse.trade.TradePointDefinitionResolver;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.trade.TradePointTerminalBindingService;
import cn.or15.cargoverse.trade.TradePointPricingService;
import cn.or15.cargoverse.trade.TradePointState;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.WorldUiTargetCache;
import cn.or15.cargoverse.worldui.terminal.WarehouseInformationEntry;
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
import net.minecraft.resources.ResourceLocation;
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
    private List<WarehouseInformationEntry> entries = List.of();
    private int page;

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

    @Override public String boundTradePointInstanceId() {
        return tradePointId();
    }

    public String tradePointId() {
        return TradePointIds.normalize(this.tradePointId);
    }

    public boolean hasTradePointBinding() {
        return !tradePointId().isBlank();
    }

    private boolean setTradePointId(String id) {
        String normalized = TradePointIds.normalize(id);
        if (normalized.equals(tradePointId())) return false;
        this.tradePointId = normalized;
        this.entries = List.of();
        this.page = 0;
        this.uiRevision++;
        refreshInventory();
        markUpdated();
        return true;
    }

    public List<WarehouseInformationEntry> entries() {
        return this.entries;
    }

    public boolean inputMode() {
        return getBlockState().getBlock()
            instanceof WarehouseInformationCabinetBlock cabinet
            && cabinet.inventorySide()
                == WarehouseInformationCabinetBlock.InventorySide.INPUT;
    }

    public int page() {
        return clampedPage(this.page, selectedEntryCount());
    }

    public int selectedEntryCount() {
        return this.entries.size();
    }

    public boolean changeSelectedPage(int delta) {
        return hasTradePointBinding() && changePage(delta);
    }

    public long uiRevision() {
        return this.uiRevision;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        TradePointTerminalBindingService.trackLoaded(this);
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
        return WorldUiTargetCache.snapshot(this,
            WarehouseInformationCabinetWorldUi.DEFINITION_ID, this.uiRevision, 0,
            () -> WarehouseInformationCabinetSurfaces.create(this.worldPosition, facing));
    }

    @Override
    protected void saveAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("TradePointId", this.tradePointId);
        tag.putLong("UiRevision", this.uiRevision);
        tag.putInt("Page", page());
    }

    @Override
    protected void loadAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        this.page = tag.contains("Page") ? Math.max(0, tag.getInt("Page"))
            : Math.max(0, tag.getInt(inputMode() ? "InputPage" : "OutputPage"));
        if (tag.contains("UiEntries", Tag.TAG_LIST)) {
            this.entries = readEntries(tag.getList("UiEntries", Tag.TAG_COMPOUND));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.put("UiEntries", writeEntries(this.entries));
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
        TradePointDefinition definition = TradePointDefinitionResolver.resolveBound(
            serverLevel, tradePointId()).orElse(null);
        if (definition == null) {
            clearInventory();
            return;
        }
        TradePointState state = TradePointDayProcessor.recoveredState(
            serverLevel, tradePointId());
        List<WarehouseInformationEntry> next = inputMode()
            ? acquisitionEntries(state, definition)
            : saleEntries(state, definition);
        if (next.equals(this.entries)) return;
        this.entries = next;
        this.page = page();
        this.uiRevision++;
        markUpdated();
    }

    private void clearInventory() {
        if (this.entries.isEmpty() && this.page == 0) return;
        this.entries = List.of();
        this.page = 0;
        this.uiRevision++;
        markUpdated();
    }

    private boolean changePage(int delta) {
        if (delta == 0) return false;
        int pages = pageCount(selectedEntryCount());
        if (pages <= 1) return false;
        this.page = Math.floorMod(page() + Integer.signum(delta), pages);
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

    private List<WarehouseInformationEntry> acquisitionEntries(
        TradePointState state, TradePointDefinition definition) {
        return state.acquisitionGoods().stream()
            .map(ItemCargoKey::normalize).distinct()
            .map(good -> pricedEntry(state, definition, good,
                0.0D, 0.0D, true, true))
            .filter(java.util.Objects::nonNull)
            .sorted(Comparator.comparing(WarehouseInformationEntry::cargoGood))
            .limit(MAX_SYNCED_ENTRIES).toList();
    }

    private List<WarehouseInformationEntry> saleEntries(
        TradePointState state, TradePointDefinition definition) {
        return state.sales().stream()
            .map(entry -> pricedEntry(state, definition,
                entry.cargoGood().toString(), state.outputCargoUnits()
                    .getOrDefault(entry.cargoGood().toString(), 0.0D),
                entry.capacityPerGood(), !entry.createInventory(), false))
            .filter(java.util.Objects::nonNull)
            .sorted(Comparator.comparing(WarehouseInformationEntry::cargoGood))
            .limit(MAX_SYNCED_ENTRIES).toList();
    }

    private WarehouseInformationEntry pricedEntry(TradePointState state,
                                                   TradePointDefinition tradePoint,
                                                   String rawGood,
                                                   double supply,
                                                   double maxSupply,
                                                   boolean unlimited,
                                                   boolean acquisition) {
        String good = ItemCargoKey.normalize(rawGood);
        if (ItemCargoKey.NONE.id().equals(good)) return null;
        ResourceLocation id = ResourceLocation.tryParse(good);
        var definition = CargoDataReloadListener.INSTANCE.get().good(id).orElse(null);
        if (definition == null) return null;
        double modifier = acquisition
            ? TradePointPricingService.currentSellModifier(state, tradePoint, good)
            : TradePointPricingService.currentBuyModifier(state, tradePoint, good);
        int basePrice = TradePointPricingService.baseUnitPrice(state, good, acquisition);
        int unitPrice = CargoNumbers.roundedNonNegativeInt(basePrice * modifier);
        int priceDelta = unitPrice - basePrice;
        return new WarehouseInformationEntry(good, supply, maxSupply,
            unlimited, unitPrice, priceDelta,
            CurrencyService.displayAbbreviation(
                definition.tradeCurrency().toString()));
    }

    private static ListTag writeEntries(List<WarehouseInformationEntry> entries) {
        ListTag result = new ListTag();
        entries.forEach(entry -> {
            CompoundTag row = new CompoundTag();
            row.putString("ItemCargoKey", entry.cargoGood());
            row.putDouble("Supply", entry.supply());
            row.putDouble("MaxSupply", entry.maxSupply());
            row.putBoolean("Unlimited", entry.unlimited());
            row.putInt("UnitPrice", entry.unitPrice());
            row.putInt("PriceDelta", entry.priceDelta());
            row.putString("CurrencyName", entry.currencyName());
            result.add(row);
        });
        return result;
    }

    private static List<WarehouseInformationEntry> readEntries(ListTag tags) {
        List<WarehouseInformationEntry> result = new ArrayList<>();
        for (int index = 0; index < Math.min(tags.size(), MAX_SYNCED_ENTRIES); index++) {
            CompoundTag row = tags.getCompound(index);
            result.add(new WarehouseInformationEntry(row.getString("ItemCargoKey"),
                row.getDouble("Supply"), row.getDouble("MaxSupply"),
                row.getBoolean("Unlimited"), row.getInt("UnitPrice"),
                row.getInt("PriceDelta"), row.getString("CurrencyName")));
        }
        return result.stream()
            .filter(entry -> !ItemCargoKey.NONE.id().equals(entry.cargoGood()))
            .sorted(Comparator.comparing(WarehouseInformationEntry::cargoGood))
            .limit(MAX_SYNCED_ENTRIES).toList();
    }
}

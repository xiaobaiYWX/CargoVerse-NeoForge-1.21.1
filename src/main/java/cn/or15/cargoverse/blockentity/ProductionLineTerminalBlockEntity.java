package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.ProductionLineTerminalBlock;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import cn.or15.cargoverse.trade.TradePointProductionSlotService;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.trade.production.ResolvedProductionLine;
import cn.or15.cargoverse.trade.production.TradePointProductionLayout;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.terminal.ProductionLineTerminalSurfaces;
import cn.or15.cargoverse.worldui.terminal.ProductionLineTerminalWorldUi;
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
import java.util.List;
import java.util.Objects;

/** Trade-point-bound controller, display snapshot and page state for the terminal. */
public final class ProductionLineTerminalBlockEntity extends BlockEntity
    implements WorldUiController, TradePointInstanceBindingTarget {
    private static final int REFRESH_INTERVAL = 40;
    private static final int MAX_SYNCED_LINES = 1024;
    private String tradePointId = "";
    private int selectedLine;
    private int selectedSlot;
    private long revision;
    private List<ProductionLineView> lines = List.of();
    private List<String> lineSlots = emptySlots();

    public ProductionLineTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PRODUCTION_LINE_TERMINAL.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  ProductionLineTerminalBlockEntity terminal) {
        if (!(level instanceof ServerLevel serverLevel)
            || (serverLevel.getGameTime() + pos.asLong()) % REFRESH_INTERVAL != 0L) return;
        terminal.refreshLines();
    }

    @Override
    public void bindTradePointInstance(String id) {
        String normalized = TradePointIds.normalize(id);
        if (normalized.isBlank() || normalized.equals(this.tradePointId)) return;
        this.tradePointId = normalized;
        this.lines = List.of();
        this.lineSlots = emptySlots();
        this.selectedLine = 0;
        this.selectedSlot = 0;
        markUpdated();
    }

    public String effectiveTradePointId() {
        return TradePointIds.normalize(this.tradePointId);
    }

    public boolean hasTradePointBinding() {
        return !effectiveTradePointId().isBlank();
    }

    public List<ProductionLineView> productionLines() {
        return this.lines;
    }

    public int selectedLine() {
        return this.selectedLine;
    }

    public int selectedSlot() {
        return this.selectedSlot;
    }

    public List<String> lineSlots() {
        return this.lineSlots;
    }

    public long revision() {
        return this.revision;
    }

    public boolean selectPreviousLine() {
        return selectRelative(-1);
    }

    public boolean selectNextLine() {
        return selectRelative(1);
    }

    public boolean selectPreviousSlot() {
        return selectSlotRelative(-1);
    }

    public boolean selectNextSlot() {
        return selectSlotRelative(1);
    }

    public TradePointProductionSlotService.Result toggleSelectedSlot() {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return TradePointProductionSlotService.Result.INVALID;
        }
        String selectedKey = this.lines.isEmpty() ? ""
            : this.lines.get(this.selectedLine).lineKey();
        TradePointProductionSlotService.Result result = TradePointProductionSlotService.toggle(
            serverLevel, effectiveTradePointId(), this.selectedSlot, selectedKey);
        if (result == TradePointProductionSlotService.Result.ADDED
            || result == TradePointProductionSlotService.Result.REMOVED) refreshLines();
        return result;
    }

    private boolean selectRelative(int delta) {
        if (!hasTradePointBinding() || !(this.level instanceof ServerLevel)
            || this.lines.isEmpty()) return false;
        this.selectedLine = Math.floorMod(this.selectedLine + delta, this.lines.size());
        this.revision++;
        markUpdated();
        return true;
    }

    private boolean selectSlotRelative(int delta) {
        if (!hasTradePointBinding() || !(this.level instanceof ServerLevel)) return false;
        this.selectedSlot = Math.floorMod(this.selectedSlot + delta,
            TradePointProductionLayout.SLOT_COUNT);
        this.revision++;
        markUpdated();
        return true;
    }

    public String tradePointId() {
        return effectiveTradePointId();
    }

    public boolean setTradePointId(String id) {
        String normalized = TradePointIds.normalize(id);
        if (normalized.equals(effectiveTradePointId())) return false;
        this.tradePointId = normalized;
        this.lines = List.of();
        this.lineSlots = emptySlots();
        this.selectedLine = 0;
        this.selectedSlot = 0;
        this.revision++;
        refreshLines();
        markUpdated();
        return true;
    }

    private void refreshLines() {
        if (!(this.level instanceof ServerLevel serverLevel)) return;
        // A structure-generated UUID waits for the main trade-point terminal to
        // register its definition. This prevents an early fallback layout from
        // becoming the permanent production layout for that instance.
        if (!TradePointRegistrationService.isActive(serverLevel,
            this.tradePointId)) {
            clearLines();
            return;
        }
        TradePointProductionLayout layout = TradePointDayProcessor
            .recoveredState(serverLevel, effectiveTradePointId()).productionLayout();
        List<ProductionLineView> refreshed = layout.selectedLines().stream()
            .limit(MAX_SYNCED_LINES)
            .map(ProductionLineTerminalBlockEntity::view)
            .toList();
        List<String> refreshedSlots = layout.lineSlots();
        int normalizedSelection = refreshed.isEmpty() ? 0
            : Math.min(this.selectedLine, refreshed.size() - 1);
        if (refreshed.equals(this.lines) && refreshedSlots.equals(this.lineSlots)
            && normalizedSelection == this.selectedLine) return;
        this.lines = refreshed;
        this.lineSlots = refreshedSlots;
        this.selectedLine = normalizedSelection;
        this.revision++;
        markUpdated();
    }

    private void clearLines() {
        List<String> empty = emptySlots();
        if (this.lines.isEmpty() && this.lineSlots.equals(empty)
            && this.selectedLine == 0 && this.selectedSlot == 0) return;
        this.lines = List.of();
        this.lineSlots = empty;
        this.selectedLine = 0;
        this.selectedSlot = 0;
        this.revision++;
        markUpdated();
    }

    private static ProductionLineView view(ResolvedProductionLine line) {
        List<CargoAmountView> inputs = line.inputs().stream()
            .filter(input -> input.amount() > 0.0D)
            .map(input -> new CargoAmountView(input.cargoGood().toString(), input.amount()))
            .toList();
        return new ProductionLineView(TradePointProductionLayout.lineKey(line), line.displayName(), inputs,
            new CargoAmountView(line.output().cargoGood().toString(), line.output().amount()));
    }

    @Override
    public boolean isWorldUiStructureValid() {
        return this.level != null && ProductionLineTerminalBlock.isComplete(
            this.level, this.worldPosition, getBlockState());
    }

    @Override
    public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        BlockState state = getBlockState();
        net.minecraft.core.Direction facing = state.hasProperty(ProductionLineTerminalBlock.FACING)
            ? state.getValue(ProductionLineTerminalBlock.FACING)
            : net.minecraft.core.Direction.NORTH;
        return new WorldUiTargetSnapshot(this.worldPosition,
            ProductionLineTerminalWorldUi.DEFINITION_ID, this.revision,
            ProductionLineTerminalSurfaces.create(this.worldPosition, facing));
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel) refreshLines();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("TradePointId", this.tradePointId);
        tag.putInt("SelectedLine", this.selectedLine);
        tag.putInt("SelectedSlot", this.selectedSlot);
        tag.putLong("UiRevision", this.revision);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.selectedLine = Math.max(0, tag.getInt("SelectedLine"));
        this.selectedSlot = Math.max(0, Math.min(tag.getInt("SelectedSlot"),
            TradePointProductionLayout.SLOT_COUNT - 1));
        this.revision = Math.max(0L, tag.getLong("UiRevision"));
        if (tag.contains("UiLines", Tag.TAG_LIST)) {
            this.lines = readLines(tag.getList("UiLines", Tag.TAG_COMPOUND));
            if (this.lines.isEmpty()) this.selectedLine = 0;
            else this.selectedLine = Math.min(this.selectedLine, this.lines.size() - 1);
        }
        this.lineSlots = readSlots(tag.getList("UiSlots", Tag.TAG_COMPOUND));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.put("UiLines", writeLines(this.lines));
        tag.put("UiSlots", writeSlots(this.lineSlots));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private static ListTag writeLines(List<ProductionLineView> lines) {
        ListTag result = new ListTag();
        for (ProductionLineView line : lines) {
            CompoundTag tag = new CompoundTag();
            tag.putString("LineKey", line.lineKey());
            tag.putString("DisplayName", line.displayName());
            ListTag inputs = new ListTag();
            line.inputs().forEach(input -> inputs.add(writeCargo(input)));
            tag.put("Inputs", inputs);
            tag.put("Output", writeCargo(line.output()));
            result.add(tag);
        }
        return result;
    }

    private static CompoundTag writeCargo(CargoAmountView cargo) {
        CompoundTag tag = new CompoundTag();
        tag.putString("CargoGood", cargo.cargoGood());
        tag.putDouble("Amount", cargo.amount());
        return tag;
    }

    private static List<ProductionLineView> readLines(ListTag tags) {
        List<ProductionLineView> result = new ArrayList<>();
        for (int index = 0; index < tags.size() && index < MAX_SYNCED_LINES; index++) {
            CompoundTag tag = tags.getCompound(index);
            String lineKey = tag.getString("LineKey").trim();
            String displayName = tag.getString("DisplayName").trim();
            if (lineKey.isBlank() || displayName.isBlank()
                || !tag.contains("Output", Tag.TAG_COMPOUND)) continue;
            List<CargoAmountView> inputs = new ArrayList<>();
            ListTag inputTags = tag.getList("Inputs", Tag.TAG_COMPOUND);
            for (int inputIndex = 0; inputIndex < inputTags.size(); inputIndex++) {
                CargoAmountView input = readCargo(inputTags.getCompound(inputIndex));
                if (input != null) inputs.add(input);
            }
            CargoAmountView output = readCargo(tag.getCompound("Output"));
            if (output != null) result.add(new ProductionLineView(lineKey, displayName, inputs, output));
        }
        return List.copyOf(result);
    }

    private static CargoAmountView readCargo(CompoundTag tag) {
        String id = tag.getString("CargoGood").trim();
        double amount = tag.getDouble("Amount");
        return id.isBlank() || !Double.isFinite(amount) || amount < 0.0D
            ? null : new CargoAmountView(id, amount);
    }

    private static ListTag writeSlots(List<String> slots) {
        ListTag result = new ListTag();
        for (int index = 0; index < TradePointProductionLayout.SLOT_COUNT; index++) {
            CompoundTag row = new CompoundTag();
            row.putString("LineKey", index < slots.size() ? slots.get(index) : "");
            result.add(row);
        }
        return result;
    }

    private static List<String> readSlots(ListTag tags) {
        List<String> result = new ArrayList<>(emptySlots());
        for (int index = 0; index < Math.min(tags.size(), result.size()); index++) {
            result.set(index, tags.getCompound(index).getString("LineKey").trim());
        }
        return List.copyOf(result);
    }

    private static List<String> emptySlots() {
        return List.copyOf(java.util.Collections.nCopies(
            TradePointProductionLayout.SLOT_COUNT, ""));
    }

    public record ProductionLineView(String lineKey,
                                     String displayName,
                                     List<CargoAmountView> inputs,
                                     CargoAmountView output) {
        public ProductionLineView {
            Objects.requireNonNull(lineKey, "lineKey");
            Objects.requireNonNull(displayName, "displayName");
            inputs = List.copyOf(inputs);
            Objects.requireNonNull(output, "output");
        }
    }

    public record CargoAmountView(String cargoGood, double amount) {
        public CargoAmountView {
            Objects.requireNonNull(cargoGood, "cargoGood");
            if (cargoGood.isBlank() || !Double.isFinite(amount) || amount < 0.0D) {
                throw new IllegalArgumentException("Invalid production-line cargo view");
            }
        }
    }
}

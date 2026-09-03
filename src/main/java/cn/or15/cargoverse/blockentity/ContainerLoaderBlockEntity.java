package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.ContainerLoaderBlock;
import cn.or15.cargoverse.cargo.CargoAffixHelper;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoSpatialIndex;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.CargoGood;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointInventoryService;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointDefinitionResolver;
import cn.or15.cargoverse.trade.TradePointPricingService;
import cn.or15.cargoverse.trade.CargoLoadingService;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderSurfaces;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/** Trade-point-bound container scanner and packaged instrument controller. */
public final class ContainerLoaderBlockEntity extends BlockEntity
    implements WorldUiController, TradePointInstanceBindingTarget {
    private static final int REFRESH_INTERVAL = 10;
    private static final int DEFAULT_SCAN_SIZE = 5;
    private String tradePointId = "";
    private long uiRevision;
    private long selectedContainerId = -1L;
    private int selectedCargoIndex;
    private double requestedUnits = 1.0D;
    private int scanOffsetX;
    private int scanOffsetY;
    private int scanOffsetZ;
    private int scanWidthX = DEFAULT_SCAN_SIZE;
    private int scanWidthY = DEFAULT_SCAN_SIZE;
    private int scanWidthZ = DEFAULT_SCAN_SIZE;
    private ContainerLoaderDisplaySnapshot display =
        ContainerLoaderDisplaySnapshot.EMPTY;

    public ContainerLoaderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONTAINER_LOADER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  ContainerLoaderBlockEntity loader) {
        if (!(level instanceof ServerLevel)
            || (level.getGameTime() + pos.asLong()) % REFRESH_INTERVAL != 0L) return;
        ContainerLoaderBlock.removeLegacyPlaceholder(level, pos,
            state.getValue(ContainerLoaderBlock.FACING));
        loader.refreshDisplay();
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
        this.selectedCargoIndex = 0;
        this.uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public void setTradeConfig(String id, int offsetX, int offsetY, int offsetZ,
                               int widthX, int widthY, int widthZ) {
        String normalized = TradePointIds.normalize(id);
        this.tradePointId = normalized;
        this.scanOffsetX = clampOffset(offsetX);
        this.scanOffsetY = clampOffset(offsetY);
        this.scanOffsetZ = clampOffset(offsetZ);
        this.scanWidthX = clampSize(widthX);
        this.scanWidthY = clampSize(widthY);
        this.scanWidthZ = clampSize(widthZ);
        this.selectedContainerId = -1L;
        this.selectedCargoIndex = 0;
        this.uiRevision++;
        refreshDisplay();
        markUpdated();
    }

    public int scanOffsetX() { return this.scanOffsetX; }
    public int scanOffsetY() { return this.scanOffsetY; }
    public int scanOffsetZ() { return this.scanOffsetZ; }
    public int scanWidthX() { return this.scanWidthX; }
    public int scanWidthY() { return this.scanWidthY; }
    public int scanWidthZ() { return this.scanWidthZ; }

    public ContainerLoaderDisplaySnapshot display() {
        return this.display;
    }

    public long uiRevision() {
        return this.uiRevision;
    }

    public double requestedUnits() {
        return this.requestedUnits;
    }

    public boolean setRequestedUnits(double value) {
        if (!hasTradePointBinding()) return false;
        double next = ContainerLoaderWorldUi.AMOUNT_SLIDER.quantize(value);
        if (Math.abs(next - this.requestedUnits) < 1.0E-9D) return true;
        this.requestedUnits = next;
        this.uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean changeSelectedCargo(int delta) {
        if (!hasTradePointBinding() || delta == 0
            || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        CargoContainerInstance container = selectedContainer(serverLevel);
        List<CargoOption> options = availableOptions(serverLevel, container);
        if (options.size() <= 1) return false;
        this.selectedCargoIndex = Math.floorMod(
            this.selectedCargoIndex + Integer.signum(delta), options.size());
        this.uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean changeSelectedContainer(int delta) {
        if (!hasTradePointBinding() || delta == 0
            || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        List<CargoContainerInstance> containers = nearbyContainers(serverLevel);
        if (containers.size() <= 1) return false;
        int currentIndex = 0;
        for (int index = 0; index < containers.size(); index++) {
            if (containers.get(index).containerId() == this.selectedContainerId) {
                currentIndex = index;
                break;
            }
        }
        CargoContainerInstance selected = containers.get(Math.floorMod(
            currentIndex + Integer.signum(delta), containers.size()));
        this.selectedContainerId = selected.containerId();
        this.selectedCargoIndex = 0;
        this.uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean loadSelectedCargo(ServerPlayer player) {
        if (!hasTradePointBinding() || player == null
            || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        CargoContainerInstance container = selectedContainer(serverLevel);
        List<CargoOption> options = availableOptions(serverLevel, container);
        if (container == null || options.isEmpty()) {
            player.displayClientMessage(net.minecraft.network.chat.Component
                .translatable("display.cargoverse.container_loader.no_compatible_cargo"),
                true);
            return false;
        }
        int index = Math.min(this.selectedCargoIndex, options.size() - 1);
        CargoOption selected = options.get(index);
        CargoLoadingService.Result result = CargoLoadingService.tryLoadAtTradePoint(
            player, tradePointId(), container.containerId(),
            selected.cargoGood(), (int) Math.round(this.requestedUnits));
        player.displayClientMessage(result.message(), true);
        refreshDisplay();
        return result.success();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel) refreshDisplay();
    }

    @Override
    public boolean isWorldUiStructureValid() {
        return this.level != null && ContainerLoaderBlock.isComplete(
            this.level, this.worldPosition, getBlockState());
    }

    @Override
    public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        BlockState state = getBlockState();
        Direction facing = state.hasProperty(ContainerLoaderBlock.FACING)
            ? state.getValue(ContainerLoaderBlock.FACING) : Direction.NORTH;
        return new WorldUiTargetSnapshot(this.worldPosition,
            ContainerLoaderWorldUi.DEFINITION_ID, this.uiRevision,
            ContainerLoaderSurfaces.create(this.worldPosition, facing,
                this.requestedUnits));
    }

    @Override
    protected void saveAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("TradePointId", this.tradePointId);
        tag.putLong("UiRevision", this.uiRevision);
        tag.putLong("SelectedContainerId", this.selectedContainerId);
        tag.putInt("SelectedCargoIndex", this.selectedCargoIndex);
        tag.putDouble("RequestedUnits", this.requestedUnits);
        tag.putInt("ScanOffsetX", this.scanOffsetX);
        tag.putInt("ScanOffsetY", this.scanOffsetY);
        tag.putInt("ScanOffsetZ", this.scanOffsetZ);
        tag.putInt("ScanWidthX", this.scanWidthX);
        tag.putInt("ScanWidthY", this.scanWidthY);
        tag.putInt("ScanWidthZ", this.scanWidthZ);
    }

    @Override
    protected void loadAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        this.selectedContainerId = tag.contains("SelectedContainerId")
            ? tag.getLong("SelectedContainerId") : -1L;
        this.selectedCargoIndex = Math.max(0, tag.getInt("SelectedCargoIndex"));
        if (tag.contains("RequestedUnits")) {
            this.requestedUnits = ContainerLoaderWorldUi.AMOUNT_SLIDER.quantize(
                tag.getDouble("RequestedUnits"));
        }
        this.scanOffsetX = clampOffset(tag.getInt("ScanOffsetX"));
        this.scanOffsetY = clampOffset(tag.getInt("ScanOffsetY"));
        this.scanOffsetZ = clampOffset(tag.getInt("ScanOffsetZ"));
        this.scanWidthX = tag.contains("ScanWidthX")
            ? clampSize(tag.getInt("ScanWidthX")) : DEFAULT_SCAN_SIZE;
        this.scanWidthY = tag.contains("ScanWidthY")
            ? clampSize(tag.getInt("ScanWidthY")) : DEFAULT_SCAN_SIZE;
        this.scanWidthZ = tag.contains("ScanWidthZ")
            ? clampSize(tag.getInt("ScanWidthZ")) : DEFAULT_SCAN_SIZE;
        if (tag.contains("UiDisplay", Tag.TAG_COMPOUND)) {
            this.display = ContainerLoaderDisplaySnapshot.read(
                tag.getCompound("UiDisplay"));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.put("UiDisplay", this.display.write());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void refreshDisplay() {
        if (!(this.level instanceof ServerLevel serverLevel)) return;
        ContainerLoaderDisplaySnapshot next = scanDisplay(serverLevel);
        if (next.equals(this.display)) return;
        this.display = next;
        this.uiRevision++;
        markUpdated();
    }

    private ContainerLoaderDisplaySnapshot scanDisplay(ServerLevel serverLevel) {
        if (!cn.or15.cargoverse.trade.TradePointRegistrationService.isActive(
            serverLevel, tradePointId())) {
            this.selectedContainerId = -1L;
            this.selectedCargoIndex = 0;
            return ContainerLoaderDisplaySnapshot.EMPTY;
        }
        CargoContainerInstance instance = selectedContainer(serverLevel);
        if (instance == null) {
            this.selectedContainerId = -1L;
            this.selectedCargoIndex = 0;
            return ContainerLoaderDisplaySnapshot.emptyWithRequestedUnits(
                (int) Math.round(this.requestedUnits));
        }
        if (this.selectedContainerId != instance.containerId()) {
            this.selectedContainerId = instance.containerId();
            this.selectedCargoIndex = 0;
        }
        List<CargoOption> options = availableOptions(serverLevel, instance);
        if (options.isEmpty()) this.selectedCargoIndex = 0;
        else this.selectedCargoIndex = Math.min(this.selectedCargoIndex,
            options.size() - 1);
        CargoOption selected = options.isEmpty() ? null
            : options.get(this.selectedCargoIndex);

        int currentUnits = instance.hasCargo() ? instance.load().units() : 0;
        int capacity = selected == null
            ? instance.hasCargo()
                ? instance.container().capacityFor(instance.load().goodId())
                : instance.container().capacity()
            : instance.container().capacityFor(selected.cargoGood());
        int requested = (int) Math.round(this.requestedUnits);
        boolean capacityExceeded = selected != null
            && (long) currentUnits + requested > capacity;
        double durability = instance.maxDurability() <= 0.0D ? 0.0D
            : instance.durability() / instance.maxDurability();
        double selectedMass = selected == null ? 0.0D
            : selected.unitMass() * requested;
        String containerName = instance.container().displayName().isBlank()
            ? instance.containerDefinitionId() : instance.container().displayName();
        return new ContainerLoaderDisplaySnapshot(
            instance.containerId(), containerName,
            instance.hasCargo() ? instance.load().cargoGood()
                : CargoGood.NONE.id(),
            currentUnits, capacity,
            instance.totalMass(), durability,
            selected == null ? CargoGood.NONE.id() : selected.cargoGood(),
            selected == null ? "" : selected.displayName(),
            selected == null ? "" : selected.affixIdsRaw(),
            selected == null ? 0.0D : selected.stock(),
            selected == null ? 0.0D : selected.maximumStock(),
            selected == null ? 0.0D : selected.unitMass(),
            selected == null ? 0 : selected.totalPrice(requested),
            selected == null ? "" : selected.currencyName(),
            requested, selectedMass, capacityExceeded);
    }

    private CargoContainerInstance selectedContainer(ServerLevel serverLevel) {
        List<CargoContainerInstance> containers = nearbyContainers(serverLevel);
        if (containers.isEmpty()) return null;
        return containers.stream()
            .filter(value -> value.containerId() == this.selectedContainerId)
            .findFirst().orElse(containers.getFirst());
    }

    private List<CargoContainerInstance> nearbyContainers(
        ServerLevel serverLevel) {
        double centerX = this.worldPosition.getX() + 0.5D + this.scanOffsetX;
        double centerZ = this.worldPosition.getZ() + 0.5D + this.scanOffsetZ;
        double minY = this.worldPosition.getY() + this.scanOffsetY;
        double centerY = minY + this.scanWidthZ / 2.0D;
        double minX = centerX - this.scanWidthX / 2.0D;
        double maxX = centerX + this.scanWidthX / 2.0D;
        double minZ = centerZ - this.scanWidthY / 2.0D;
        double maxZ = centerZ + this.scanWidthY / 2.0D;
        double maxY = minY + this.scanWidthZ;
        Vec3 scanCenter = new Vec3(centerX, centerY, centerZ);
        CargoInstanceRepository repository = CargoInstanceRepository.get(serverLevel);
        return repository.queryPhysicalBounds(
                minX, minY, minZ, maxX, maxY, maxZ)
            .stream()
            .sorted(Comparator.comparingDouble(
                    (CargoSpatialIndex.IndexedCargo indexed) ->
                        distanceSquared(indexed, scanCenter))
                .thenComparingLong(CargoSpatialIndex.IndexedCargo::containerId))
            .map(indexed -> repository.findById(indexed.containerId()))
            .filter(java.util.Objects::nonNull)
            .toList();
    }

    private List<CargoOption> availableOptions(ServerLevel level,
                                               CargoContainerInstance container) {
        if (container == null) return List.of();
        try {
            var data = CargoDataReloadListener.INSTANCE.get();
            String loadedGood = container.hasCargo()
                ? container.load().cargoGood() : CargoGood.NONE.id();
            return TradePointDayProcessor.recoveredState(level, tradePointId())
                .outputCargoUnits().keySet().stream()
                .sorted()
                .filter(id -> TradePointInventoryService.outputUnits(
                    level, tradePointId(), id) >= 1.0D)
                .filter(container.container()::supports)
                .filter(id -> !container.hasCargo() || loadedGood.equals(id))
                .map(ResourceLocation::tryParse)
                .filter(java.util.Objects::nonNull)
                .map(data::good)
                .flatMap(java.util.Optional::stream)
                .map(good -> option(level, container, good))
                .toList();
        } catch (RuntimeException ignored) {
            return List.of();
        }
    }

    private CargoOption option(ServerLevel level,
                               CargoContainerInstance container,
                               CargoGoodDefinition good) {
        String id = good.id().toString();
        double stock = TradePointInventoryService.outputUnits(level,
            tradePointId(), id);
        var pointState = TradePointDayProcessor.recoveredState(level,
            tradePointId());
        double maximumStock = TradePointDefinitionResolver.resolve(level,
            tradePointId()).outputCapacity(pointState.prosperityLevel());
        double priceModifier = TradePointPricingService.currentBuyModifier(
            level, tradePointId(), id);
        String currencyId = container.hasCargo()
            && !container.load().settlementCurrencyId().isBlank()
            ? container.load().settlementCurrencyId()
            : good.tradeCurrency().toString();
        String affixes = CargoAffixHelper.serializeAffixIds(
            good.transportRequirements().stream()
                .map(spec -> spec.id().toString()).toList());
        return new CargoOption(id, good.displayName(), good.unitMass(),
            affixes, stock, maximumStock, good.baseValue(), priceModifier,
            CurrencyService.displayName(currencyId));
    }

    private static double distanceSquared(CargoSpatialIndex.IndexedCargo cargo,
                                          Vec3 point) {
        double dx = cargo.x() - point.x;
        double dy = cargo.y() - point.y;
        double dz = cargo.z() - point.z;
        return dx * dx + dy * dy + dz * dz;
    }

    private static int clampOffset(int value) {
        return Math.clamp(value, -64, 64);
    }

    private static int clampSize(int value) {
        return Math.clamp(value, 1, 64);
    }

    private void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(),
                getBlockState(), 3);
        }
    }

    private record CargoOption(String cargoGood, String displayName,
                               double unitMass, String affixIdsRaw,
                               double stock, double maximumStock,
                               int baseUnitPrice, double priceModifier,
                               String currencyName) {
        private int totalPrice(int units) {
            double value = Math.max(0, this.baseUnitPrice)
                * (double) Math.max(0, units) * Math.max(0.0D, this.priceModifier);
            return !Double.isFinite(value) || value <= 0.0D ? 0
                : value >= Integer.MAX_VALUE ? Integer.MAX_VALUE
                : (int) Math.round(value);
        }
    }
}

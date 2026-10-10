package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.SpecialOrderTerminalBlock;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.locator.CargoLocatorId;
import cn.or15.cargoverse.locator.CargoLocatorSavedData;
import cn.or15.cargoverse.locator.CargoLocatorService;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.specialorder.SpecialOrderDefinition;
import cn.or15.cargoverse.specialorder.SpecialOrderEndpointSavedData;
import cn.or15.cargoverse.specialorder.SpecialOrderEndpointType;
import cn.or15.cargoverse.specialorder.SpecialOrderSavedData;
import cn.or15.cargoverse.specialorder.SpecialOrderTransactionService;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.terminal.SpecialOrderDeliveryTerminalSurfaces;
import cn.or15.cargoverse.worldui.terminal.SpecialOrderDeliveryTerminalWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Delivery endpoint, display controller and administrator binding target. */
public final class SpecialOrderTerminalBlockEntity extends BlockEntity
    implements WorldUiController, TradePointInstanceBindingTarget {
    private static final int REFRESH_INTERVAL = 20;
    private static final int MAX_VISIBLE_ORDERS = 16;
    private String tradePointId = "";
    private List<String> checkpointIds = List.of();
    private int selectedOrder;
    private long revision;
    private List<DeliveryOrderView> orders = List.of();

    public SpecialOrderTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SPECIAL_ORDER_TERMINAL.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  SpecialOrderTerminalBlockEntity terminal) {
        if (!(level instanceof ServerLevel)
            || Math.floorMod(level.getGameTime() + pos.asLong(), REFRESH_INTERVAL) != 0L) return;
        terminal.refreshOrders();
    }

    public SpecialOrderEndpointType endpointType() {
        return SpecialOrderEndpointType.DELIVERY;
    }

    @Override
    public void bindTradePointInstance(String id) {
        setConfiguration(id, checkpointBindings());
    }

    public boolean setTradePointId(String id) {
        return setConfiguration(id, checkpointBindings());
    }

    public boolean setConfiguration(String id, String locatorBindings) {
        String normalized = TradePointIds.normalize(id);
        List<String> normalizedCheckpoints = CargoLocatorService.parseBindings(
            locatorBindings, CargoLocatorType.SPECIAL_ORDER);
        if (normalized.equals(this.tradePointId)
            && normalizedCheckpoints.equals(this.checkpointIds)) return false;
        unregister();
        this.tradePointId = normalized;
        this.checkpointIds = normalizedCheckpoints;
        this.selectedOrder = 0;
        this.orders = List.of();
        register();
        refreshOrders();
        markUpdated();
        return true;
    }

    public String tradePointId() { return TradePointIds.normalize(this.tradePointId); }
    public String checkpointBindings() {
        return CargoLocatorService.serializeBindings(this.checkpointIds,
            CargoLocatorType.SPECIAL_ORDER);
    }
    public boolean hasTradePointBinding() { return !tradePointId().isBlank(); }
    public List<DeliveryOrderView> orders() { return this.orders; }
    public int selectedOrder() { return this.selectedOrder; }
    public long revision() { return this.revision; }

    public boolean changeSelection(int delta) {
        refreshOrders();
        if (this.orders.isEmpty()) return false;
        int next = Math.floorMod(this.selectedOrder + delta, this.orders.size());
        if (next == this.selectedOrder) return false;
        this.selectedOrder = next;
        this.revision++;
        markUpdated();
        return true;
    }

    public boolean deliverSelected(ServerPlayer player) {
        if (!(level instanceof ServerLevel) || !hasTradePointBinding()) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.special_order.unbound"), false);
            return false;
        }
        refreshOrders();
        UUID assignmentId = this.orders.isEmpty() ? null
            : this.orders.get(Math.min(this.selectedOrder, this.orders.size() - 1)).assignmentId();
        SpecialOrderSavedData.Assignment selected = assignmentId == null ? null
            : SpecialOrderSavedData.get((ServerLevel) level).active().stream()
                .filter(value -> assignmentId.equals(value.id())).findFirst().orElse(null);
        if (selected == null || !acceptsCheckpoint((ServerLevel) level, selected)) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.special_order.unbound"), false);
            return false;
        }
        SpecialOrderTransactionService.Result result = SpecialOrderTransactionService.deliver(
            player, tradePointId(), assignmentId);
        if (!result.success()) {
            player.displayClientMessage(Component.translatable(result.messageKey()), false);
            return false;
        }
        player.displayClientMessage(Component.translatable(
            "message.cargoverse.special_order.delivered",
            result.assignment().voidBytes(), result.assignment().licenseExperience(),
            result.assignment().manufacturerReputation()), false);
        refreshOrders();
        return true;
    }

    private void refreshOrders() {
        if (!(this.level instanceof ServerLevel serverLevel)) return;
        List<DeliveryOrderView> next = hasTradePointBinding()
            ? SpecialOrderSavedData.get(serverLevel).active().stream()
                .filter(value -> tradePointId().equals(value.destinationTradePointId()))
                .filter(value -> acceptsCheckpoint(serverLevel, value))
                .limit(MAX_VISIBLE_ORDERS).map(value -> view(serverLevel, value)).toList()
            : List.of();
        int nextSelection = next.isEmpty() ? 0 : Math.min(this.selectedOrder, next.size() - 1);
        if (next.equals(this.orders) && nextSelection == this.selectedOrder) return;
        this.orders = List.copyOf(next);
        this.selectedOrder = nextSelection;
        this.revision++;
        markUpdated();
    }

    private boolean acceptsCheckpoint(ServerLevel serverLevel,
                                      SpecialOrderSavedData.Assignment assignment) {
        if (!serverLevel.dimension().location().toString().equals(assignment.dimensionId())) {
            return false;
        }
        return effectiveCheckpointPositions(serverLevel).contains(
            assignment.destinationCheckpoint());
    }

    private Set<BlockPos> effectiveCheckpointPositions(ServerLevel serverLevel) {
        if (!this.checkpointIds.isEmpty()) {
            return this.checkpointIds.stream().flatMap(value -> CargoLocatorId.parse(value).stream())
                .filter(value -> value.type() == CargoLocatorType.SPECIAL_ORDER)
                .filter(value -> value.dimension().equals(serverLevel.dimension().location()))
                .map(CargoLocatorId::pos).collect(Collectors.toUnmodifiableSet());
        }
        return CargoLocatorSavedData.get(serverLevel).entriesFor(
            CargoLocatorType.SPECIAL_ORDER,
            serverLevel.dimension().location().toString(), tradePointId()).stream()
            .map(CargoLocatorSavedData.Entry::pos)
            .collect(Collectors.toUnmodifiableSet());
    }

    private static DeliveryOrderView view(ServerLevel level,
                                          SpecialOrderSavedData.Assignment assignment) {
        SpecialOrderDefinition definition = CargoDataReloadListener.INSTANCE.snapshot()
            .specialOrders().get(assignment.definitionId());
        SpecialOrderDefinition.Shipment shipment = definition == null ? null
            : definition.shipment();
        return new DeliveryOrderView(assignment.id(),
            definition == null ? assignment.definitionId().toString() : definition.displayName(),
            shipment == null ? "" : shipment.cargoDisplayName(),
            shipment == null ? "" : shipment.containerDisplayName(),
            shipment == null ? "" : shipment.cargoClass().id(),
            shipment == null ? 0.0D : shipment.totalMass(),
            shipment == null ? 0.0D : shipment.initialIntegrity(),
            assignment.deadlineGameTime() == Long.MAX_VALUE ? -1L
                : Math.max(0L, assignment.deadlineGameTime() - level.getGameTime()),
            assignment.voidBytes(), assignment.licenseExperience(),
            assignment.manufacturerReputation(), assignment.itemRewards());
    }

    @Override
    public boolean isWorldUiStructureValid() {
        return level != null && SpecialOrderTerminalBlock.isComplete(level,
            worldPosition, getBlockState());
    }

    @Override
    public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        BlockState state = getBlockState();
        net.minecraft.core.Direction facing = state.hasProperty(SpecialOrderTerminalBlock.FACING)
            ? state.getValue(SpecialOrderTerminalBlock.FACING)
            : net.minecraft.core.Direction.NORTH;
        return new WorldUiTargetSnapshot(worldPosition,
            SpecialOrderDeliveryTerminalWorldUi.DEFINITION_ID, revision,
            SpecialOrderDeliveryTerminalSurfaces.create(worldPosition, facing));
    }

    @Override
    public void onLoad() {
        super.onLoad();
        register();
        refreshOrders();
    }

    public void unregister() {
        if (level instanceof ServerLevel serverLevel) {
            SpecialOrderEndpointSavedData.get(serverLevel).remove(endpointId());
        }
    }

    private void register() {
        if (!(level instanceof ServerLevel serverLevel) || tradePointId().isBlank()) return;
        SpecialOrderEndpointSavedData.get(serverLevel).register(
            new SpecialOrderEndpointSavedData.Entry(endpointId(), endpointType(),
                serverLevel.dimension().location().toString(), worldPosition, tradePointId(),
                checkpointBindings()));
    }

    private String endpointId() {
        if (!(level instanceof ServerLevel serverLevel)) return "";
        return "delivery|" + serverLevel.dimension().location() + '|' + worldPosition.asLong();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("TradePointId", tradePointId);
        tag.putString("CheckpointIds", checkpointBindings());
        tag.putInt("SelectedOrder", selectedOrder);
        tag.putLong("UiRevision", revision);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        checkpointIds = CargoLocatorService.parseBindings(tag.getString("CheckpointIds"),
            CargoLocatorType.SPECIAL_ORDER);
        selectedOrder = Math.max(0, tag.getInt("SelectedOrder"));
        revision = Math.max(0L, tag.getLong("UiRevision"));
        if (tag.contains("UiOrders", Tag.TAG_LIST)) {
            orders = readOrders(tag.getList("UiOrders", Tag.TAG_COMPOUND));
            selectedOrder = orders.isEmpty() ? 0 : Math.min(selectedOrder, orders.size() - 1);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.put("UiOrders", writeOrders(orders));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void markUpdated() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition,
            getBlockState(), getBlockState(), 3);
    }

    private static ListTag writeOrders(List<DeliveryOrderView> orders) {
        ListTag result = new ListTag();
        for (DeliveryOrderView order : orders.stream().limit(MAX_VISIBLE_ORDERS).toList()) {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("AssignmentId", order.assignmentId());
            tag.putString("DisplayName", order.displayName());
            tag.putString("CargoName", order.cargoDisplayName());
            tag.putString("ContainerName", order.containerDisplayName());
            tag.putString("CargoClass", order.cargoClass());
            tag.putDouble("TotalMass", order.totalMass());
            tag.putDouble("Integrity", order.initialIntegrity());
            tag.putLong("RemainingTicks", order.remainingTicks());
            tag.putInt("VoidBytes", order.voidBytes());
            tag.putInt("LicenseExperience", order.licenseExperience());
            tag.putInt("Reputation", order.manufacturerReputation());
            ListTag rewards = new ListTag();
            for (SpecialOrderDefinition.ResolvedItemReward reward
                : order.itemRewards()) {
                CompoundTag row = new CompoundTag();
                row.putString("Item", reward.item().toString());
                row.putInt("Count", reward.count());
                rewards.add(row);
            }
            tag.put("ItemRewards", rewards);
            result.add(tag);
        }
        return result;
    }

    private static List<DeliveryOrderView> readOrders(ListTag tags) {
        List<DeliveryOrderView> result = new ArrayList<>();
        for (int index = 0; index < Math.min(tags.size(), MAX_VISIBLE_ORDERS); index++) {
            CompoundTag tag = tags.getCompound(index);
            if (!tag.hasUUID("AssignmentId")) continue;
            List<SpecialOrderDefinition.ResolvedItemReward> itemRewards =
                new ArrayList<>();
            ListTag rewards = tag.getList("ItemRewards", Tag.TAG_COMPOUND);
            for (int row = 0; row < rewards.size(); row++) {
                CompoundTag reward = rewards.getCompound(row);
                net.minecraft.resources.ResourceLocation item =
                    net.minecraft.resources.ResourceLocation.tryParse(
                        reward.getString("Item"));
                int count = Math.max(0, reward.getInt("Count"));
                if (item != null && count > 0) {
                    itemRewards.add(
                        new SpecialOrderDefinition.ResolvedItemReward(item, count));
                }
            }
            result.add(new DeliveryOrderView(tag.getUUID("AssignmentId"),
                tag.getString("DisplayName"), tag.getString("CargoName"),
                tag.getString("ContainerName"), tag.getString("CargoClass"),
                tag.getDouble("TotalMass"), tag.getDouble("Integrity"),
                Math.max(-1L, tag.getLong("RemainingTicks")),
                tag.getInt("VoidBytes"), tag.getInt("LicenseExperience"),
                tag.getInt("Reputation"), itemRewards));
        }
        return List.copyOf(result);
    }

    public record DeliveryOrderView(UUID assignmentId, String displayName,
                                    String cargoDisplayName, String containerDisplayName,
                                    String cargoClass, double totalMass,
                                    double initialIntegrity, long remainingTicks,
                                    int voidBytes, int licenseExperience,
                                    int manufacturerReputation,
                                    List<SpecialOrderDefinition.ResolvedItemReward> itemRewards) {
        public DeliveryOrderView {
            Objects.requireNonNull(assignmentId, "assignmentId");
            displayName = safe(displayName);
            cargoDisplayName = safe(cargoDisplayName);
            containerDisplayName = safe(containerDisplayName);
            cargoClass = safe(cargoClass);
            itemRewards = List.copyOf(itemRewards == null ? List.of() : itemRewards);
        }
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}

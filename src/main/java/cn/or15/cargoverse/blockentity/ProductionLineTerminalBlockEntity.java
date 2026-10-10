package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.ProductionLineTerminalBlock;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.locator.CargoLocatorService;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.specialorder.SpecialOrderDefinition;
import cn.or15.cargoverse.specialorder.SpecialOrderEndpointSavedData;
import cn.or15.cargoverse.specialorder.SpecialOrderEndpointType;
import cn.or15.cargoverse.specialorder.SpecialOrderOffer;
import cn.or15.cargoverse.specialorder.SpecialOrderOfferService;
import cn.or15.cargoverse.specialorder.SpecialOrderTransactionService;
import cn.or15.cargoverse.trade.TradePointDefinitionReloadListener;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.terminal.ProductionLineTerminalSurfaces;
import cn.or15.cargoverse.worldui.terminal.ProductionLineTerminalWorldUi;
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
import java.util.UUID;

/** Special-order acceptance board built into the former production terminal. */
public final class ProductionLineTerminalBlockEntity extends BlockEntity
    implements WorldUiController, TradePointInstanceBindingTarget {
    private static final int REFRESH_INTERVAL = 20;
    public static final int SLOT_COUNT = 5;
    private String tradePointId = "";
    private List<String> checkpointIds = List.of();
    private int selectedOrder;
    private long offerDay = Long.MIN_VALUE;
    private long lastAcceptanceGameTime = Long.MIN_VALUE;
    private long revision;
    private List<SpecialOrderView> orders = List.of();

    public ProductionLineTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PRODUCTION_LINE_TERMINAL.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  ProductionLineTerminalBlockEntity terminal) {
        if (!(level instanceof ServerLevel)
            || Math.floorMod(level.getGameTime() + pos.asLong(), REFRESH_INTERVAL) != 0L) return;
        terminal.refreshOffers();
    }

    @Override
    public void bindTradePointInstance(String id) {
        setConfiguration(id, checkpointBindings());
    }

    public boolean setConfiguration(String id, String checkpointBindings) {
        String point = TradePointIds.normalize(id);
        List<String> checkpoints = CargoLocatorService.parseBindings(
            checkpointBindings, CargoLocatorType.SPECIAL_ORDER);
        if (point.equals(this.tradePointId) && checkpoints.equals(this.checkpointIds)) return false;
        unregister();
        this.tradePointId = point;
        this.checkpointIds = checkpoints;
        this.selectedOrder = 0;
        this.offerDay = Long.MIN_VALUE;
        this.orders = List.of();
        register();
        refreshOffers();
        markUpdated();
        return true;
    }

    public String effectiveTradePointId() { return TradePointIds.normalize(this.tradePointId); }
    public String tradePointId() { return effectiveTradePointId(); }
    public String checkpointBindings() {
        return CargoLocatorService.serializeBindings(this.checkpointIds,
            CargoLocatorType.SPECIAL_ORDER);
    }
    public boolean hasTradePointBinding() { return !effectiveTradePointId().isBlank(); }
    public List<SpecialOrderView> orders() { return this.orders; }
    public int selectedOrder() { return this.selectedOrder; }
    public long revision() { return this.revision; }

    public boolean changeSelection(int delta) {
        refreshOffers();
        if (this.orders.isEmpty()) return false;
        int next = Math.floorMod(this.selectedOrder + delta, this.orders.size());
        if (next == this.selectedOrder) return false;
        this.selectedOrder = next;
        this.revision++;
        markUpdated();
        return true;
    }

    public boolean acceptSelected(ServerPlayer player) {
        if (!(this.level instanceof ServerLevel serverLevel) || !hasTradePointBinding()) return false;
        long now = serverLevel.getGameTime();
        if (this.lastAcceptanceGameTime != Long.MIN_VALUE
            && now - this.lastAcceptanceGameTime < 10L) return false;
        if (this.orders.isEmpty()) refreshOffers();
        if (this.orders.isEmpty()) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.special_order.no_offer"), false);
            return false;
        }
        this.selectedOrder = Math.min(this.selectedOrder, this.orders.size() - 1);
        UUID selectedOfferId = this.orders.get(this.selectedOrder).offerId();
        List<SpecialOrderOffer> offers = currentOffers(serverLevel);
        SpecialOrderOffer offer = offers.stream()
            .filter(candidate -> candidate.id().equals(selectedOfferId))
            .findFirst().orElse(null);
        if (offer == null) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.special_order.offer_invalid"), false);
            this.offerDay = Long.MIN_VALUE;
            refreshOffers();
            return false;
        }
        SpecialOrderTransactionService.Result result =
            SpecialOrderTransactionService.accept(player, this.tradePointId, offer);
        if (!result.success()) {
            player.displayClientMessage(Component.translatable(result.messageKey()), false);
            return false;
        }
        this.lastAcceptanceGameTime = now;
        player.displayClientMessage(Component.translatable(
            "message.cargoverse.special_order.accepted",
            offer.shipment().cargoDisplayName(), Math.round(offer.distance()),
            offer.voidByteReward()), false);
        this.offerDay = Long.MIN_VALUE;
        refreshOffers();
        return true;
    }

    private List<SpecialOrderOffer> currentOffers(ServerLevel level) {
        return SpecialOrderOfferService.offers(level, effectiveTradePointId(), this.checkpointIds);
    }

    private void refreshOffers() {
        if (!(this.level instanceof ServerLevel serverLevel)) return;
        long day = Math.floorDiv(serverLevel.getGameTime(), 24_000L);
        List<SpecialOrderView> next = hasTradePointBinding()
            ? currentOffers(serverLevel).stream().limit(SLOT_COUNT).map(this::view).toList()
            : List.of();
        int nextSelection = next.isEmpty() ? 0 : Math.min(this.selectedOrder, next.size() - 1);
        if (day == this.offerDay && next.equals(this.orders)
            && nextSelection == this.selectedOrder) return;
        this.offerDay = day;
        this.orders = List.copyOf(next);
        this.selectedOrder = nextSelection;
        this.revision++;
        markUpdated();
    }

    private SpecialOrderView view(SpecialOrderOffer offer) {
        SpecialOrderDefinition definition = CargoDataReloadListener.INSTANCE
            .snapshot().specialOrders().get(offer.definitionId());
        String destinationName = TradePointDefinitionReloadListener.INSTANCE
            .get(offer.destinationDefinitionId().toString()).displayName();
        String displayName = definition == null ? offer.definitionId().toString()
            : definition.displayName();
        List<String> constraints = offer.constraints().stream()
            .map(spec -> spec.type().toString()).toList();
        return new SpecialOrderView(offer.id(), displayName,
            offer.shipment().cargoDisplayName(), offer.shipment().containerDisplayName(),
            offer.shipment().cargoClass().id(), destinationName,
            offer.destinationTradePointId(), offer.distance(), offer.timeLimitTicks(),
            offer.shipment().totalMass(), offer.shipment().initialIntegrity(),
            offer.voidByteReward(), offer.licenseExperienceReward(),
            offer.manufacturerReputationReward(), offer.itemRewards(), constraints);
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
        register();
        refreshOffers();
    }

    public void unregister() {
        if (this.level instanceof ServerLevel serverLevel) {
            SpecialOrderEndpointSavedData.get(serverLevel).remove(endpointId());
        }
    }

    private void register() {
        if (!(this.level instanceof ServerLevel serverLevel)
            || effectiveTradePointId().isBlank()) return;
        SpecialOrderEndpointSavedData.get(serverLevel).register(
            new SpecialOrderEndpointSavedData.Entry(endpointId(),
                SpecialOrderEndpointType.ACCEPTANCE,
                serverLevel.dimension().location().toString(),
                this.worldPosition, effectiveTradePointId()));
    }

    private String endpointId() {
        if (!(this.level instanceof ServerLevel serverLevel)) return "";
        return "acceptance|" + serverLevel.dimension().location() + '|'
            + this.worldPosition.asLong();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("TradePointId", this.tradePointId);
        tag.putString("CheckpointIds", checkpointBindings());
        tag.putInt("SelectedOrder", this.selectedOrder);
        tag.putLong("OfferDay", this.offerDay);
        tag.putLong("UiRevision", this.revision);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.checkpointIds = CargoLocatorService.parseBindings(
            tag.getString("CheckpointIds"), CargoLocatorType.SPECIAL_ORDER);
        this.selectedOrder = Math.max(0, tag.getInt("SelectedOrder"));
        this.offerDay = tag.contains("OfferDay") ? tag.getLong("OfferDay") : Long.MIN_VALUE;
        this.revision = Math.max(0L, tag.getLong("UiRevision"));
        if (tag.contains("UiOrders", Tag.TAG_LIST)) {
            this.orders = readOrders(tag.getList("UiOrders", Tag.TAG_COMPOUND));
            this.selectedOrder = this.orders.isEmpty() ? 0
                : Math.min(this.selectedOrder, this.orders.size() - 1);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.put("UiOrders", writeOrders(this.orders));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void markUpdated() {
        setChanged();
        if (this.level != null) this.level.sendBlockUpdated(this.worldPosition,
            getBlockState(), getBlockState(), 3);
    }

    private static ListTag writeOrders(List<SpecialOrderView> orders) {
        ListTag result = new ListTag();
        for (SpecialOrderView order : orders.stream().limit(SLOT_COUNT).toList()) {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("OfferId", order.offerId());
            tag.putString("DisplayName", order.displayName());
            tag.putString("CargoName", order.cargoDisplayName());
            tag.putString("ContainerName", order.containerDisplayName());
            tag.putString("CargoClass", order.cargoClass());
            tag.putString("DestinationName", order.destinationName());
            tag.putString("DestinationId", order.destinationTradePointId());
            tag.putDouble("Distance", order.distance());
            tag.putInt("TimeLimit", order.timeLimitTicks());
            tag.putDouble("TotalMass", order.totalMass());
            tag.putDouble("Integrity", order.initialIntegrity());
            tag.putInt("VoidBytes", order.voidBytes());
            tag.putInt("LicenseExperience", order.licenseExperience());
            tag.putInt("Reputation", order.manufacturerReputation());
            ListTag rewardItems = new ListTag();
            for (SpecialOrderDefinition.ResolvedItemReward reward
                : order.itemRewards()) {
                CompoundTag row = new CompoundTag();
                row.putString("Item", reward.item().toString());
                row.putInt("Count", reward.count());
                rewardItems.add(row);
            }
            tag.put("ItemRewards", rewardItems);
            ListTag constraints = new ListTag();
            for (String value : order.constraints()) {
                CompoundTag row = new CompoundTag();
                row.putString("Id", value);
                constraints.add(row);
            }
            tag.put("Constraints", constraints);
            result.add(tag);
        }
        return result;
    }

    private static List<SpecialOrderView> readOrders(ListTag tags) {
        List<SpecialOrderView> result = new ArrayList<>();
        for (int index = 0; index < Math.min(tags.size(), SLOT_COUNT); index++) {
            CompoundTag tag = tags.getCompound(index);
            if (!tag.hasUUID("OfferId")) continue;
            List<String> constraints = new ArrayList<>();
            ListTag rows = tag.getList(tag.contains("Constraints", Tag.TAG_LIST)
                ? "Constraints" : "Affixes", Tag.TAG_COMPOUND);
            for (int row = 0; row < rows.size(); row++) {
                String value = rows.getCompound(row).getString("Id").trim();
                if (!value.isBlank()) constraints.add(value);
            }
            List<SpecialOrderDefinition.ResolvedItemReward> itemRewards =
                new ArrayList<>();
            ListTag rewardRows = tag.getList("ItemRewards", Tag.TAG_COMPOUND);
            for (int row = 0; row < rewardRows.size(); row++) {
                CompoundTag reward = rewardRows.getCompound(row);
                net.minecraft.resources.ResourceLocation item =
                    net.minecraft.resources.ResourceLocation.tryParse(
                        reward.getString("Item"));
                int count = Math.max(0, reward.getInt("Count"));
                if (item != null && count > 0) {
                    itemRewards.add(
                        new SpecialOrderDefinition.ResolvedItemReward(item, count));
                }
            }
            result.add(new SpecialOrderView(tag.getUUID("OfferId"),
                tag.getString("DisplayName"), tag.getString("CargoName"),
                tag.getString("ContainerName"), tag.getString("CargoClass"),
                tag.getString("DestinationName"), tag.getString("DestinationId"),
                tag.getDouble("Distance"), tag.getInt("TimeLimit"),
                tag.getDouble("TotalMass"), tag.getDouble("Integrity"),
                tag.getInt("VoidBytes"), tag.getInt("LicenseExperience"),
                tag.getInt("Reputation"), itemRewards, constraints));
        }
        return List.copyOf(result);
    }

    public record SpecialOrderView(UUID offerId, String displayName,
                                   String cargoDisplayName, String containerDisplayName,
                                   String cargoClass, String destinationName,
                                   String destinationTradePointId, double distance,
                                   int timeLimitTicks, double totalMass,
                                   double initialIntegrity, int voidBytes,
                                   int licenseExperience, int manufacturerReputation,
                                   List<SpecialOrderDefinition.ResolvedItemReward> itemRewards,
                                   List<String> constraints) {
        public SpecialOrderView {
            Objects.requireNonNull(offerId, "offerId");
            displayName = safe(displayName);
            cargoDisplayName = safe(cargoDisplayName);
            containerDisplayName = safe(containerDisplayName);
            cargoClass = safe(cargoClass);
            destinationName = safe(destinationName);
            destinationTradePointId = safe(destinationTradePointId);
            itemRewards = List.copyOf(itemRewards == null ? List.of() : itemRewards);
            constraints = List.copyOf(constraints == null ? List.of() : constraints);
        }
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}

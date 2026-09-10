package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.ItemVendingMachineBlock;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.shop.ItemShopOutputMatcher;
import cn.or15.cargoverse.shop.ItemShopRuntimeCatalog;
import cn.or15.cargoverse.shop.ItemVendingMachinePurchaseService;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.terminal.ItemVendingMachineDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.ItemVendingMachineSurfaces;
import cn.or15.cargoverse.worldui.terminal.ItemVendingMachineWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Persistent UUID binding owned by the item vending machine controller. */
public final class ItemVendingMachineBlockEntity extends BlockEntity
    implements TradePointInstanceBindingTarget, WorldUiController {
    private static final int REFRESH_INTERVAL = 10;
    private static final int ROWS_PER_PAGE = 5;
    private String tradePointId = "";
    private int selectedOfferIndex;
    private int purchaseQuantity = 1;
    private long uiRevision;
    private final Map<ResourceLocation, Long> storedItems =
        new LinkedHashMap<>();
    private ItemVendingMachineDisplaySnapshot display =
        ItemVendingMachineDisplaySnapshot.EMPTY;

    public ItemVendingMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ITEM_VENDING_MACHINE.get(), pos, state);
    }

    @Override
    public void bindTradePointInstance(String id) {
        setTradePointId(id);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  ItemVendingMachineBlockEntity machine) {
        if (!(level instanceof ServerLevel)
            || (level.getGameTime() + pos.asLong()) % REFRESH_INTERVAL != 0L) {
            return;
        }
        machine.refreshDisplay();
    }

    public String tradePointId() {
        return TradePointIds.normalize(this.tradePointId);
    }

    public boolean setTradePointId(String id) {
        String normalized = TradePointIds.normalize(id);
        if (normalized.equals(tradePointId())) return false;
        this.tradePointId = normalized;
        this.selectedOfferIndex = 0;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public int selectedOfferIndex() {
        return this.selectedOfferIndex;
    }

    public int purchaseQuantity() {
        return this.purchaseQuantity;
    }

    public long uiRevision() {
        return this.uiRevision;
    }

    public ItemVendingMachineDisplaySnapshot display() {
        return this.display;
    }

    public boolean isBound() {
        return !tradePointId().isBlank();
    }

    public boolean changeOffer(int delta) {
        if (delta == 0 || !(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        List<cn.or15.cargoverse.shop.ItemShopDefinition.Offer> offers =
            visibleOffers(serverLevel);
        if (offers.size() <= 1) return false;
        this.selectedOfferIndex = Math.floorMod(this.selectedOfferIndex
            + Integer.signum(delta), offers.size());
        this.uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean setPurchaseQuantity(int quantity) {
        int clamped = Math.clamp(quantity, 1, 10);
        if (clamped == this.purchaseQuantity) return false;
        this.purchaseQuantity = clamped;
        this.uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean purchaseSelected(ServerPlayer player) {
        var result = ItemVendingMachinePurchaseService.purchase(player, this);
        if (player != null) player.displayClientMessage(result.message(), true);
        refreshDisplay();
        return result.success();
    }

    public boolean hasStoredItems() {
        return this.storedItems.values().stream().anyMatch(count -> count > 0L);
    }

    public long storedItemCount() {
        long total = 0L;
        for (long count : this.storedItems.values()) {
            if (count <= 0L) continue;
            if (Long.MAX_VALUE - total < count) return Long.MAX_VALUE;
            total += count;
        }
        return total;
    }

    public boolean storePurchasedItems(Item item, long count) {
        if (item == null || count <= 0L) return false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return false;
        long current = this.storedItems.getOrDefault(id, 0L);
        if (Long.MAX_VALUE - current < count) return false;
        this.storedItems.put(id, current + count);
        markUpdated();
        return true;
    }

    public void rollbackStoredItems(Item item, long count) {
        if (item == null || count <= 0L) return;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        long remaining = this.storedItems.getOrDefault(id, 0L) - count;
        if (remaining > 0L) {
            this.storedItems.put(id, remaining);
        } else {
            this.storedItems.remove(id);
        }
        markUpdated();
    }

    /** Drops staged purchases exactly once when the multiblock is destroyed. */
    public void dropStoredItems(ServerLevel serverLevel, BlockPos dropPos) {
        if (serverLevel == null || dropPos == null || this.storedItems.isEmpty()) {
            return;
        }
        Map<ResourceLocation, Long> dropped =
            new LinkedHashMap<>(this.storedItems);
        this.storedItems.clear();
        markUpdated();
        dropped.forEach((id, count) -> {
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item == null || item == net.minecraft.world.item.Items.AIR
                || count == null || count <= 0L) return;
            int maximumStackSize = new ItemStack(item).getMaxStackSize();
            long remaining = count;
            while (remaining > 0L) {
                int size = (int)Math.min(maximumStackSize, remaining);
                Containers.dropItemStack(serverLevel, dropPos.getX() + 0.5D,
                    dropPos.getY() + 0.5D, dropPos.getZ() + 0.5D,
                    new ItemStack(item, size));
                remaining -= size;
            }
        });
    }

    /**
     * Inserts as many stored items as the current player inventory accepts.
     * Leftovers remain in the machine and are never spawned into the world.
     */
    public WithdrawalResult withdrawStoredItems(ServerPlayer player) {
        if (player == null || !hasStoredItems()) {
            return new WithdrawalResult(0L, storedItemCount());
        }
        long withdrawn = 0L;
        var iterator = this.storedItems.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            Item item = BuiltInRegistries.ITEM.get(entry.getKey());
            long remaining = entry.getValue();
            if (item == null || item == net.minecraft.world.item.Items.AIR
                || remaining <= 0L) {
                iterator.remove();
                continue;
            }
            int maximumStackSize = new ItemStack(item).getMaxStackSize();
            while (remaining > 0L) {
                int offered = (int)Math.min(maximumStackSize, remaining);
                ItemStack stack = new ItemStack(item, offered);
                player.getInventory().add(stack);
                int inserted = offered - stack.getCount();
                if (inserted <= 0) break;
                withdrawn += inserted;
                remaining -= inserted;
                if (!stack.isEmpty()) break;
            }
            if (remaining > 0L) {
                entry.setValue(remaining);
            } else {
                iterator.remove();
            }
        }
        if (withdrawn > 0L) markUpdated();
        return new WithdrawalResult(withdrawn, storedItemCount());
    }

    public void refreshNow() {
        refreshDisplay();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) refreshDisplay();
    }

    @Override
    public boolean isWorldUiStructureValid() {
        return level != null && ItemVendingMachineBlock.isComplete(level,
            worldPosition, getBlockState());
    }

    @Override
    public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        return new WorldUiTargetSnapshot(worldPosition,
            ItemVendingMachineWorldUi.DEFINITION_ID, uiRevision,
            ItemVendingMachineSurfaces.create(worldPosition,
                getBlockState().getValue(ItemVendingMachineBlock.FACING),
                purchaseQuantity));
    }

    @Override
    protected void saveAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("TradePointId", this.tradePointId);
        tag.putInt("SelectedOfferIndex", this.selectedOfferIndex);
        tag.putInt("PurchaseQuantity", this.purchaseQuantity);
        tag.putLong("UiRevision", this.uiRevision);
        ListTag stored = new ListTag();
        this.storedItems.forEach((id, count) -> {
            if (id == null || count == null || count <= 0L) return;
            CompoundTag entry = new CompoundTag();
            entry.putString("Item", id.toString());
            entry.putLong("Count", count);
            stored.add(entry);
        });
        tag.put("StoredItems", stored);
        tag.put("VendingDisplay", this.display.write());
    }

    @Override
    protected void loadAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.selectedOfferIndex = Math.max(0,
            tag.getInt("SelectedOfferIndex"));
        this.purchaseQuantity = Math.clamp(
            tag.contains("PurchaseQuantity") ? tag.getInt("PurchaseQuantity") : 1,
            1, 10);
        this.uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        this.storedItems.clear();
        ListTag stored = tag.getList("StoredItems", Tag.TAG_COMPOUND);
        for (int index = 0; index < stored.size(); index++) {
            CompoundTag entry = stored.getCompound(index);
            ResourceLocation id = ResourceLocation.tryParse(
                entry.getString("Item"));
            long count = entry.getLong("Count");
            if (id != null && count > 0L
                && BuiltInRegistries.ITEM.containsKey(id)
                && BuiltInRegistries.ITEM.get(id)
                    != net.minecraft.world.item.Items.AIR) {
                this.storedItems.merge(id, count, (left, right) ->
                    Long.MAX_VALUE - left < right ? Long.MAX_VALUE
                        : left + right);
            }
        }
        this.display = tag.contains("VendingDisplay", Tag.TAG_COMPOUND)
            ? ItemVendingMachineDisplaySnapshot.read(
                tag.getCompound("VendingDisplay"))
            : ItemVendingMachineDisplaySnapshot.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private List<cn.or15.cargoverse.shop.ItemShopDefinition.Offer>
        visibleOffers(ServerLevel serverLevel) {
        if (!isBound() || !TradePointRegistrationService.isActive(serverLevel,
            tradePointId())) return List.of();
        int prosperity = TradePointDayProcessor.recoveredState(serverLevel,
            tradePointId()).prosperityLevel();
        return ItemShopRuntimeCatalog.resolve(serverLevel, tradePointId())
            .visibleOffersAt(prosperity);
    }

    private void refreshDisplay() {
        if (!(level instanceof ServerLevel serverLevel) || !isBound()
            || !TradePointRegistrationService.isActive(serverLevel,
                tradePointId())) {
            updateDisplay(ItemVendingMachineDisplaySnapshot.EMPTY);
            return;
        }
        List<cn.or15.cargoverse.shop.ItemShopDefinition.Offer> offers =
            visibleOffers(serverLevel);
        if (offers.isEmpty()) {
            updateDisplay(ItemVendingMachineDisplaySnapshot.EMPTY);
            return;
        }
        this.selectedOfferIndex = Math.min(this.selectedOfferIndex,
            offers.size() - 1);
        int page = this.selectedOfferIndex / ROWS_PER_PAGE;
        int pageCount = (offers.size() + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE;
        int first = page * ROWS_PER_PAGE;
        int last = Math.min(offers.size(), first + ROWS_PER_PAGE);
        var state = TradePointDayProcessor.recoveredState(serverLevel,
            tradePointId());
        Map<ResourceLocation, Double> output = new LinkedHashMap<>();
        state.outputCargoUnits().forEach((id, amount) -> {
            ResourceLocation parsed = ResourceLocation.tryParse(id);
            if (parsed != null) output.put(parsed, amount);
        });
        List<ItemVendingMachineDisplaySnapshot.Row> rows = new ArrayList<>();
        for (int index = first; index < last; index++) {
            var offer = offers.get(index);
            var item = BuiltInRegistries.ITEM.get(offer.result().item());
            var assessment = ItemShopOutputMatcher.assess(offer,
                CargoDataReloadListener.INSTANCE.get(), output,
                this.purchaseQuantity);
            rows.add(new ItemVendingMachineDisplaySnapshot.Row(offer.id(),
                offer.result().item().toString(),
                item.getDescription().getString()
                    + (offer.result().count() > 1
                        ? "x" + offer.result().count() : ""),
                remainingStock(offer, output),
                index == this.selectedOfferIndex, assessment.sufficient()));
        }
        var selected = offers.get(this.selectedOfferIndex);
        long totalPrice = ItemVendingMachinePurchaseService.roundedPrice(
            selected.price().amount(), this.purchaseQuantity);
        updateDisplay(new ItemVendingMachineDisplaySnapshot(
            this.selectedOfferIndex, offers.size(), page, pageCount,
            this.purchaseQuantity, Math.max(0L, totalPrice),
            CurrencyService.displayAbbreviation(
                selected.price().currency().toString()),
            rows));
    }

    private static String remainingStock(
        cn.or15.cargoverse.shop.ItemShopDefinition.Offer offer,
        Map<ResourceLocation, Double> output) {
        int count = ItemShopOutputMatcher.purchasableCount(offer,
            CargoDataReloadListener.INSTANCE.get(), output);
        return count == Integer.MAX_VALUE ? "MAX" : Integer.toString(count);
    }

    public record WithdrawalResult(long withdrawn, long remaining) {
        public WithdrawalResult {
            withdrawn = Math.max(0L, withdrawn);
            remaining = Math.max(0L, remaining);
        }

        public boolean inventoryAcceptedAnything() {
            return withdrawn > 0L;
        }
    }

    private void updateDisplay(ItemVendingMachineDisplaySnapshot next) {
        if (next.equals(this.display)) return;
        this.display = next;
        this.uiRevision++;
        markUpdated();
    }

    private void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(),
                getBlockState(), 3);
        }
    }
}

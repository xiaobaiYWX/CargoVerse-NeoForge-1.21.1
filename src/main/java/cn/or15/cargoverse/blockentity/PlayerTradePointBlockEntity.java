package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerTradePointBlock;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.playertrade.PlayerWarehouseType;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import cn.or15.cargoverse.playertrade.PlayerTradeManager;
import cn.or15.cargoverse.playertrade.PlayerTradePermissionService;
import cn.or15.cargoverse.playertrade.PlayerTradePointBoundComponent;
import cn.or15.cargoverse.playertrade.PlayerTradePointComponentType;
import cn.or15.cargoverse.playertrade.PlayerTradePointReadiness;
import cn.or15.cargoverse.playertrade.PlayerTradePointSavedData;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import cn.or15.cargoverse.playertrade.PlayerTradeLogisticsNetwork;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaSavedData;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.trademap.marker.PlayerTradePointBeaconSync;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.terminal.PlayerTradePointSurfaces;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Runtime authority for one player-operated trade point. */
public final class PlayerTradePointBlockEntity extends PlayerTradePointSurfaceController
{
    private UUID tradePointId = UUID.randomUUID();
    private UUID ownerId = new UUID(0L, 0L);
    private String ownerDisplayName = "";
    private String tradePointDisplayName = "";
    private boolean cachedVaultAvailable;
    private boolean cachedFluidAvailable;
    private boolean cachedLivingAvailable;
    private int cachedReadinessMask;
    private long totalCargoThroughput;
    private long totalTradeValue;
    private long netProfit;
    private long uiRevision;
    private ItemStack settlementUnit = ItemStack.EMPTY;
    private final Map<PlayerTradePointComponentType, java.util.Set<BlockPos>> components =
        new EnumMap<>(PlayerTradePointComponentType.class);
    private final Map<UUID, PlayerTradeManager> managers =
        new LinkedHashMap<>();

    public PlayerTradePointBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLAYER_TRADE_POINT.get(), pos, state);
    }

    public UUID tradePointId() { return tradePointId; }
    public UUID ownerId() { return ownerId; }
    public boolean hasOwner() { return !ownerId.equals(new UUID(0L, 0L)); }
    public String ownerDisplayName() { return ownerDisplayName; }
    public String tradePointDisplayName() { return tradePointDisplayName; }
    @Override public long uiRevision() { return uiRevision; }
    public long totalCargoThroughput() { return totalCargoThroughput; }
    public long totalTradeValue() { return totalTradeValue; }
    public long netProfit() { return netProfit; }
    public boolean isOwner(Player player) {
        return player != null && ownerId.equals(player.getUUID());
    }
    /** Management terminals accept the owner and explicitly delegated players. */
    public boolean canManage(Player player) {
        return player != null && (isOwner(player)
            || managers.containsKey(player.getUUID()));
    }
    public boolean requireManagementAccess(ServerPlayer player) {
        if (!requireAvailable(player)) return false;
        if (canManage(player)) return true;
        if (player != null) player.displayClientMessage(Component.translatable(
            "message.cargoverse.player_trade_point.manager_only"), true);
        return false;
    }
    public List<PlayerTradeManager> managerSnapshot() {
        return List.copyOf(managers.values());
    }
    public boolean addManager(UUID playerId, String playerName) {
        if (playerId == null || playerId.equals(ownerId)
            || managers.size() >= 64 && !managers.containsKey(playerId)) {
            return false;
        }
        PlayerTradeManager manager = new PlayerTradeManager(playerId,
            playerName);
        if (manager.equals(managers.get(playerId))) return true;
        managers.put(playerId, manager);
        markUpdated();
        return true;
    }
    public boolean removeManager(UUID playerId) {
        if (playerId == null || managers.remove(playerId) == null) return false;
        markUpdated();
        return true;
    }
    public boolean isAvailable() {
        return !isRemoved() && level instanceof ServerLevel serverLevel
            && PlayerTradeFacilityAccess.isStatic(level, worldPosition)
            && PlayerTradePointSavedData.get(serverLevel).isRegistered(
                tradePointId, ownerId, serverLevel, worldPosition);
    }

    public boolean requireAvailable(ServerPlayer player) {
        if (player == null
            || !PlayerTradeFacilityAccess.requireStatic(player, worldPosition)) return false;
        if (isAvailable()) return true;
        player.displayClientMessage(Component.translatable(
            "message.cargoverse.player_trade_point.unregistered"), true);
        return false;
    }

    public boolean isOperational() {
        return isAvailable() && hasSettlementUnit();
    }
    public boolean hasStock() {
        return listingSnapshot().stream().anyMatch(row -> row.units() > 0) || fluidWarehouseRows().stream().anyMatch(row -> row.units() > 0) || livingWarehouseRows().stream().anyMatch(row -> row.units() > 0);
    }
    public boolean handlesCargo() {
        return isOperational() && (listingSnapshot().stream().anyMatch(value -> value.purchasesEnabled() || value.salesEnabled())
            || fluidWarehouseRows().stream().anyMatch(value -> value.purchasesEnabled() || value.salesEnabled())
            || livingWarehouseRows().stream().anyMatch(value -> value.purchasesEnabled() || value.salesEnabled()));
    }
    public boolean setOwner(UUID owner) {
        return setOwner(owner, "");
    }
    public boolean setOwner(UUID owner, String displayName) {
        if (owner == null || owner.equals(new UUID(0L, 0L))
            || hasOwner() && !ownerId.equals(owner)) return false;
        if (level instanceof ServerLevel serverLevel
            && !PlayerTradePointSavedData.get(serverLevel).register(
                tradePointId, owner, serverLevel, worldPosition)) return false;
        String normalizedName = normalizeName(displayName);
        if (owner.equals(ownerId) && normalizedName.equals(ownerDisplayName)) return true;
        ownerId = owner;
        ownerDisplayName = normalizedName;
        if (tradePointDisplayName.isBlank()) tradePointDisplayName = normalizeName(normalizedName + "的贸易点");
        managers.remove(owner);
        register();
        markUpdated();
        return true;
    }
    public void setTradePointDisplayName(String displayName) {
        String normalized = normalizeName(displayName);
        if (normalized.equals(tradePointDisplayName)) return;
        tradePointDisplayName = normalized.isBlank()
            ? normalizeName(ownerDisplayName + "的贸易点") : normalized;
        markUpdated();
    }
    /** Reserved physical controls; station registration alone determines availability. */
    @Override public boolean enableFromWorldUi(ServerPlayer player) { return false; }
    @Override public boolean pauseFromWorldUi(ServerPlayer player) { return false; }
    @Override public boolean openPermissionsFromWorldUi(ServerPlayer player) {
        return PlayerTradePermissionService.open(player, this);
    }

    public void recordTrade(long value, long profitDelta, int cargoUnits) {
        if (value <= 0L && profitDelta == 0L && cargoUnits <= 0) return;
        totalCargoThroughput = saturatingAdd(totalCargoThroughput,
            Math.max(0, cargoUnits));
        totalTradeValue = saturatingAdd(totalTradeValue, Math.max(0L, value));
        netProfit = saturatingAdd(netProfit, profitDelta);
        markUpdated();
    }
    public Runnable tradeStatisticsCompensation() {
        long throughput=totalCargoThroughput, value=totalTradeValue, profit=netProfit;
        return () -> { totalCargoThroughput=throughput; totalTradeValue=value; netProfit=profit; markUpdated(); };
    }

    public boolean acceptsComponent(PlayerTradePointComponentType type,BlockPos pos) {
        if(!isAvailable()||type==null||pos==null
            ||!PlayerTradeFacilityAccess.isStatic(level,pos)||!cn.or15.cargoverse.playertrade.PlayerTradeStationBinding.inRange(this,pos))return false;
        var addresses=components.getOrDefault(type,java.util.Set.of());
        return addresses.contains(pos)||connectionTargets().size()<PlayerTradeLogisticsNetwork.MAX_ENDPOINTS
            &&(type!=PlayerTradePointComponentType.BEACON||addresses.isEmpty());
    }

    public boolean bindComponent(PlayerTradePointComponentType type,
                                 BlockPos pos) {
        if (!acceptsComponent(type,pos)) return false;
        var addresses = components.computeIfAbsent(type, ignored -> new java.util.LinkedHashSet<>());
        if (addresses.contains(pos)) return true;
        if (type == PlayerTradePointComponentType.BEACON && !addresses.isEmpty()) return false;
        if (connectionTargets().size() >= PlayerTradeLogisticsNetwork.MAX_ENDPOINTS) return false;
        addresses.add(pos.immutable());
        markUpdated();
        return true;
    }

    public void unbindComponent(PlayerTradePointComponentType type,
                                BlockPos pos) {
        var addresses = type == null ? null : components.get(type);
        if (pos == null || addresses == null || !addresses.remove(pos)) {
            return;
        }
        if (addresses.isEmpty()) components.remove(type);
        markUpdated();
    }

    public boolean isBoundComponent(PlayerTradePointComponentType type,
                                    BlockPos pos) {
        return isAvailable() && hasComponentAddress(type,pos)
            && cn.or15.cargoverse.playertrade.PlayerTradeStationBinding.inRange(this,pos);
    }
    public boolean hasComponentAddress(PlayerTradePointComponentType type, BlockPos pos) {
        return type!=null && pos!=null && components.getOrDefault(type,java.util.Set.of()).contains(pos);
    }


    /** Unique-address lookup only. Never silently choose a terminal from a multi-endpoint set. */
    public BlockPos componentPosition(PlayerTradePointComponentType type) {
        var positions = componentPositions(type);
        return positions.size() == 1 ? positions.getFirst() : null;
    }
    public List<BlockPos> componentPositions(PlayerTradePointComponentType type) {
        if (type == null) return List.of();
        return List.copyOf(components.getOrDefault(type, java.util.Set.of()));
    }

    public List<BlockPos> connectionTargets() {
        var targets = new java.util.ArrayList<BlockPos>();
        components.values().forEach(targets::addAll);
        return List.copyOf(targets);
    }

    public void unbindAllComponents() {
        clearAllBoundComponents();
    }
    public void clearAllBoundComponents() {
        boolean changed = !components.isEmpty();
        if (level instanceof ServerLevel serverLevel) {
            // Area membership is persistent even when one or more marker
            // chunks are not currently loaded.
            PlayerTradeAreaSavedData.get(serverLevel).unbindByCore(tradePointId);
        }
        Map.copyOf(components).forEach((type, positions) -> List.copyOf(positions).forEach(pos -> clearComponentBinding(type, pos)));
        components.clear();
        if (changed) markUpdated();
    }

    public int readinessMask() {
        int mask = settlementUnit.is(ModItems.VOID_SETTLEMENT_UNIT.get())
            ? PlayerTradePointReadiness.SETTLEMENT_UNIT.bit() : 0;
        if (!(level instanceof ServerLevel serverLevel)) {
            return cachedReadinessMask;
        }
        if (!isAvailable()) return 0;
        if(isWarehouseInventoryUsable()||fluidWarehouseAvailable())mask|=PlayerTradePointReadiness.STORAGE.bit();
        for (PlayerTradePointComponentType type
            : PlayerTradePointComponentType.values()) {
            if (componentPositions(type).stream().anyMatch(pos -> isComponentLoaded(serverLevel, pos)
                && isBoundComponent(type, pos) && hasComponentController(serverLevel, type, pos))) {
                mask |= type.readiness().bit();
            }
        }
        cachedReadinessMask = mask;
        return mask;
    }

    public static void serverTick(ServerLevel level, BlockPos pos,
                                  BlockState state,
                                  PlayerTradePointBlockEntity core) {
        if (level.getGameTime() % 20L != 0L) return;
        if (!PlayerTradeFacilityAccess.isStatic(level, pos) || !core.isAvailable()) return;
        core.removeMissingComponentControllers(level);
        int previousMask = core.cachedReadinessMask;
        int currentMask = core.readinessMask();
        boolean previousVault = core.cachedVaultAvailable;
        boolean previousFluid = core.cachedFluidAvailable;
        boolean previousLiving = core.cachedLivingAvailable;
        core.cachedVaultAvailable = core.isWarehouseInventoryUsable();
        core.cachedFluidAvailable = core.fluidWarehouseAvailable();
        core.cachedLivingAvailable = core.livingWarehouseAvailable();
        if (previousMask != currentMask || previousVault != core.cachedVaultAvailable || previousFluid != core.cachedFluidAvailable || previousLiving != core.cachedLivingAvailable) {
            core.markUpdated();
        }
    }

    private boolean hasComponentController(ServerLevel level,
        PlayerTradePointComponentType type, BlockPos pos) {
        var entity = level.getBlockEntity(pos);
        return entity instanceof PlayerTradePointBoundComponent component
            && type == component.componentType()
            && tradePointId.equals(component.tradePointId())
            && (!(entity instanceof WorldUiController ui)
                || ui.isWorldUiStructureValid());
    }
    private static boolean isComponentLoaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    /** Repairs stale bindings after external edits that skipped removal callbacks. */
    private void removeMissingComponentControllers(ServerLevel level) {
        for (var entry : Map.copyOf(components).entrySet()) {
            for (BlockPos pos : List.copyOf(entry.getValue())) {
                if (!isComponentLoaded(level, pos) || hasComponentController(level, entry.getKey(), pos)) continue;
                unbindComponent(entry.getKey(), pos);
            }
        }
    }

    /** Public station directory aggregates terminal quotations, never creates station-owned storage. */
    private List<cn.or15.cargoverse.playertrade.PlayerTradeInventory> terminalInventories() {
        if(!(level instanceof ServerLevel server)||!isAvailable())return List.of();
        var result=new java.util.ArrayList<cn.or15.cargoverse.playertrade.PlayerTradeInventory>();
        for(var type:List.of(PlayerTradePointComponentType.LOADER,PlayerTradePointComponentType.UNLOADER))
            for(var pos:componentPositions(type)) if(isBoundComponent(type,pos)&&isComponentLoaded(server,pos)
                && server.getBlockEntity(pos) instanceof PlayerCargoTerminalBlockEntity terminal
                && tradePointId.equals(terminal.tradePointId()))result.add(terminal.inventory());
        return result;
    }
    public List<PlayerTradeListing> listingSnapshot() {return terminalInventories().stream().flatMap(inv->inv.listingSnapshot().stream()).filter(row->row.salesEnabled()||row.purchasesEnabled()).toList();}
    public List<PlayerWarehouseRow> fluidWarehouseRows() {return terminalInventories().stream().flatMap(inv->inv.fluidWarehouseRows().stream()).filter(row->row.salesEnabled()||row.purchasesEnabled()).toList();}
    public List<PlayerWarehouseRow> livingWarehouseRows() {return terminalInventories().stream().flatMap(inv->inv.livingWarehouseRows().stream()).filter(row->row.salesEnabled()||row.purchasesEnabled()).toList();}
    public boolean isWarehouseInventoryUsable() {return terminalInventories().stream().anyMatch(inv->inv.isWarehouseInventoryUsable());}
    public boolean vaultAvailable() {return level instanceof ServerLevel?isWarehouseInventoryUsable():cachedVaultAvailable;}
    public boolean fluidWarehouseAvailable() {return terminalInventories().stream().anyMatch(inv->inv.fluidWarehouseAvailable());}
    public boolean livingWarehouseAvailable() {return terminalInventories().stream().anyMatch(inv->inv.livingWarehouseAvailable());}
    public int connectedWarehouses() {return (vaultAvailable()?PlayerWarehouseType.SOLID.bit():0)|(fluidWarehouseAvailable()?PlayerWarehouseType.LIQUID.bit():0)|(livingWarehouseAvailable()?PlayerWarehouseType.LIVING.bit():0);}
    public void refreshVaultStock() {terminalInventories().forEach(inv->inv.refreshVaultStock());}


    public long walletBalance() {
        return settlementUnit.is(ModItems.VOID_SETTLEMENT_UNIT.get())
            ? VoidSettlementUnitItem.balance(settlementUnit) : 0L;
    }

    public boolean hasSettlementUnit() {
        return settlementUnit.is(ModItems.VOID_SETTLEMENT_UNIT.get());
    }

    /** Read-only render view of the installed item, including its model components. */
    public ItemStack settlementUnitForDisplay() {
        return settlementUnit;
    }

    public boolean installSettlementUnit(ItemStack source) {
        if (!isAvailable()) return false;
        if (source == null || source.isEmpty() || hasSettlementUnit()
            || !source.is(ModItems.VOID_SETTLEMENT_UNIT.get())) return false;
        settlementUnit = source.copyWithCount(1);
        markUpdated();
        return true;
    }

    /** Inserting the actual value-bearing item claims an unowned core, including in creative. */
    public boolean claimWithSettlementUnit(ServerPlayer player, ItemStack source) {
        if (player == null || player.isSpectator() || level != player.level()
            || isRemoved() || !isWorldUiStructureValid()
            || !PlayerTradeFacilityAccess.requireStatic(player, worldPosition)
            || player.distanceToSqr(worldPosition.getCenter()) > 64
            || source == null || !source.is(ModItems.VOID_SETTLEMENT_UNIT.get())) return false;
        if (hasSettlementUnit()) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.player_trade_point.wallet_occupied"), true);
            return false;
        }
        if (hasOwner() && !isOwner(player)) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.player_trade_point.owner_only"), true);
            return false;
        }
        if (!setOwner(player.getUUID(), player.getGameProfile().getName())) return false;
        settlementUnit = source.copyWithCount(1);
        source.shrink(1);
        markUpdated();
        player.displayClientMessage(Component.translatable(
            "message.cargoverse.player_trade_point.wallet_installed"), true);
        return true;
    }

    /** The physical lever is unrestricted; authorization is checked after its pull animation. */
    @Override public boolean ejectSettlementFromWorldUi(ServerPlayer player) {
        if (!requireAvailable(player) || !hasSettlementUnit()) return false;
        if (!isOwner(player)) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.player_trade_point.owner_only"), true);
            return false;
        }
        var facing = getBlockState().getValue(PlayerTradePointBlock.FACING);
        Vec3 origin = PlayerTradePointSurfaces.settlementEjectionPosition(worldPosition, facing);
        var wallet = deregister();
        var item = new ItemEntity(level, origin.x, origin.y, origin.z, wallet);
        item.setDeltaMovement(facing.getStepX() * .2, .25, facing.getStepZ() * .2);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
        level.playSound(null, worldPosition, SoundEvents.DISPENSER_DISPENSE,
            SoundSource.BLOCKS, 1, 1);
        player.displayClientMessage(Component.translatable(
            "message.cargoverse.player_trade_point.wallet_removed"), true);
        return true;
    }

    public boolean canCreditWallet(long amount) {
        return amount >= 0L
            && settlementUnit.is(ModItems.VOID_SETTLEMENT_UNIT.get())
            && VoidSettlementUnitItem.canStore(settlementUnit, amount);
    }

    public boolean debitWallet(long amount) {
        long balance = walletBalance();
        if (amount < 0L || balance < amount) return false;
        VoidSettlementUnitItem.setBalance(settlementUnit, balance - amount);
        markUpdated();
        return true;
    }

    public boolean creditWallet(long amount) {
        if (!canCreditWallet(amount)) return false;
        VoidSettlementUnitItem.setBalance(settlementUnit,
            walletBalance() + amount);
        markUpdated();
        return true;
    }

    @Override public void onLoad() {
        super.onLoad(); register();
    }
    /** Destruction returns the installed wallet even for a suspended core. */
    public ItemStack unregister() {
        ItemStack removedWallet = settlementUnit;
        settlementUnit = ItemStack.EMPTY;
        if (level instanceof ServerLevel serverLevel) {
            unbindAllComponents();
            PlayerTradePointSavedData.get(serverLevel).remove(tradePointId);
        }
        return removedWallet;
    }

    /** Releasing ownership keeps the physical block and all external inventory contents. */
    public ItemStack deregister() {
        ItemStack wallet = unregister();
        tradePointId = UUID.randomUUID(); // Invalidate unloaded links and outstanding sessions.
        ownerId = new UUID(0L, 0L);
        ownerDisplayName = "";
        tradePointDisplayName = "";
        managers.clear();
        cachedReadinessMask = 0;
        cachedVaultAvailable = false;
        cachedFluidAvailable = false;
        cachedLivingAvailable = false;
        totalCargoThroughput = 0;
        totalTradeValue = 0;
        netProfit = 0;
        markUpdated();
        return wallet;
    }

    private void clearComponentBinding(PlayerTradePointComponentType type,
                                       BlockPos pos) {
        if (pos == null || !(level instanceof ServerLevel serverLevel)) return;
        if (type == PlayerTradePointComponentType.BEACON) {
            cn.or15.cargoverse.trademap.marker.PlayerTradePointBeaconSync
                .remove(serverLevel, pos);
        }
        if (!serverLevel.getChunkSource().hasChunk(pos.getX() >> 4,
            pos.getZ() >> 4)) return;
        if(serverLevel.getBlockEntity(pos) instanceof PlayerTradePointBoundComponent component)
            component.clearBindingFromCore(tradePointId);
    }
    private void register() {
        if (level instanceof ServerLevel serverLevel
            && !ownerId.equals(new UUID(0L, 0L))) {
            PlayerTradePointSavedData.get(serverLevel).register(tradePointId,
                ownerId, serverLevel, worldPosition);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveCoreState(tag, registries);
        CompoundTag componentTag = new CompoundTag();
        components.forEach((type, positions) ->
            componentTag.putLongArray(type.serializedName(), positions.stream().mapToLong(BlockPos::asLong).toArray()));
        tag.put("Components", componentTag);
    }

    private void saveCoreState(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putUUID("TradePointId", tradePointId);
        tag.putUUID("OwnerId", ownerId);
        tag.putString("OwnerDisplayName", ownerDisplayName);
        tag.putString("TradePointDisplayName", tradePointDisplayName);
        // Serialization must not resolve neighboring chunks while the chunk unload queue is draining.
        tag.putInt("ReadinessMask", cachedReadinessMask);
        tag.putLong("TotalCargoThroughput", totalCargoThroughput);
        tag.putLong("TotalTradeValue", totalTradeValue);
        tag.putLong("NetProfit", netProfit);
        tag.putLong("UiRevision", uiRevision);
        tag.putBoolean("VaultAvailable", cachedVaultAvailable);
        tag.putBoolean("FluidAvailable", cachedFluidAvailable);
        tag.putBoolean("LivingAvailable", cachedLivingAvailable);
        if (!settlementUnit.isEmpty()) {
            tag.put("SettlementUnit", settlementUnit.save(registries));
        }
        ListTag managerRows = new ListTag();
        for (PlayerTradeManager manager : managers.values()) {
            CompoundTag row = new CompoundTag();
            row.putUUID("PlayerId", manager.playerId());
            row.putString("PlayerName", manager.playerName());
            managerRows.add(row);
        }
        tag.put("Managers", managerRows);
    }

    @Override protected void loadAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tradePointId = tag.hasUUID("TradePointId")
            ? tag.getUUID("TradePointId") : UUID.randomUUID();
        ownerId = tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId")
            : new UUID(0L, 0L);
        ownerDisplayName = normalizeName(tag.getString("OwnerDisplayName"));
        tradePointDisplayName = normalizeName(
            tag.getString("TradePointDisplayName"));
        cachedReadinessMask = Math.max(0, tag.getInt("ReadinessMask"));
        totalCargoThroughput = Math.max(0L,
            tag.getLong("TotalCargoThroughput"));
        totalTradeValue = Math.max(0L, tag.getLong("TotalTradeValue"));
        netProfit = tag.getLong("NetProfit");
        uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        cachedVaultAvailable = tag.getBoolean("VaultAvailable");
        cachedFluidAvailable = tag.getBoolean("FluidAvailable");
        cachedLivingAvailable = tag.getBoolean("LivingAvailable");
        components.clear();
        CompoundTag componentTag = tag.getCompound("Components");
        for (PlayerTradePointComponentType type
            : PlayerTradePointComponentType.values()) {
            if (componentTag.contains(type.serializedName(), Tag.TAG_LONG_ARRAY)) {
                var addresses = new java.util.LinkedHashSet<BlockPos>();
                for (long address : componentTag.getLongArray(type.serializedName())) {
                    if (addresses.size() >= (type == PlayerTradePointComponentType.BEACON ? 1 : PlayerTradeLogisticsNetwork.MAX_ENDPOINTS)) break;
                    addresses.add(BlockPos.of(address));
                }
                if (!addresses.isEmpty()) components.put(type, addresses);
            }
        }
        settlementUnit = tag.contains("SettlementUnit", Tag.TAG_COMPOUND)
            ? ItemStack.parseOptional(registries,
                tag.getCompound("SettlementUnit")) : ItemStack.EMPTY;
        managers.clear();
        ListTag managerRows = tag.getList("Managers", Tag.TAG_COMPOUND);
        for (int index = 0; index < managerRows.size() && index < 64; index++) {
            CompoundTag row = managerRows.getCompound(index);
            if (!row.hasUUID("PlayerId")) continue;
            UUID playerId = row.getUUID("PlayerId");
            if (playerId.equals(ownerId)) continue;
            PlayerTradeManager manager = new PlayerTradeManager(playerId,
                row.getString("PlayerName"));
            managers.put(playerId, manager);
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        super.saveAdditional(tag, registries);
        saveCoreState(tag, registries);
        return tag;
    }
    @Override public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void markUpdated() {
        uiRevision = uiRevision == Long.MAX_VALUE ? 0L : uiRevision + 1L;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition,
            getBlockState(), getBlockState(), 3);
    }

    private static String normalizeName(String value) {
        if (value == null) return "";
        String normalized = value.trim();
        return normalized.length() <= 64 ? normalized : normalized.substring(0, 64);
    }

    private static long saturatingAdd(long left, long right) {
        try {
            return Math.addExact(left, right);
        } catch (ArithmeticException ignored) {
            return right >= 0L ? Long.MAX_VALUE : Long.MIN_VALUE;
        }
    }
}

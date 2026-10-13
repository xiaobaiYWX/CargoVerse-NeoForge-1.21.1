package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerTradeAreaMarkerBlock;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.locator.CargoOperationArea;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaType;
import cn.or15.cargoverse.playertrade.PlayerTradePointBoundComponent;
import cn.or15.cargoverse.playertrade.PlayerTradePointComponentType;
import cn.or15.cargoverse.playertrade.PlayerTradePointSavedData;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaSavedData;
import cn.or15.cargoverse.registry.ModBlockEntities;
import java.util.Arrays;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** One corner of a four-marker player trade operation area. */
public final class PlayerTradeAreaMarkerBlockEntity extends BlockEntity
    implements CargoOperationArea, PlayerTradePointBoundComponent {
    private UUID tradePointId;
    private UUID ownerId;
    private UUID areaId;
    private BlockPos[] corners = new BlockPos[0];

    public PlayerTradeAreaMarkerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLAYER_TRADE_AREA_MARKER.get(), pos, state);
    }

    public PlayerTradeAreaType areaType() {
        return getBlockState().getBlock() instanceof PlayerTradeAreaMarkerBlock block
            ? block.areaType() : PlayerTradeAreaType.LOADING;
    }

    @Override public CargoLocatorType locatorType() {
        return areaType().locatorType();
    }

    @Override public PlayerTradePointComponentType componentType() {
        return areaType().componentType();
    }

    @Override public UUID tradePointId() { return tradePointId; }
    @Override public UUID ownerId() { return ownerId; }
    public UUID areaId() { return areaId; }
    public boolean isFormed() { return areaId != null
        && corners.length == 4; }

    public BlockPos controllerPosition() {
        return Arrays.stream(corners).min(Comparator.<BlockPos>comparingInt(
            BlockPos::getX).thenComparingInt(BlockPos::getZ))
            .orElse(worldPosition);
    }

    public boolean isController() {
        return isFormed() && worldPosition.equals(controllerPosition());
    }

    public BlockPos[] cornerSnapshot() {
        return Arrays.stream(corners).map(BlockPos::immutable)
            .toArray(BlockPos[]::new);
    }

    /** Height is half the marker-to-marker side length, rounded up. */
    @Override public AABB areaBounds() {
        if (corners.length != 4) return new AABB(worldPosition);
        int minX = Arrays.stream(corners).mapToInt(BlockPos::getX).min()
            .orElse(worldPosition.getX());
        int maxX = Arrays.stream(corners).mapToInt(BlockPos::getX).max()
            .orElse(worldPosition.getX());
        int minZ = Arrays.stream(corners).mapToInt(BlockPos::getZ).min()
            .orElse(worldPosition.getZ());
        int maxZ = Arrays.stream(corners).mapToInt(BlockPos::getZ).max()
            .orElse(worldPosition.getZ());
        int side = Math.max(0, maxX - minX);
        int height = (side + 1) / 2;
        int y = corners[0].getY();
        return new AABB(minX + 0.5D, y, minZ + 0.5D,
            maxX + 0.5D, y + height, maxZ + 0.5D);
    }

    public void form(UUID formedAreaId, BlockPos[] areaCorners) {
        tradePointId = null;
        ownerId = null;
        areaId = formedAreaId;
        corners = Arrays.stream(areaCorners).map(BlockPos::immutable)
            .toArray(BlockPos[]::new);
        markUpdated();
    }

    public boolean bindTo(PlayerTradePointBlockEntity core) {
        if (!(level instanceof ServerLevel serverLevel) || core == null
            || !isFormed() || tradePointId != null) return false;
        BlockPos controller = controllerPosition();
        PlayerTradeAreaMarkerBlockEntity[] markers = areaMarkers(serverLevel);
        if (markers == null || !core.bindComponent(componentType(), controller)) {
            return false;
        }
        if (!PlayerTradeAreaSavedData.get(serverLevel).bind(areaId,
            core.tradePointId())) {
            core.unbindComponent(componentType(), controller);
            return false;
        }
        for (PlayerTradeAreaMarkerBlockEntity marker : markers) {
            marker.tradePointId = core.tradePointId();
            marker.ownerId = core.ownerId();
            marker.markUpdated();
        }
        return true;
    }

    public void unbind() {
        if (!(level instanceof ServerLevel serverLevel) || !isFormed()
            || tradePointId == null) return;
        UUID oldCoreId = tradePointId;
        PlayerTradePointBlockEntity core = PlayerTradePointSavedData.get(
            serverLevel).resolve(serverLevel, oldCoreId);
        if (core != null) {
            core.unbindComponent(componentType(), controllerPosition());
        }
        PlayerTradeAreaSavedData.get(serverLevel).unbind(areaId, oldCoreId);
        clearBindingOnLoadedMarkers(serverLevel, oldCoreId);
    }

    public void clearBindingFromCore(UUID coreId) {
        if (!(level instanceof ServerLevel serverLevel) || coreId == null
            || !coreId.equals(tradePointId)) return;
        PlayerTradeAreaSavedData.get(serverLevel).unbind(areaId, coreId);
        clearBindingOnLoadedMarkers(serverLevel, coreId);
    }

    public void clearArea(UUID expectedAreaId) {
        if (expectedAreaId != null && !expectedAreaId.equals(areaId)) return;
        tradePointId = null;
        ownerId = null;
        areaId = null;
        corners = new BlockPos[0];
        markUpdated();
    }

    /** Removes the logical area as a whole while leaving the other rods. */
    public void dissolve() {
        if (!(level instanceof ServerLevel serverLevel) || areaId == null) return;
        UUID oldAreaId = areaId;
        UUID oldCoreId = tradePointId;
        BlockPos controller = controllerPosition();
        BlockPos[] oldCorners = cornerSnapshot();
        PlayerTradePointBlockEntity core = PlayerTradePointSavedData.get(
            serverLevel).resolve(serverLevel, oldCoreId);
        PlayerTradeAreaSavedData.get(serverLevel).remove(oldAreaId);
        if (core != null) core.unbindComponent(componentType(), controller);
        for (BlockPos corner : oldCorners) {
            if (!serverLevel.getChunkSource().hasChunk(corner.getX() >> 4,
                corner.getZ() >> 4)) continue;
            if (serverLevel.getBlockEntity(corner)
                instanceof PlayerTradeAreaMarkerBlockEntity marker) {
                marker.clearArea(oldAreaId);
            }
        }
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel serverLevel) || areaId == null) return;
        PlayerTradeAreaSavedData.Entry entry = PlayerTradeAreaSavedData.get(
            serverLevel).entry(areaId);
        if (entry == null) {
            clearArea(areaId);
            return;
        }
        UUID registeredCore = entry.coreId();
        if (registeredCore != null
            && !PlayerTradePointSavedData.get(serverLevel).contains(
                registeredCore)) {
            PlayerTradeAreaSavedData.get(serverLevel).unbind(areaId,
                registeredCore);
            registeredCore = null;
        }
        tradePointId = registeredCore;
        ownerId = PlayerTradePointSavedData.get(serverLevel).ownerOf(
            registeredCore);
        markUpdated();
    }

    @Override protected void saveAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (tradePointId != null) tag.putUUID("TradePointId", tradePointId);
        if (ownerId != null) tag.putUUID("OwnerId", ownerId);
        if (areaId != null) tag.putUUID("AreaId", areaId);
        long[] encoded = Arrays.stream(corners).mapToLong(BlockPos::asLong)
            .toArray();
        tag.putLongArray("Corners", encoded);
    }

    @Override protected void loadAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tradePointId = tag.hasUUID("TradePointId")
            ? tag.getUUID("TradePointId") : null;
        ownerId = tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : null;
        areaId = tag.hasUUID("AreaId") ? tag.getUUID("AreaId") : null;
        long[] encoded = tag.getLongArray("Corners");
        corners = encoded.length == 4 ? Arrays.stream(encoded)
            .mapToObj(BlockPos::of).toArray(BlockPos[]::new) : new BlockPos[0];
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void markUpdated() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition,
            getBlockState(), getBlockState(), 3);
    }

    private PlayerTradeAreaMarkerBlockEntity[] areaMarkers(
        ServerLevel serverLevel) {
        if (!isFormed()) return null;
        PlayerTradeAreaMarkerBlockEntity[] result =
            new PlayerTradeAreaMarkerBlockEntity[corners.length];
        for (int index = 0; index < corners.length; index++) {
            BlockPos corner = corners[index];
            if (!serverLevel.getChunkSource().hasChunk(corner.getX() >> 4,
                corner.getZ() >> 4)
                || !(serverLevel.getBlockEntity(corner)
                    instanceof PlayerTradeAreaMarkerBlockEntity marker)
                || !areaId.equals(marker.areaId)) return null;
            result[index] = marker;
        }
        return result;
    }

    private void clearBindingOnLoadedMarkers(ServerLevel serverLevel,
                                              UUID expectedCoreId) {
        for (BlockPos corner : cornerSnapshot()) {
            if (!serverLevel.getChunkSource().hasChunk(corner.getX() >> 4,
                corner.getZ() >> 4)) continue;
            if (serverLevel.getBlockEntity(corner)
                instanceof PlayerTradeAreaMarkerBlockEntity marker
                && areaId.equals(marker.areaId)
                && expectedCoreId.equals(marker.tradePointId)) {
                marker.tradePointId = null;
                marker.ownerId = null;
                marker.markUpdated();
            }
        }
    }
}

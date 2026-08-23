package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trademap.marker.TradeMapNavigationMarkSync;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/** Client render anchor for the navigation beacon's continuous idle animation. */
public final class NavigationMarkBlockEntity extends BlockEntity {
    public static final int MAX_NAME_LENGTH = 64;
    private static final String NAME_TAG = "NavigationName";
    private static final String OWNER_TAG = "NavigationOwner";
    private static final String SHARED_TAG = "SharedNavigation";

    private String navigationName = "";
    private UUID navigationOwner;
    private boolean sharedNavigation;

    public NavigationMarkBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NAVIGATION_MARK.get(), pos, state);
    }

    public String navigationName() {
        return this.navigationName;
    }

    public UUID navigationOwner() {
        return this.navigationOwner;
    }

    public boolean sharedNavigation() {
        return this.sharedNavigation;
    }

    public boolean mayEdit(UUID playerId) {
        return mayEdit(this.navigationOwner, playerId);
    }

    public static boolean mayEdit(UUID ownerId, UUID playerId) {
        return ownerId == null || ownerId.equals(playerId);
    }

    public boolean updateNavigationSettings(String value, boolean shared,
                                            UUID ownerIfMissing) {
        String normalized = normalizeName(value);
        UUID nextOwner = this.navigationOwner == null
            ? ownerIfMissing : this.navigationOwner;
        if (normalized.equals(this.navigationName)
            && shared == this.sharedNavigation
            && java.util.Objects.equals(nextOwner, this.navigationOwner)) return false;
        this.navigationName = normalized;
        this.sharedNavigation = shared;
        this.navigationOwner = nextOwner;
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(),
                getBlockState(), 3);
        }
        return true;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel serverLevel
            && !this.navigationName.isBlank()) {
            TradeMapNavigationMarkSync.register(serverLevel, this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString(NAME_TAG, this.navigationName);
        if (this.navigationOwner != null) tag.putUUID(OWNER_TAG, this.navigationOwner);
        tag.putBoolean(SHARED_TAG, this.sharedNavigation);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.navigationName = normalizeName(tag.getString(NAME_TAG));
        this.navigationOwner = tag.hasUUID(OWNER_TAG) ? tag.getUUID(OWNER_TAG) : null;
        this.sharedNavigation = tag.getBoolean(SHARED_TAG);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public static String normalizeName(String value) {
        if (value == null) return "";
        StringBuilder result = new StringBuilder(Math.min(value.length(), MAX_NAME_LENGTH));
        value.codePoints().filter(codePoint -> !Character.isISOControl(codePoint))
            .forEach(codePoint -> {
                if (result.length() + Character.charCount(codePoint) <= MAX_NAME_LENGTH) {
                    result.appendCodePoint(codePoint);
                }
            });
        return result.toString().strip();
    }
}

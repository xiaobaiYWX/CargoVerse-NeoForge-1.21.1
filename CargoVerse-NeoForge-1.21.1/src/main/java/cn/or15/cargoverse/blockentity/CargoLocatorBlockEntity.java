package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoLocatorBlock;
import cn.or15.cargoverse.locator.CargoLocatorId;
import cn.or15.cargoverse.locator.CargoLocatorSavedData;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.locator.CargoOperationArea;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.trade.TradePointTerminalBindingService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Configurable origin and bounded operation volume owned by a locator block. */
public final class CargoLocatorBlockEntity extends BlockEntity
    implements TradePointInstanceBindingTarget, CargoOperationArea {
    public static final int MAX_RANGE = 32;
    public static final int MAX_OFFSET = 64;
    public static final int DEFAULT_OFFSET_X = 0;
    public static final int DEFAULT_OFFSET_Y = 1;
    public static final int DEFAULT_OFFSET_Z = 0;
    public static final int DEFAULT_WIDTH_X = 16;
    public static final int DEFAULT_WIDTH_Y = 8;
    public static final int DEFAULT_WIDTH_Z = 16;
    private int offsetX = DEFAULT_OFFSET_X;
    private int offsetY = DEFAULT_OFFSET_Y;
    private int offsetZ = DEFAULT_OFFSET_Z;
    private int widthX = DEFAULT_WIDTH_X;
    private int widthY = DEFAULT_WIDTH_Y;
    private int widthZ = DEFAULT_WIDTH_Z;
    private String generatedTradePointId = "";

    public CargoLocatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CARGO_LOCATOR.get(), pos, state);
    }

    @Override public CargoLocatorType locatorType() {
        return getBlockState().getBlock() instanceof CargoLocatorBlock block
            ? block.locatorType() : CargoLocatorType.LOADING;
    }

    public String locatorId() {
        if (!(this.level instanceof ServerLevel serverLevel)) return "";
        return CargoLocatorId.at(serverLevel, locatorType(), this.worldPosition)
            .value();
    }

    public int offsetX() { return this.offsetX; }
    public int offsetY() { return this.offsetY; }
    public int offsetZ() { return this.offsetZ; }
    public int widthX() { return this.widthX; }
    public int widthY() { return this.widthY; }
    public int widthZ() { return this.widthZ; }

    public void setConfiguration(int offsetX, int offsetY, int offsetZ,
                                 int widthX, int widthY, int widthZ) {
        this.offsetX = clampOffset(offsetX);
        this.offsetY = clampOffset(offsetY);
        this.offsetZ = clampOffset(offsetZ);
        this.widthX = clampSize(widthX);
        this.widthY = clampSize(widthY);
        this.widthZ = clampSize(widthZ);
        markUpdated();
        register();
    }

    @Override
    public void bindTradePointInstance(String tradePointId) {
        String normalized = TradePointIds.normalize(tradePointId);
        if (normalized.equals(this.generatedTradePointId)) return;
        this.generatedTradePointId = normalized;
        markUpdated();
        register();
    }

    @Override public String boundTradePointInstanceId() {
        return TradePointIds.normalize(this.generatedTradePointId);
    }

    public BlockPos offsetOrigin() {
        return this.worldPosition.offset(this.offsetX, this.offsetY, this.offsetZ);
    }

    @Override public AABB areaBounds() {
        return configuredAreaBounds(this.worldPosition, this.offsetX,
            this.offsetY, this.offsetZ, this.widthX, this.widthY,
            this.widthZ, facing());
    }

    static AABB configuredAreaBounds(BlockPos pointPos, int offsetX,
                                     int offsetY, int offsetZ, int widthX,
                                     int widthY, int widthZ,
                                     Direction facing) {
        BlockPos center = pointPos.offset(offsetX, offsetY, offsetZ);
        BlockPos minimum = center.offset(
            -widthX / 2 + evenAxisShift(widthX, facing, Direction.Axis.X),
            0,
            -widthZ / 2 + evenAxisShift(widthZ, facing, Direction.Axis.Z));
        return new AABB(minimum.getX(), minimum.getY(), minimum.getZ(),
            minimum.getX() + widthX, minimum.getY() + widthY,
            minimum.getZ() + widthZ);
    }

    private Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(CargoLocatorBlock.FACING)
            ? state.getValue(CargoLocatorBlock.FACING) : Direction.NORTH;
    }

    /**
     * The authored north state keeps the historical north-west bias. Rotating
     * the block rotates that half-block choice around the locator as well.
     */
    private static int evenAxisShift(int width, Direction facing,
                                     Direction.Axis axis) {
        if ((width & 1) != 0) return 0;
        return switch (axis) {
            case X -> facing == Direction.EAST || facing == Direction.SOUTH
                ? 1 : 0;
            case Z -> facing == Direction.SOUTH || facing == Direction.WEST
                ? 1 : 0;
            case Y -> 0;
        };
    }

    public Vec3 areaCenter() {
        AABB box = areaBounds();
        return box.getCenter();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        TradePointTerminalBindingService.trackLoaded(this);
        register();
    }

    public void unregister() {
        if (this.level instanceof ServerLevel serverLevel) {
            CargoLocatorSavedData.get(serverLevel).remove(locatorId());
        }
    }

    private void register() {
        if (!(this.level instanceof ServerLevel serverLevel)) return;
        String id = locatorId();
        CargoLocatorSavedData.get(serverLevel).register(
            new CargoLocatorSavedData.Entry(id, locatorType(),
                serverLevel.dimension().location().toString(),
                this.worldPosition, this.generatedTradePointId));
    }

    @Override
    protected void saveAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("OffsetX", this.offsetX);
        tag.putInt("OffsetY", this.offsetY);
        tag.putInt("OffsetZ", this.offsetZ);
        tag.putInt("WidthX", this.widthX);
        tag.putInt("WidthY", this.widthY);
        tag.putInt("WidthZ", this.widthZ);
        tag.putString("GeneratedTradePointId", this.generatedTradePointId);
    }

    @Override
    protected void loadAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.offsetX = readOffset(tag, "OffsetX", DEFAULT_OFFSET_X);
        this.offsetY = readOffset(tag, "OffsetY", DEFAULT_OFFSET_Y);
        this.offsetZ = readOffset(tag, "OffsetZ", DEFAULT_OFFSET_Z);
        this.widthX = readSize(tag, "WidthX", DEFAULT_WIDTH_X);
        this.widthY = readSize(tag, "WidthY", DEFAULT_WIDTH_Y);
        this.widthZ = readSize(tag, "WidthZ", DEFAULT_WIDTH_Z);
        this.generatedTradePointId = TradePointIds.normalize(
            tag.getString("GeneratedTradePointId"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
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

    private static int clampOffset(int value) {
        return Math.clamp(value, -MAX_OFFSET, MAX_OFFSET);
    }

    private static int clampSize(int value) {
        return Math.clamp(value, 1, MAX_RANGE);
    }

    private static int readOffset(CompoundTag tag, String key, int fallback) {
        return tag.contains(key) ? clampOffset(tag.getInt(key)) : fallback;
    }

    private static int readSize(CompoundTag tag, String key, int fallback) {
        return tag.contains(key) ? clampSize(tag.getInt(key)) : fallback;
    }
}

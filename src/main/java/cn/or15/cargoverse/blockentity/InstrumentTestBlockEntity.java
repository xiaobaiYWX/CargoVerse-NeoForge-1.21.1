package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.InstrumentTestBlock;
import cn.or15.cargoverse.worldui.WorldUiSurfaceOrientation;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.WorldUiTargetCache;
import cn.or15.cargoverse.worldui.test.InstrumentTestWorldUi;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.ArrayList;

/** Static controller for the reusable instrument preview surface. */
public final class InstrumentTestBlockEntity extends BlockEntity
    implements WorldUiController {
    private static final ResourceLocation MODEL_PREVIEW_TEMPLATE =
        ResourceLocation.fromNamespaceAndPath("cargoverse",
            "cargo/aui/atlas_g2/aui_atlas_g2_s");
    private static final String MODEL_PREVIEW_TAG = "ModelPreview";
    private boolean toggleOn;
    private double sliderValue = 50.0D;
    private long worldUiRevision;
    private CargoStructurePreviewSnapshot modelPreview =
        CargoStructurePreviewSnapshot.EMPTY;

    public InstrumentTestBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INSTRUMENT_TEST.get(), pos, state);
    }

    @Override
    public boolean isWorldUiStructureValid() {
        return getBlockState().getBlock() instanceof InstrumentTestBlock;
    }

    public boolean toggleOn() {
        return this.toggleOn;
    }

    public boolean toggleSwitch() {
        this.toggleOn = !this.toggleOn;
        markUpdated();
        return true;
    }

    public double sliderValue() {
        return this.sliderValue;
    }

    public CargoStructurePreviewSnapshot modelPreview() {
        return this.modelPreview;
    }

    public boolean setSliderValue(double value) {
        double next = InstrumentTestWorldUi.SLIDER.quantize(value);
        if (Math.abs(this.sliderValue - next) < 1.0E-9D) return true;
        this.sliderValue = next;
        this.worldUiRevision++;
        markUpdated();
        return true;
    }

    @Override
    public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        return WorldUiTargetCache.snapshot(this,
            InstrumentTestWorldUi.DEFINITION_ID, this.worldUiRevision, this.sliderValue, this::createWorldUiSurfaces);
    }

    private List<SurfaceAnchor> createWorldUiSurfaces() {
        Direction front = getBlockState().getValue(InstrumentTestBlock.FACING);
        Direction rightDirection = WorldUiSurfaceOrientation.right(front);
        Direction downDirection = WorldUiSurfaceOrientation.down(front);
        Vec3 normal = direction(front);
        Vec3 right = direction(rightDirection);
        Vec3 down = direction(downDirection);
        Vec3 center = Vec3.atCenterOf(this.worldPosition);
        Vec3 topLeft = center.add(normal.scale(0.501D))
            .subtract(right.scale(InstrumentTestWorldUi.WORLD_WIDTH * 0.5D))
            .subtract(down.scale(InstrumentTestWorldUi.WORLD_HEIGHT * 0.5D));
        SurfaceAnchor anchor = new SurfaceAnchor(this.worldPosition, "main",
            topLeft, right, down, normal,
            InstrumentTestWorldUi.WORLD_WIDTH,
            InstrumentTestWorldUi.WORLD_HEIGHT,
            InstrumentTestWorldUi.CANVAS_WIDTH,
            InstrumentTestWorldUi.CANVAS_HEIGHT, front);
        SurfaceAnchor normalButton = InstrumentTestWorldUi.NORMAL_BUTTON.place(
            this.worldPosition,
            Vec3.atLowerCornerOf(this.worldPosition).add(
                8.0D / 16.0D, 1.0D, 8.0D / 16.0D),
            new Vec3(1.0D, 0.0D, 0.0D),
            new Vec3(0.0D, 0.0D, 1.0D),
            new Vec3(0.0D, 1.0D, 0.0D),
            Direction.UP);
        SurfaceAnchor toggleSwitch = InstrumentTestWorldUi.TOGGLE_SWITCH.place(
            this.worldPosition,
            Vec3.atLowerCornerOf(this.worldPosition).add(
                11.0D / 16.0D, 1.0D, 9.0D / 16.0D),
            new Vec3(1.0D, 0.0D, 0.0D),
            new Vec3(0.0D, 0.0D, 1.0D),
            new Vec3(0.0D, 1.0D, 0.0D),
            Direction.UP);
        List<SurfaceAnchor> surfaces = new ArrayList<>();
        surfaces.add(anchor);
        surfaces.add(normalButton);
        surfaces.add(toggleSwitch);
        surfaces.add(InstrumentTestWorldUi.PULL_LEVER.place(this.worldPosition,
            Vec3.atLowerCornerOf(this.worldPosition).add(0.5D, 0.0D, 0.5D),
            new Vec3(1, 0, 0), new Vec3(0, 0, -1), new Vec3(0, -1, 0), Direction.DOWN));
        surfaces.add(InstrumentTestWorldUi.SLIDER.place(this.worldPosition,
            Vec3.atLowerCornerOf(this.worldPosition).add(
                0.0D, 1.0D, 1.0D / 16.0D),
            new Vec3(1.0D, 0.0D, 0.0D),
            new Vec3(0.0D, 0.0D, 1.0D),
            new Vec3(0.0D, 1.0D, 0.0D), Direction.UP,
            this.sliderValue));
        for (var preview : InstrumentTestWorldUi.LARGE_BUTTONS) {
            surfaces.add(preview.instance().place(this.worldPosition,
                Vec3.atLowerCornerOf(this.worldPosition).add(
                    (preview.startXMcpx() + 2.0D) / 16.0D,
                    1.0D, 13.5D / 16.0D),
                new Vec3(1.0D, 0.0D, 0.0D),
                new Vec3(0.0D, 0.0D, 1.0D),
                new Vec3(0.0D, 1.0D, 0.0D), Direction.UP));
        }
        return surfaces;
    }

    @Override
    protected void saveAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("ToggleOn", this.toggleOn);
        tag.putDouble("SliderValue", this.sliderValue);
    }

    @Override
    protected void loadAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.toggleOn = tag.getBoolean("ToggleOn");
        if (tag.contains("SliderValue")) {
            this.sliderValue = InstrumentTestWorldUi.SLIDER.quantize(
                tag.getDouble("SliderValue"));
        }
        this.modelPreview = tag.contains(MODEL_PREVIEW_TAG, Tag.TAG_COMPOUND)
            ? CargoStructurePreviewSnapshot.readFromTag(
                tag.getCompound(MODEL_PREVIEW_TAG))
            : CargoStructurePreviewSnapshot.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        if (this.level instanceof ServerLevel serverLevel) {
            this.modelPreview = CargoStructurePreviewSnapshot.readTemplate(
                serverLevel, MODEL_PREVIEW_TEMPLATE);
        }
        tag.put(MODEL_PREVIEW_TAG, this.modelPreview.saveToTag());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(),
                getBlockState(), 3);
        }
    }

    private static Vec3 direction(Direction direction) {
        return new Vec3(direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }
}

package cn.or15.vstrade.worldgen.structure;

import cn.or15.vstrade.registry.ModStructurePieceTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

public class PlacedTemplateStructurePiece extends TemplateStructurePiece {
    private static final String ROTATION_TAG = "Rotation";
    private static final String MIRROR_TAG = "Mirror";
    private final Rotation rotation;
    private final Mirror mirror;

    public PlacedTemplateStructurePiece(StructureTemplateManager templateManager, ResourceLocation templateId, BlockPos origin, Rotation rotation, Mirror mirror) {
        super(
            ModStructurePieceTypes.TEMPLATE_STRUCTURE_PIECE.get(),
            0,
            templateManager,
            templateId,
            templateId.toString(),
            makeSettings(rotation, mirror),
            origin
        );
        this.rotation = rotation;
        this.mirror = mirror;
    }

    public PlacedTemplateStructurePiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(
            ModStructurePieceTypes.TEMPLATE_STRUCTURE_PIECE.get(),
            tag,
            context.structureTemplateManager(),
            templateId -> makeSettings(readRotation(tag), readMirror(tag))
        );
        this.rotation = readRotation(tag);
        this.mirror = readMirror(tag);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString(ROTATION_TAG, this.rotation.name());
        tag.putString(MIRROR_TAG, this.mirror.name());
    }

    @Override
    protected void handleDataMarker(String metadata, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
    }

    private static StructurePlaceSettings makeSettings(Rotation rotation, Mirror mirror) {
        return new StructurePlaceSettings()
            .setRotation(rotation)
            .setMirror(mirror)
            .setIgnoreEntities(false);
    }

    private static Rotation readRotation(CompoundTag tag) {
        try {
            return Rotation.valueOf(tag.getString(ROTATION_TAG));
        } catch (IllegalArgumentException ex) {
            return Rotation.NONE;
        }
    }

    private static Mirror readMirror(CompoundTag tag) {
        try {
            return Mirror.valueOf(tag.getString(MIRROR_TAG));
        } catch (IllegalArgumentException ex) {
            return Mirror.NONE;
        }
    }
}

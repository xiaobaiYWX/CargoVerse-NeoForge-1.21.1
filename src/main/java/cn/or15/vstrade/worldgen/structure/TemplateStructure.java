package cn.or15.vstrade.worldgen.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.registry.ModStructureTypes;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

public class TemplateStructure extends Structure {
    public static final Codec<TemplateStructure> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            settingsCodec(instance),
            ResourceLocation.CODEC.fieldOf("template").forGetter(TemplateStructure::templateId),
            Codec.INT.optionalFieldOf("offset_y", 0).forGetter(TemplateStructure::offsetY),
            Codec.BOOL.optionalFieldOf("random_rotation", true).forGetter(TemplateStructure::randomRotation)
        ).apply(instance, TemplateStructure::new)
    );

    private final ResourceLocation templateId;
    private final int offsetY;
    private final boolean randomRotation;

    public TemplateStructure(StructureSettings settings, ResourceLocation templateId, int offsetY, boolean randomRotation) {
        super(settings);
        this.templateId = templateId;
        this.offsetY = offsetY;
        this.randomRotation = randomRotation;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        Optional<StructureTemplate> optionalTemplate = context.structureTemplateManager().get(this.templateId);
        if (optionalTemplate.isEmpty()) {
            VsKubeBridgeMod.LOGGER.warn("[VS-TRADE] Structure template not found for worldgen: {}", this.templateId);
            return Optional.empty();
        }

        Rotation rotation = this.randomRotation ? Rotation.getRandom(context.random()) : Rotation.NONE;
        Mirror mirror = Mirror.NONE;
        int centerX = context.chunkPos().getMiddleBlockX();
        int centerZ = context.chunkPos().getMiddleBlockZ();
        int surfaceY = context.chunkGenerator().getFirstOccupiedHeight(
            centerX,
            centerZ,
            Heightmap.Types.WORLD_SURFACE_WG,
            context.heightAccessor(),
            context.randomState()
        );

        StructureTemplate template = optionalTemplate.get();
        int width = template.getSize().getX();
        int depth = template.getSize().getZ();
        BlockPos origin = new BlockPos(
            centerX - Math.max(1, width) / 2,
            surfaceY + this.offsetY,
            centerZ - Math.max(1, depth) / 2
        );

        return Optional.of(new GenerationStub(origin, builder -> this.generatePieces(builder, context, origin, rotation, mirror)));
    }

    private void generatePieces(StructurePiecesBuilder builder, GenerationContext context, BlockPos origin, Rotation rotation, Mirror mirror) {
        builder.addPiece(new PlacedTemplateStructurePiece(context.structureTemplateManager(), this.templateId, origin, rotation, mirror));
    }

    @Override
    public StructureType<?> type() {
        return ModStructureTypes.TEMPLATE_STRUCTURE.get();
    }

    public ResourceLocation templateId() {
        return this.templateId;
    }

    public int offsetY() {
        return this.offsetY;
    }

    public boolean randomRotation() {
        return this.randomRotation;
    }
}

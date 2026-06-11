package cn.or15.vstrade.worldgen.skyland;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.Vec3i;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

public class SkyIslandSpreadPlacement extends RandomSpreadStructurePlacement {
    private static final MapCodec<SpreadParams> SPREAD_PARAMS_CODEC = RecordCodecBuilder.mapCodec(inst ->
        inst.group(
            Codec.intRange(0, 4096).fieldOf("spacing").forGetter(SpreadParams::spacing),
            Codec.intRange(0, 4096).fieldOf("separation").forGetter(SpreadParams::separation),
            RandomSpreadType.CODEC.optionalFieldOf("spread_type", RandomSpreadType.LINEAR).forGetter(SpreadParams::spreadType)
        ).apply(inst, SpreadParams::new)
    );

    private static final MapCodec<IslandParams> ISLAND_PARAMS_CODEC = RecordCodecBuilder.mapCodec(inst ->
        inst.group(
            Codec.INT.optionalFieldOf("min_land_y", 90).forGetter(IslandParams::minLandY),
            Codec.INT.optionalFieldOf("min_solid_depth", 12).forGetter(IslandParams::minSolidDepth),
            Codec.INT.optionalFieldOf("sample_radius", 1).forGetter(IslandParams::sampleRadius),
            Codec.INT.optionalFieldOf("footprint_radius", -1).forGetter(IslandParams::footprintRadius),
            Codec.INT.optionalFieldOf("max_relief", 12).forGetter(IslandParams::maxRelief),
            Codec.BOOL.optionalFieldOf("start_terrain_filter", true).forGetter(IslandParams::startTerrainFilter),
            Codec.BOOL.optionalFieldOf("jigsaw_support_check", false).forGetter(IslandParams::jigsawSupportCheck),
            Codec.INT.optionalFieldOf("jigsaw_max_support_height_diff", 30).forGetter(IslandParams::jigsawMaxSupportHeightDiff)
        ).apply(inst, IslandParams::new)
    );

    public static final Codec<SkyIslandSpreadPlacement> CODEC = ExtraCodecs.validate(
        RecordCodecBuilder.mapCodec(inst ->
            placementCodec(inst)
                .and(SPREAD_PARAMS_CODEC.forGetter(SkyIslandSpreadPlacement::spreadParams))
                .and(ISLAND_PARAMS_CODEC.forGetter(SkyIslandSpreadPlacement::islandParams))
                .apply(inst, SkyIslandSpreadPlacement::new)
        ),
        SkyIslandSpreadPlacement::validate
    ).codec();

    private final int minLandY;
    private final int minSolidDepth;
    private final int sampleRadius;
    private final int footprintRadius;
    private final int maxRelief;
    private final boolean startTerrainFilter;
    private final boolean jigsawSupportCheck;
    private final int jigsawMaxSupportHeightDiff;

    public SkyIslandSpreadPlacement(
        Vec3i locateOffset,
        StructurePlacement.FrequencyReductionMethod frequencyReductionMethod,
        float frequency,
        int salt,
        Optional<StructurePlacement.ExclusionZone> exclusionZone,
        SpreadParams spread,
        IslandParams island
    ) {
        this(
            locateOffset,
            frequencyReductionMethod,
            frequency,
            salt,
            exclusionZone,
            spread.spacing(),
            spread.separation(),
            spread.spreadType(),
            island.minLandY(),
            island.minSolidDepth(),
            island.sampleRadius(),
            island.footprintRadius(),
            island.maxRelief(),
            island.startTerrainFilter(),
            island.jigsawSupportCheck(),
            island.jigsawMaxSupportHeightDiff()
        );
    }

    public SkyIslandSpreadPlacement(
        Vec3i locateOffset,
        StructurePlacement.FrequencyReductionMethod frequencyReductionMethod,
        float frequency,
        int salt,
        Optional<StructurePlacement.ExclusionZone> exclusionZone,
        int spacing,
        int separation,
        RandomSpreadType spreadType,
        int minLandY,
        int minSolidDepth,
        int sampleRadius,
        int footprintRadius,
        int maxRelief,
        boolean startTerrainFilter,
        boolean jigsawSupportCheck,
        int jigsawMaxSupportHeightDiff
    ) {
        super(locateOffset, frequencyReductionMethod, frequency, salt, exclusionZone, spacing, separation, spreadType);
        this.minLandY = minLandY;
        this.minSolidDepth = minSolidDepth;
        this.sampleRadius = sampleRadius;
        this.footprintRadius = footprintRadius;
        this.maxRelief = maxRelief;
        this.startTerrainFilter = startTerrainFilter;
        this.jigsawSupportCheck = jigsawSupportCheck;
        this.jigsawMaxSupportHeightDiff = jigsawMaxSupportHeightDiff;
    }

    private static DataResult<SkyIslandSpreadPlacement> validate(SkyIslandSpreadPlacement placement) {
        if (placement.spacing() <= placement.separation()) {
            return DataResult.error(() -> "Spacing has to be larger than separation");
        }
        if (placement.sampleRadius < 0) {
            return DataResult.error(() -> "sample_radius must be >= 0");
        }
        if (placement.footprintRadius < -1) {
            return DataResult.error(() -> "footprint_radius must be >= -1");
        }
        if (placement.minSolidDepth < 0) {
            return DataResult.error(() -> "min_solid_depth must be >= 0");
        }
        if (placement.maxRelief < 0) {
            return DataResult.error(() -> "max_relief must be >= 0");
        }
        if (placement.jigsawMaxSupportHeightDiff < 0) {
            return DataResult.error(() -> "jigsaw_max_support_height_diff must be >= 0");
        }
        return DataResult.success(placement);
    }

    public int minLandY() {
        return this.minLandY;
    }

    public int minSolidDepth() {
        return this.minSolidDepth;
    }

    public int sampleRadius() {
        return this.sampleRadius;
    }

    public int footprintRadius() {
        return this.footprintRadius;
    }

    public int maxRelief() {
        return this.maxRelief;
    }

    public boolean startTerrainFilter() {
        return this.startTerrainFilter;
    }

    public boolean jigsawSupportCheck() {
        return this.jigsawSupportCheck;
    }

    public int jigsawMaxSupportHeightDiff() {
        return this.jigsawMaxSupportHeightDiff;
    }

    @Override
    public StructurePlacementType<?> type() {
        return ModPlacements.SKY_ISLAND_SPREAD.get();
    }

    private record SpreadParams(int spacing, int separation, RandomSpreadType spreadType) {
    }

    private record IslandParams(
        int minLandY,
        int minSolidDepth,
        int sampleRadius,
        int footprintRadius,
        int maxRelief,
        boolean startTerrainFilter,
        boolean jigsawSupportCheck,
        int jigsawMaxSupportHeightDiff
    ) {
    }

    private SpreadParams spreadParams() {
        return new SpreadParams(this.spacing(), this.separation(), this.spreadType());
    }

    private IslandParams islandParams() {
        return new IslandParams(
            this.minLandY,
            this.minSolidDepth,
            this.sampleRadius,
            this.footprintRadius,
            this.maxRelief,
            this.startTerrainFilter,
            this.jigsawSupportCheck,
            this.jigsawMaxSupportHeightDiff
        );
    }
}

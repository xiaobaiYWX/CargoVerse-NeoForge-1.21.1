package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;
import cn.or15.cargoverse.mixin.minecraft.BiomeClimateAccessor;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.biome.Biome;

/** Extracts the five semantic fill regions from chunks already received by the client. */
final class TradeMapSampler {
    private TradeMapSampler() {
    }

    static void sampleChunk(ClientLevel level, LevelChunk chunk, TradeMapStore store) {
        int baseX = chunk.getPos().getMinBlockX();
        int baseZ = chunk.getPos().getMinBlockZ();
        for (int localZ = 0; localZ < 16; localZ += TradeMapTile.SAMPLE_BLOCKS) {
            for (int localX = 0; localX < 16; localX += TradeMapTile.SAMPLE_BLOCKS) {
                Column selected = null;
                for (int dz = 0; dz < TradeMapTile.SAMPLE_BLOCKS; dz++) {
                    for (int dx = 0; dx < TradeMapTile.SAMPLE_BLOCKS; dx++) {
                        Column candidate = sampleColumn(level, chunk, localX + dx, localZ + dz);
                        if (selected == null || candidate.preferredOver(selected)) selected = candidate;
                    }
                }
                store.put(baseX + localX, baseZ + localZ, selected == null
                    ? TradeMapSample.UNEXPLORED : selected.toSample());
            }
        }
    }

    private static Column sampleColumn(ClientLevel level, LevelChunk chunk, int localX, int localZ) {
        int blockX = chunk.getPos().getMinBlockX() + localX;
        int blockZ = chunk.getPos().getMinBlockZ() + localZ;
        int minY = level.getMinBuildHeight();
        int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, localX, localZ) - 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (; y >= minY; y--) {
            pos.set(blockX, y, blockZ);
            BlockState state = chunk.getBlockState(pos);
            if (state.isAir()) continue;
            FluidState fluid = state.getFluidState();
            if (!fluid.isEmpty() && state.getCollisionShape(level, pos).isEmpty()) {
                if (fluid.is(FluidTags.WATER)) {
                    return new Column(y, TradeMapFillRegion.WATER, biomeData(level, pos));
                }
                if (fluid.is(FluidTags.LAVA)) {
                    return new Column(y, TradeMapFillRegion.LAVA, biomeData(level, pos));
                }
            }
            return new Column(y, TradeMapFillRegion.LAND, biomeData(level, pos));
        }

        pos.set(blockX, Math.max(minY, Math.min(0, level.getMaxBuildHeight() - 1)), blockZ);
        return new Column(TradeMapSample.NO_SURFACE, TradeMapFillRegion.VOID,
            biomeData(level, pos));
    }

    private static BiomeData biomeData(ClientLevel level, BlockPos pos) {
        BlockPos weatherPos = pos.getY() + 1 < level.getMaxBuildHeight()
            ? pos.above() : pos.immutable();
        Holder<Biome> biome = level.getBiome(weatherPos);
        Biome value = biome.value();
        BiomeClimateAccessor climateAccessor = (BiomeClimateAccessor) (Object) value;
        Biome.ClimateSettings climate = climateAccessor.cargoverse$getClimateSettings();
        return new BiomeData(TradeMapClimate.quantize(
                climateAccessor.cargoverse$invokeGetTemperature(weatherPos)),
            TradeMapClimate.quantize(climate.downfall()),
            TradeMapPrecipitation.fromBiome(value.getPrecipitationAt(weatherPos)));
    }

    private record Column(int y, TradeMapFillRegion region, BiomeData biome) {
        private boolean preferredOver(Column other) {
            if (this.y != other.y) return this.y > other.y;
            return priority(this.region) > priority(other.region);
        }

        private TradeMapSample toSample() {
            return new TradeMapSample(this.region, this.y,
                this.biome.temperature, this.biome.downfall,
                this.biome.precipitation);
        }

        private static int priority(TradeMapFillRegion region) {
            return switch (region) {
                case LAND -> 4;
                case LAVA -> 3;
                case WATER -> 2;
                case VOID -> 1;
                case UNEXPLORED -> 0;
            };
        }
    }

    private record BiomeData(int temperature, int downfall,
                             TradeMapPrecipitation precipitation) {
    }
}

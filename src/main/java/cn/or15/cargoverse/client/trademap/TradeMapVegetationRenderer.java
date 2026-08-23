package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;
import com.mojang.blaze3d.platform.NativeImage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Deterministic blue-noise vegetation scatter anchored to absolute world samples. */
final class TradeMapVegetationRenderer {
    static final int CANDIDATE_STEP_SAMPLES = 2;
    static final int MIN_SPACING_SAMPLES = 7;
    static final int ENUMERATION_MARGIN_SAMPLES = 20;
    static final int MOTIF_SCALE_NUMERATOR = 7;
    static final int MOTIF_SCALE_DENOMINATOR = 10;
    private static final long X_SALT = 0x9E3779B97F4A7C15L;
    private static final long Z_SALT = 0xC2B2AE3D27D4EB4FL;
    private static final long VARIANT_SALT = 0x165667B19E3779F9L;

    private TradeMapVegetationRenderer() {
    }

    static void render(NativeImage image, TradeMapRasterSnapshot snapshot,
                       int globalBaseSampleX, int globalBaseSampleZ, int lodFactor,
                       TradeMapRasterMasks masks, int haloCells) {
        int minX = globalBaseSampleX - ENUMERATION_MARGIN_SAMPLES;
        int minZ = globalBaseSampleZ - ENUMERATION_MARGIN_SAMPLES;
        int maxX = globalBaseSampleX + TradeMapTile.SIZE + ENUMERATION_MARGIN_SAMPLES;
        int maxZ = globalBaseSampleZ + TradeMapTile.SIZE + ENUMERATION_MARGIN_SAMPLES;
        Map<Long, Candidate> candidates = collectCandidates(snapshot, minX, minZ,
            maxX, maxZ, globalBaseSampleX, globalBaseSampleZ, lodFactor,
            masks, haloCells);

        List<Candidate> accepted = new ArrayList<>();
        for (Candidate candidate : candidates.values()) {
            if (isLocalPriorityMaximum(candidate, candidates)) accepted.add(candidate);
        }
        accepted.sort(Comparator.comparingInt(Candidate::sampleZ)
            .thenComparingInt(Candidate::sampleX));
        for (Candidate candidate : accepted) {
            draw(image, candidate.texture, candidate.sampleX, candidate.sampleZ,
                globalBaseSampleX, globalBaseSampleZ, lodFactor);
        }
    }

    private static Map<Long, Candidate> collectCandidates(TradeMapRasterSnapshot snapshot,
                                                           int minX, int minZ,
                                                           int maxX, int maxZ,
                                                           int globalBaseSampleX,
                                                           int globalBaseSampleZ,
                                                           int lodFactor,
                                                           TradeMapRasterMasks masks,
                                                           int haloCells) {
        Map<Long, Candidate> candidates = new HashMap<>();
        int firstX = alignCandidate(minX);
        int firstZ = alignCandidate(minZ);
        for (int sampleZ = firstZ; sampleZ <= maxZ; sampleZ += CANDIDATE_STEP_SAMPLES) {
            for (int sampleX = firstX; sampleX <= maxX; sampleX += CANDIDATE_STEP_SAMPLES) {
                if (snapshot.regionAt(sampleX, sampleZ) != TradeMapFillRegion.LAND) continue;
                if (!masks.isVisibleLandSample(sampleX, sampleZ,
                    globalBaseSampleX, globalBaseSampleZ, lodFactor, haloCells)) continue;
                int temperatureBand = TradeMapClimate.band(
                    snapshot.temperatureAt(sampleX, sampleZ));
                int downfallBand = TradeMapClimate.band(
                    snapshot.downfallAt(sampleX, sampleZ));
                TradeMapClimateProfile profile = TradeMapClimateProfile.forBands(
                    temperatureBand, downfallBand);
                long priority = priority(snapshot.placementSeed(), sampleX, sampleZ);
                Choice choice = chooseFittingMotif(snapshot, profile, sampleX, sampleZ,
                    priority);
                if (choice == null) continue;
                Candidate candidate = new Candidate(sampleX, sampleZ,
                    temperatureBand * 5 + downfallBand, priority, choice.texture);
                candidates.put(key(sampleX, sampleZ), candidate);
            }
        }
        return candidates;
    }

    private static Choice chooseFittingMotif(TradeMapRasterSnapshot snapshot,
                                             TradeMapClimateProfile profile,
                                             int sampleX, int sampleZ, long selector) {
        TradeMapVegetationKind[] kinds = profile.vegetation();
        if (kinds.length == 0) return null;
        TradeMapClimateTextures.Snapshot textures = snapshot.climateTextures();
        int firstKind = (int) Math.floorMod(selector, kinds.length);
        for (int requestedSize = 2; requestedSize >= 0; requestedSize--) {
            for (int kindOffset = 0; kindOffset < kinds.length; kindOffset++) {
                TradeMapVegetationKind kind = kinds[(firstKind + kindOffset) % kinds.length];
                if (sizeClass(kind) != requestedSize) continue;
                int variantCount = textures.variantCount(kind);
                if (variantCount == 0) continue;
                int firstVariant = (int) Math.floorMod(mix(selector ^ VARIANT_SALT),
                    variantCount);
                for (int variantOffset = 0; variantOffset < variantCount; variantOffset++) {
                    TradeMapRgbaTexture texture = textures.vegetation(kind,
                        firstVariant + variantOffset);
                    int radiusX = (scaledDimension(texture.width()) + 7) / 8;
                    int radiusZ = (scaledDimension(texture.height()) + 7) / 8;
                    if (isSafe(snapshot, sampleX, sampleZ, radiusX, radiusZ, kind)) {
                        return new Choice(texture);
                    }
                }
            }
        }
        return null;
    }

    private static boolean isLocalPriorityMaximum(Candidate candidate,
                                                   Map<Long, Candidate> candidates) {
        int radiusSquared = MIN_SPACING_SAMPLES * MIN_SPACING_SAMPLES;
        int firstX = alignCandidate(candidate.sampleX - MIN_SPACING_SAMPLES);
        int firstZ = alignCandidate(candidate.sampleZ - MIN_SPACING_SAMPLES);
        for (int z = firstZ; z <= candidate.sampleZ + MIN_SPACING_SAMPLES;
             z += CANDIDATE_STEP_SAMPLES) {
            for (int x = firstX; x <= candidate.sampleX + MIN_SPACING_SAMPLES;
                 x += CANDIDATE_STEP_SAMPLES) {
                Candidate other = candidates.get(key(x, z));
                if (other == null || other == candidate
                    || other.climateKey != candidate.climateKey) continue;
                long dx = (long) other.sampleX - candidate.sampleX;
                long dz = (long) other.sampleZ - candidate.sampleZ;
                if (dx * dx + dz * dz >= radiusSquared) continue;
                int priorityOrder = Long.compareUnsigned(other.priority, candidate.priority);
                if (priorityOrder > 0 || priorityOrder == 0
                    && key(other.sampleX, other.sampleZ) > key(candidate.sampleX,
                        candidate.sampleZ)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isSafe(TradeMapRasterSnapshot snapshot, int sampleX, int sampleZ,
                                  int radiusX, int radiusZ,
                                  TradeMapVegetationKind kind) {
        int centerHeight = snapshot.heightAt(sampleX, sampleZ);
        for (int z = -radiusZ; z <= radiusZ; z++) {
            for (int x = -radiusX; x <= radiusX; x++) {
                int nearbyX = sampleX + x;
                int nearbyZ = sampleZ + z;
                if (snapshot.regionAt(nearbyX, nearbyZ) != TradeMapFillRegion.LAND
                    || Math.abs((long) centerHeight - snapshot.heightAt(nearbyX, nearbyZ))
                        > TradeMapHeightShading.CLIFF_THRESHOLD_BLOCKS) {
                    return false;
                }
                TradeMapClimateProfile nearbyProfile = TradeMapClimateProfile.forBands(
                    TradeMapClimate.band(snapshot.temperatureAt(nearbyX, nearbyZ)),
                    TradeMapClimate.band(snapshot.downfallAt(nearbyX, nearbyZ)));
                if (!nearbyProfile.allows(kind)) return false;
            }
        }
        return true;
    }

    static int scaledDimension(int sourceDimension) {
        return Math.max(1, (sourceDimension * MOTIF_SCALE_NUMERATOR
            + MOTIF_SCALE_DENOMINATOR - 1) / MOTIF_SCALE_DENOMINATOR);
    }

    private static int sizeClass(TradeMapVegetationKind kind) {
        return switch (kind) {
            case ARBOR, GRASSLAND_TREES, SNOW_COVERED_NEEDLES,
                 TROPICAL_T3, TROPICAL_SHARED, TROPICAL_T4 -> 2;
            case CONIFER, DEAD_WOOD_T1, DEAD_WOOD_HOT, SHRUB -> 1;
            case DEAD_WOOD_T0, DRY_GRASS, GRASS, LICHEN, REED -> 0;
        };
    }

    private static int alignCandidate(int coordinate) {
        return coordinate + Math.floorMod(-coordinate, CANDIDATE_STEP_SAMPLES);
    }

    private static long priority(long seed, int sampleX, int sampleZ) {
        return mix(seed ^ (long) sampleX * X_SALT ^ (long) sampleZ * Z_SALT);
    }

    private static long mix(long value) {
        value ^= value >>> 30;
        value *= 0xBF58476D1CE4E5B9L;
        value ^= value >>> 27;
        value *= 0x94D049BB133111EBL;
        return value ^ value >>> 31;
    }

    private static long key(int x, int z) {
        return (long) x << 32 ^ z & 0xffffffffL;
    }

    private static void draw(NativeImage image, TradeMapRgbaTexture texture,
                             int sampleX, int sampleZ, int globalBaseSampleX,
                             int globalBaseSampleZ, int lodFactor) {
        int centerX = Math.floorDiv((sampleX - globalBaseSampleX)
            * TradeMapTile.SAMPLE_BLOCKS + TradeMapTile.SAMPLE_BLOCKS / 2, lodFactor);
        int centerZ = Math.floorDiv((sampleZ - globalBaseSampleZ)
            * TradeMapTile.SAMPLE_BLOCKS + TradeMapTile.SAMPLE_BLOCKS / 2, lodFactor);
        int width = Math.max(1,
            (scaledDimension(texture.width()) + lodFactor - 1) / lodFactor);
        int height = Math.max(1,
            (scaledDimension(texture.height()) + lodFactor - 1) / lodFactor);
        int left = centerX - width / 2;
        int top = centerZ - height / 2;
        for (int z = 0; z < height; z++) {
            for (int x = 0; x < width; x++) {
                int targetX = left + x;
                int targetZ = top + z;
                if (targetX < 0 || targetX >= image.getWidth()
                    || targetZ < 0 || targetZ >= image.getHeight()) continue;
                int foreground = texture.sampleScaled(x, z, width, height);
                if (foreground >>> 24 == 0) continue;
                int background = abgrToArgb(image.getPixelRGBA(targetX, targetZ));
                image.setPixelRGBA(targetX, targetZ, argbToAbgr(
                    TradeMapColorComposite.over(foreground, background)));
            }
        }
    }

    private static int abgrToArgb(int color) {
        return color & 0xFF00FF00 | (color & 0x00FF0000) >>> 16
            | (color & 0x000000FF) << 16;
    }

    private static int argbToAbgr(int color) {
        return abgrToArgb(color);
    }

    private record Choice(TradeMapRgbaTexture texture) {
    }

    private record Candidate(int sampleX, int sampleZ, int climateKey,
                             long priority, TradeMapRgbaTexture texture) {
    }
}

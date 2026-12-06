package cn.or15.cargoverse.worldui;

import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** Static canvas, role and interaction definition for one world-facing surface. */
public record WorldUiSurfaceDefinition(String id, int canvasWidth, int canvasHeight,
                                       List<WorldUiRegion> regions,
                                       WorldUiSurfaceKind kind) {
    public static final int MAX_CANVAS_DIMENSION = 4096;
    private static final Pattern SURFACE_ID = Pattern.compile("[a-z0-9_.-]+");

    public static WorldUiSurfaceDefinition display(String id, int canvasWidth,
                                                   int canvasHeight) {
        return display(id, canvasWidth, canvasHeight, List.of());
    }

    public static WorldUiSurfaceDefinition display(String id, int canvasWidth,
                                                   int canvasHeight,
                                                   List<WorldUiRegion> regions) {
        return new WorldUiSurfaceDefinition(id, canvasWidth, canvasHeight,
            regions, WorldUiSurfaceKind.DISPLAY);
    }

    /** Creates a transparent, non-interactive display over an authored model face. */
    public static WorldUiSurfaceDefinition overlay(String id, int canvasWidth,
                                                   int canvasHeight) {
        return new WorldUiSurfaceDefinition(id, canvasWidth, canvasHeight,
            List.of(), WorldUiSurfaceKind.OVERLAY);
    }

    public static WorldUiSurfaceDefinition control(String id, int canvasWidth,
                                                   int canvasHeight,
                                                   List<WorldUiRegion> regions) {
        return new WorldUiSurfaceDefinition(id, canvasWidth, canvasHeight,
            regions, WorldUiSurfaceKind.CONTROL);
    }

    /** Creates the common physical-button case: one action fills the whole face. */
    public static WorldUiSurfaceDefinition control(String id, int canvasWidth,
                                                   int canvasHeight,
                                                   ResourceLocation actionId) {
        return control(id, canvasWidth, canvasHeight, List.of(
            new WorldUiRegion(id,
                new SurfaceRect(0, 0, canvasWidth, canvasHeight), actionId)));
    }

    public WorldUiSurfaceDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(regions, "regions");
        Objects.requireNonNull(kind, "kind");
        if (!SURFACE_ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid World UI surface id: " + id);
        }
        if (canvasWidth <= 0 || canvasHeight <= 0
            || canvasWidth > MAX_CANVAS_DIMENSION
            || canvasHeight > MAX_CANVAS_DIMENSION) {
            throw new IllegalArgumentException("World UI canvas dimensions must be within 1.."
                + MAX_CANVAS_DIMENSION);
        }
        regions = List.copyOf(regions);
        validateRegions(regions, canvasWidth, canvasHeight);
    }

    public Optional<WorldUiRegion> hit(double canvasX, double canvasY) {
        for (var region : regions) if (region.bounds().contains(canvasX, canvasY)) return Optional.of(region);
        return Optional.empty();
    }

    private static void validateRegions(List<WorldUiRegion> regions,
                                        int canvasWidth, int canvasHeight) {
        Set<String> elementIds = new HashSet<>();
        for (int index = 0; index < regions.size(); index++) {
            WorldUiRegion region = Objects.requireNonNull(regions.get(index), "region");
            if (!elementIds.add(region.elementId())) {
                throw new IllegalArgumentException("Duplicate World UI element id: "
                    + region.elementId());
            }
            if (region.bounds().right() > canvasWidth
                || region.bounds().bottom() > canvasHeight) {
                throw new IllegalArgumentException("World UI region is outside its canvas: "
                    + region.elementId());
            }
            for (int other = 0; other < index; other++) {
                if (region.bounds().intersects(regions.get(other).bounds())) {
                    throw new IllegalArgumentException("World UI interaction regions overlap: "
                        + regions.get(other).elementId() + " and " + region.elementId());
                }
            }
        }
    }
}

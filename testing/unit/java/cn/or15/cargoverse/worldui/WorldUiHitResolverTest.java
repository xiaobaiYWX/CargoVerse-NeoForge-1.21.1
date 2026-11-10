package cn.or15.cargoverse.worldui;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorldUiHitResolverTest {
    @Test
    void clientAndServerCanResolveTheSameRegisteredActionFromAWorldHit() {
        ResourceLocation definitionId = ResourceLocation.parse("cargoverse:test_ui");
        ResourceLocation actionId = ResourceLocation.parse("cargoverse:press");
        WorldUiDefinitionRegistry registry = new WorldUiDefinitionRegistry();
        registry.register(new WorldUiDefinition(definitionId, List.of(
            WorldUiSurfaceDefinition.display("main", 100, 50, List.of(
                new WorldUiRegion("button", new SurfaceRect(20, 10, 30, 20), actionId))))));
        SurfaceAnchor anchor = new SurfaceAnchor(BlockPos.ZERO, "main",
            new Vec3(1, 1, 0), new Vec3(-1, 0, 0), new Vec3(0, -1, 0),
            new Vec3(0, 0, -1), 2, 1, 100, 50, Direction.NORTH);
        WorldUiTargetSnapshot target = new WorldUiTargetSnapshot(BlockPos.ZERO,
            definitionId, 3, List.of(anchor));
        BlockHitResult hit = new BlockHitResult(new Vec3(.4, .7, 0),
            Direction.NORTH, BlockPos.ZERO, false);

        WorldUiResolvedHit resolved = WorldUiHitResolver.resolve(registry,
            target, hit, .001).orElseThrow();
        assertEquals("button", resolved.region().elementId());
        assertEquals(actionId, resolved.region().actionId());
        assertEquals(30, resolved.hit().canvasX(), .0001);
        assertEquals(15, resolved.hit().canvasY(), .0001);
    }

    @Test
    void canvasMismatchCannotTriggerAnAction() {
        ResourceLocation definitionId = ResourceLocation.parse("cargoverse:test_ui");
        WorldUiDefinitionRegistry registry = new WorldUiDefinitionRegistry();
        registry.register(new WorldUiDefinition(definitionId, List.of(
            WorldUiSurfaceDefinition.display("main", 64, 64, List.of(
                new WorldUiRegion("button", new SurfaceRect(0, 0, 64, 64),
                    ResourceLocation.parse("cargoverse:press")))))));
        SurfaceAnchor anchor = new SurfaceAnchor(BlockPos.ZERO, "main",
            new Vec3(1, 1, 0), new Vec3(-1, 0, 0), new Vec3(0, -1, 0),
            new Vec3(0, 0, -1), 1, 1, 100, 100, Direction.NORTH);
        WorldUiTargetSnapshot target = new WorldUiTargetSnapshot(BlockPos.ZERO,
            definitionId, 0, List.of(anchor));
        assertTrue(WorldUiHitResolver.resolve(registry, target,
            new BlockHitResult(new Vec3(.5, .5, 0), Direction.NORTH,
                BlockPos.ZERO, false), .001).isEmpty());
    }

    @Test
    void eyeRayCanResolveAnActionOnATiltedSurface() {
        ResourceLocation definitionId = ResourceLocation.parse("cargoverse:tilted_ui");
        ResourceLocation actionId = ResourceLocation.parse("cargoverse:next");
        WorldUiDefinitionRegistry registry = new WorldUiDefinitionRegistry();
        registry.register(new WorldUiDefinition(definitionId, List.of(
            WorldUiSurfaceDefinition.control("button", 16, 16, List.of(
                new WorldUiRegion("next", new SurfaceRect(0, 0, 16, 16), actionId))))));
        double inverseRoot = 1.0D / Math.sqrt(2.0D);
        SurfaceAnchor anchor = new SurfaceAnchor(BlockPos.ZERO, "button",
            new Vec3(1, 1, 0), new Vec3(-1, 0, 0),
            new Vec3(0, -inverseRoot, inverseRoot),
            new Vec3(0, -inverseRoot, -inverseRoot),
            1, 1, 16, 16, Direction.NORTH);
        WorldUiTargetSnapshot target = new WorldUiTargetSnapshot(BlockPos.ZERO,
            definitionId, 0, List.of(anchor));

        WorldUiResolvedHit resolved = WorldUiHitResolver.resolveRay(registry,
            target, new Vec3(.5, .5, -2), new Vec3(0, 0, 1), 8).orElseThrow();
        assertEquals("next", resolved.region().elementId());
        assertEquals(actionId, resolved.region().actionId());
    }
}

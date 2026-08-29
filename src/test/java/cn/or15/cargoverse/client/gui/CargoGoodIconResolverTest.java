package cn.or15.cargoverse.client.gui;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CargoGoodIconResolverTest {
    private static final ResourceLocation ICON = ResourceLocation.parse("addon:textures/gui/ore.png");

    @Test
    void prefersGoodThenQuestionMarkWithoutLookingUpAnyClassDecals() {
        Map<ResourceLocation, CargoGoodIconResolver.Texture> textures = new HashMap<>();
        textures.put(ICON, new CargoGoodIconResolver.Texture(ICON, 32, 32));
        textures.put(CargoGoodIconResolver.NONE, new CargoGoodIconResolver.Texture(CargoGoodIconResolver.NONE, 32, 32));
        var resolver = new CargoGoodIconResolver(id -> {
            assertFalse(id.getPath().startsWith("textures/block/decal/"));
            return Optional.ofNullable(textures.get(id));
        });
        assertEquals(ICON, resolver.resolve(ICON).orElseThrow().location());
        assertEquals(CargoGoodIconResolver.NONE, resolver.resolve(null).orElseThrow().location());
        textures.remove(ICON);
        resolver.clear();
        assertEquals(CargoGoodIconResolver.NONE, resolver.resolve(ICON).orElseThrow().location());
        textures.clear();
        resolver.clear();
        assertTrue(resolver.resolve(ICON).isEmpty());
    }

    @Test
    void cachesMissingTexturesAndReloadAllowsNewPackToSupplyThem() {
        var reads = new AtomicInteger();
        Map<ResourceLocation, CargoGoodIconResolver.Texture> textures = new HashMap<>();
        var resolver = new CargoGoodIconResolver(id -> {
            reads.incrementAndGet();
            return Optional.ofNullable(textures.get(id));
        });
        assertTrue(resolver.resolve(ICON).isEmpty());
        assertTrue(resolver.resolve(ICON).isEmpty());
        assertEquals(2, reads.get());
        textures.put(ICON, new CargoGoodIconResolver.Texture(ICON, 64, 32));
        assertTrue(resolver.resolve(ICON).isEmpty());
        resolver.clear();
        var texture = resolver.resolve(ICON).orElseThrow();
        assertEquals(64, texture.width());
        assertEquals(32, texture.height());
        assertEquals(3, reads.get());
    }
}

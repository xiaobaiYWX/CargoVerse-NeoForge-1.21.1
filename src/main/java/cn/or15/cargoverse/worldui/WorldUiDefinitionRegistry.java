package cn.or15.cargoverse.worldui;

import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Explicit registry for World UI definitions. It is independent of Menu and Screen registration. */
public final class WorldUiDefinitionRegistry {
    public static final WorldUiDefinitionRegistry GLOBAL = new WorldUiDefinitionRegistry();

    private final Map<ResourceLocation, WorldUiDefinition> definitions = new LinkedHashMap<>();

    public synchronized WorldUiDefinition register(WorldUiDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        if (this.definitions.putIfAbsent(definition.id(), definition) != null) {
            throw new IllegalArgumentException("Duplicate World UI definition: " + definition.id());
        }
        return definition;
    }

    public synchronized Optional<WorldUiDefinition> get(ResourceLocation id) {
        return Optional.ofNullable(this.definitions.get(id));
    }

    public synchronized Collection<WorldUiDefinition> values() {
        return List.copyOf(this.definitions.values());
    }
}

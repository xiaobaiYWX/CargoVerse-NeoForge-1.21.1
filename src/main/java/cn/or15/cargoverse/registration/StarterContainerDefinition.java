package cn.or15.cargoverse.registration;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

/** Guaranteed starter equipment reuses a physical model without its acquisition rules. */
public record StarterContainerDefinition(ResourceLocation id, ResourceLocation containerDefinition) {
    public static final String DIRECTORY = "starter_containers";

    public static StarterContainerDefinition fromJson(ResourceLocation id, JsonObject json) {
        CargoDataJson.requireSchemaVersion(json, "starter container " + id);
        return new StarterContainerDefinition(id,
            CargoDataJson.requiredResourceLocation(json, "container_definition", "starter container " + id));
    }
}

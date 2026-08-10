package cn.or15.cargoverse.cargo;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.Map;

public final class CargoValueConstantsReloadListener extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ResourceLocation DEFAULT_ID = ResourceLocation.fromNamespaceAndPath("cargoverse", "default");
    public static final CargoValueConstantsReloadListener INSTANCE = new CargoValueConstantsReloadListener();

    private volatile CargoValueConstants constants = CargoValueConstants.EMPTY;

    private CargoValueConstantsReloadListener() {
        super(GSON, "cargo_value_constants");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> object, ResourceManager resourceManager, ProfilerFiller profiler) {
        JsonElement selected = object.get(DEFAULT_ID);
        if (selected == null && object.size() == 1) selected = object.values().iterator().next();
        if (selected == null || !selected.isJsonObject()) {
            throw new IllegalArgumentException("Exactly one cargo value constants file is required; preferred id is cargoverse:default");
        }
        this.constants = CargoValueConstants.fromJson(selected.getAsJsonObject());
    }

    public CargoValueConstants get() {
        return this.constants;
    }
}

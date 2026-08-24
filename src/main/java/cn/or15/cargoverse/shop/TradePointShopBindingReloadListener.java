package cn.or15.cargoverse.shop;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.trade.TradePointDefinitionReloadListener;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.LinkedHashMap;
import java.util.Map;

/** Loads mirrored trade-point shop bindings from trade_points/shop_definitions. */
public final class TradePointShopBindingReloadListener extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final TradePointShopBindingReloadListener INSTANCE = new TradePointShopBindingReloadListener();

    private volatile Map<ResourceLocation, TradePointShopBinding> bindings = Map.of();

    private TradePointShopBindingReloadListener() {
        super(GSON, "trade_points/shop_definitions");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects,
                         ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        Map<ResourceLocation, TradePointShopBinding> loaded = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : objects.entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                CargoVerseMod.LOGGER.warn("[CargoVerse] Ignoring non-object trade-point shop binding {}", entry.getKey());
                continue;
            }
            TradePointShopBinding binding = TradePointShopBinding.fromJson(
                entry.getKey(), entry.getValue().getAsJsonObject());
            if (binding.definitionPool().isEmpty()) {
                CargoVerseMod.LOGGER.error("[CargoVerse] Trade-point shop binding {} has no valid definitions", entry.getKey());
            }
            loaded.put(entry.getKey(), binding);
        }
        this.bindings = Map.copyOf(loaded);
        CargoVerseMod.LOGGER.info("[CargoVerse] Loaded {} trade-point shop bindings", this.bindings.size());
    }

    public TradePointShopBinding get(String tradePointDefinitionId) {
        ResourceLocation id = ResourceLocation.tryParse(tradePointDefinitionId == null ? "" : tradePointDefinitionId.trim());
        return id == null ? null : this.bindings.get(id);
    }

    public String selectDefinition(String tradePointDefinitionId, long seed) {
        TradePointShopBinding binding = get(tradePointDefinitionId);
        if (binding == null) {
            CargoVerseMod.LOGGER.error("[CargoVerse] Trade point {} has no mirrored shop binding", tradePointDefinitionId);
            return "";
        }
        if (!TradePointDefinitionReloadListener.INSTANCE.contains(binding.tradePointDefinitionId())) {
            CargoVerseMod.LOGGER.error("[CargoVerse] Shop binding {} has no mirrored trade-point definition",
                binding.tradePointDefinitionId());
            return "";
        }
        ResourceLocation selected = binding.select(seed,
            id -> ShopDefinitionReloadListener.INSTANCE.get(id.toString()) != null);
        if (selected == null) {
            CargoVerseMod.LOGGER.error("[CargoVerse] Trade-point shop binding {} has no loadable shop definitions",
                binding.tradePointDefinitionId());
            return "";
        }
        return selected.toString();
    }
}

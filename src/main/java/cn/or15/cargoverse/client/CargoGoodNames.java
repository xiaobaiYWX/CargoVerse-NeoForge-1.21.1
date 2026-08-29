package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.data.CargoGoodCatalog;
import cn.or15.cargoverse.cargo.data.CargoGoodPresentation;
import cn.or15.cargoverse.client.gui.CargoGoodIcon;
import cn.or15.cargoverse.trade.CargoGood;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.Map;

@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class CargoGoodNames {
    private static final CargoGoodCatalog CATALOG = new CargoGoodCatalog();
    private CargoGoodNames() {}

    public static Component name(String raw) {
        String id = CargoGood.normalize(raw);
        return CargoGood.NONE.id().equals(id) ? Component.translatable("gui.cargoverse.cargo_good.none")
            : Component.literal(CATALOG.displayName(id));
    }

    public static @Nullable ResourceLocation icon(String raw) {
        return CATALOG.icon(CargoGood.normalize(raw));
    }

    public static void receive(Map<String, CargoGoodPresentation> entries, boolean first, boolean last) {
        CATALOG.receive(entries, first, last);
        if (last) CargoGoodIcon.clearCache();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        CATALOG.clear();
        CargoGoodIcon.clearCache();
    }
}

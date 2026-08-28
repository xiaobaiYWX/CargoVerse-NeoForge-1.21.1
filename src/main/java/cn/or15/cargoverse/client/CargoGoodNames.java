package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.data.CargoGoodCatalog;
import cn.or15.cargoverse.trade.CargoClass;
import cn.or15.cargoverse.trade.CargoGood;
import net.minecraft.network.chat.Component;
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
        return CargoGood.NONE.id().equals(id) ? Component.translatable(CargoClass.NONE.translationKey())
            : Component.literal(CATALOG.displayName(id));
    }

    public static void receive(Map<String, String> names, boolean first, boolean last) {
        CATALOG.receive(names, first, last);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) { CATALOG.clear(); }
}

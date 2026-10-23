package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.data.ItemCargoClassificationCatalog;
import cn.or15.cargoverse.network.ItemCargoClassificationsPacket;
import cn.or15.cargoverse.trade.CargoClass;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.jetbrains.annotations.Nullable;

/** Shared read-only classification cache for worn-goggle hints and warehouse search. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class ClientItemCargoClassifications {
    private static final ItemCargoClassificationCatalog CATALOG = new ItemCargoClassificationCatalog();
    private static long revision;
    private ClientItemCargoClassifications() {}
    public static @Nullable CargoClass resolve(ResourceLocation item) { return CATALOG.resolve(item); }
    public static @Nullable cn.or15.cargoverse.cargo.data.ItemCargoClassifications.Detail detail(ResourceLocation item) {
        return CATALOG.detail(item);
    }
    public static long revision() { return revision; }
    public static void receive(ItemCargoClassificationsPacket packet) {
        CATALOG.receive(packet.classifications(), packet.first(), packet.last());
        if (packet.last()) revision++;
    }
    @SubscribeEvent public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        CATALOG.clear();
        revision++;
    }
}

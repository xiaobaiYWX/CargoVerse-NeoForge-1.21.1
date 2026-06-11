package cn.or15.vstrade.registry;

import cn.or15.vstrade.connector.CargoConnectorAttachment;
import org.valkyrienskies.mod.api.ValkyrienSkies;
import org.valkyrienskies.mod.api.VsApi;

public final class VsTradeValkyrien {
    private static boolean initialized = false;

    private VsTradeValkyrien() {
    }

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        VsApi api = ValkyrienSkies.api();
        api.registerAttachment(api.newAttachmentRegistrationBuilder(CargoConnectorAttachment.class)
            .useLegacySerializer()
            .build());
    }
}

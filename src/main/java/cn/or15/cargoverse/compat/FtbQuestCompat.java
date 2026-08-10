package cn.or15.cargoverse.compat;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

public final class FtbQuestCompat {
    private static Method purchaseRecorder;
    private static Method saleRecorder;

    private FtbQuestCompat() {
    }

    public static boolean initialize() {
        if (!ModList.get().isLoaded("ftbquests")) {
            return false;
        }
        try {
            Class<?> integration = Class.forName("cn.or15.cargoverse.compat.ftb.FtbQuestIntegration");
            integration.getMethod("initialize").invoke(null);
            purchaseRecorder = integration.getMethod("recordPurchase", ServerPlayer.class, String.class);
            saleRecorder = integration.getMethod("recordSale", ServerPlayer.class, String.class);
            return true;
        } catch (ReflectiveOperationException exception) {
            CargoVerseMod.LOGGER.error("Failed to initialize optional FTB Quests integration", exception);
            purchaseRecorder = null;
            saleRecorder = null;
            return false;
        }
    }

    public static void recordPurchase(ServerPlayer player, String cargoDefinitionId) {
        invoke(purchaseRecorder, player, cargoDefinitionId);
    }

    public static void recordSale(ServerPlayer player, String cargoDefinitionId) {
        invoke(saleRecorder, player, cargoDefinitionId);
    }

    private static void invoke(Method method, ServerPlayer player, String cargoDefinitionId) {
        if (method == null || player == null || cargoDefinitionId == null || cargoDefinitionId.isBlank()) {
            return;
        }
        try {
            method.invoke(null, player, cargoDefinitionId);
        } catch (ReflectiveOperationException exception) {
            CargoVerseMod.LOGGER.error("Failed to update optional FTB Quests cargo progress", exception);
        }
    }
}

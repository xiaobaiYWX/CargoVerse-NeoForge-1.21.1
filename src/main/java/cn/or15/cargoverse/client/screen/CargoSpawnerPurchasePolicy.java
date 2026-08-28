package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.CargoDisplaySnapshot;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.menu.CargoSpawnerMenu;
import cn.or15.cargoverse.trade.CargoShippingLicense;
import net.minecraft.client.Minecraft;

import cn.or15.cargoverse.client.screen.CargoSpawnerListItems.TaskListEntry;

/** Computes purchase availability independently from rendering and button wiring. */
final class CargoSpawnerPurchasePolicy {
    private static final String LANG = "screen.cargoverse.cargo_assembly_terminal.";

    private CargoSpawnerPurchasePolicy() {}

    static LockState evaluate(CargoSpawnerMenu menu, TaskListEntry entry) {
        if (entry == null) return new LockState(true, false, false, "");
        CargoDisplaySnapshot snapshot = snapshot(menu, entry);
        int required = menu.getRequiredProsperity(entry.saleSlotKey());
        String reason = "";
        if (snapshot.templateId().isBlank()) reason = text("lock.invalid_definition");
        else if (menu.getProsperityLevel() < required) reason = text("lock.prosperity", required);
        else if (!CargoShippingLicense.canPurchase(menu.getLicenseLevel(), snapshot.cargoLevel()))
            reason = text("lock.license", snapshot.cargoLevel());
        boolean soldOut = entry.remainingStock() == 0;
        boolean insufficientFunds = !snapshot.templateId().isBlank() && entry.pricePreview() != null
            && entry.pricePreview().currentPrice() > 0
            && (Minecraft.getInstance().player == null || CurrencyService.availableValue(
                Minecraft.getInstance().player, snapshot.currencyId()) < entry.pricePreview().currentPrice());
        return new LockState(!reason.isBlank() || soldOut || insufficientFunds,
            insufficientFunds, soldOut, reason);
    }

    static CargoDisplaySnapshot snapshot(CargoSpawnerMenu menu, TaskListEntry entry) {
        if (entry == null) return CargoDisplaySnapshot.EMPTY;
        CargoDisplaySnapshot bySlot = menu.getCargoDisplaySnapshot(entry.saleSlotKey());
        return bySlot.templateId().isBlank() ? menu.getCargoDisplaySnapshot(entry.cargoDefinitionId()) : bySlot;
    }

    private static String text(String key, Object... args) {
        return CargoTerminalScreenSupport.text(LANG, key, args);
    }

    record LockState(boolean locked, boolean insufficientFunds, boolean soldOut, String reason) {}
}

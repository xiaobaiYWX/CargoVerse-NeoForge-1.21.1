package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.locator.CargoLocatorType;

/** The loading and unloading area types owned by their respective cargo terminals. */
public enum PlayerTradeAreaType {
    LOADING(CargoLocatorType.LOADING,
        PlayerTradePointComponentType.LOADER, PlayerTradePointReadiness.LOADING_AREA),
    UNLOADING(CargoLocatorType.UNLOADING,
        PlayerTradePointComponentType.UNLOADER, PlayerTradePointReadiness.UNLOADING_AREA);

    private final CargoLocatorType locatorType;
    private final PlayerTradePointComponentType terminalComponent;
    private final PlayerTradePointReadiness readiness;

    PlayerTradeAreaType(CargoLocatorType locatorType,
                        PlayerTradePointComponentType terminalComponent,
                        PlayerTradePointReadiness readiness) {
        this.locatorType = locatorType;
        this.terminalComponent = terminalComponent;
        this.readiness = readiness;
    }

    public CargoLocatorType locatorType() { return locatorType; }
    public PlayerTradePointComponentType terminalComponent() { return terminalComponent; }
    public PlayerTradePointReadiness readiness() { return readiness; }
}

package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.locator.CargoLocatorType;

public enum PlayerCargoTerminalType {
    LOADER(CargoLocatorType.LOADING, PlayerTradePointComponentType.LOADER),
    UNLOADER(CargoLocatorType.UNLOADING,
        PlayerTradePointComponentType.UNLOADER);

    private final CargoLocatorType locatorType;
    private final PlayerTradePointComponentType componentType;
    PlayerCargoTerminalType(CargoLocatorType locatorType,
                            PlayerTradePointComponentType componentType) {
        this.locatorType = locatorType;
        this.componentType = componentType;
    }
    public CargoLocatorType locatorType() { return locatorType; }
    public PlayerTradePointComponentType componentType() {
        return componentType;
    }
}

package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.locator.CargoLocatorType;

/** The two independently marked operation areas of a player trade point. */
public enum PlayerTradeAreaType {
    LOADING(CargoLocatorType.LOADING,
        PlayerTradePointComponentType.LOADING_AREA),
    UNLOADING(CargoLocatorType.UNLOADING,
        PlayerTradePointComponentType.UNLOADING_AREA);

    private final CargoLocatorType locatorType;
    private final PlayerTradePointComponentType componentType;

    PlayerTradeAreaType(CargoLocatorType locatorType,
                        PlayerTradePointComponentType componentType) {
        this.locatorType = locatorType;
        this.componentType = componentType;
    }

    public CargoLocatorType locatorType() { return locatorType; }
    public PlayerTradePointComponentType componentType() { return componentType; }
}

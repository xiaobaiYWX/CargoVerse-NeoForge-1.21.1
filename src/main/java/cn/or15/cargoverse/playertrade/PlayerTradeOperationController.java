package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.locator.CargoOperationArea;

/** Read-only operation-volume contract shared by fixed terminals and marker-based facilities. */
public interface PlayerTradeOperationController extends CargoOperationArea, PlayerTradePointBoundComponent {
    PlayerTradeAreaType areaType();
    boolean isAreaUsable();
}

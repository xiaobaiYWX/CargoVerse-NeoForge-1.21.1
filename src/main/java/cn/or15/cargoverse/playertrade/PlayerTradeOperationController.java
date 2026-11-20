package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.locator.CargoOperationArea;

/** Read-only operation-volume contract for fixed player trade terminals. */
public interface PlayerTradeOperationController extends CargoOperationArea, PlayerTradePointBoundComponent {
    boolean isAreaUsable();
}

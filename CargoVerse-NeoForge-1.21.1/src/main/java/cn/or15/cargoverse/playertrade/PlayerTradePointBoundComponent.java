package cn.or15.cargoverse.playertrade;

import java.util.UUID;

/** Runtime identity shared by every block that can bind to a player core. */
public interface PlayerTradePointBoundComponent {
    PlayerTradePointComponentType componentType();
    UUID tradePointId();
    UUID ownerId();
    UUID placedBy();
    void recordPlacement(UUID playerId);
    boolean bindTo(cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity core);
    void clearBindingFromCore(UUID coreId);
}

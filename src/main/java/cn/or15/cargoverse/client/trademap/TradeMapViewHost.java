package cn.or15.cargoverse.client.trademap;

/** An active map host owns foreground texture work; background warming must not compete with it. */
public interface TradeMapViewHost {
    boolean isTradeMapExpanded();
}

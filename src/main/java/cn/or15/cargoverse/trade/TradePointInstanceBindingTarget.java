package cn.or15.cargoverse.trade;

/**
 * A functional terminal that stores only a runtime trade-point instance UUID.
 *
 * <p>Implementations must resolve definitions through the registration owned by
 * a {@link TradePointRegistrationAnchor}; they must not accept or persist a
 * trade-point definition ID as binding input.</p>
 */
public interface TradePointInstanceBindingTarget {
    void bindTradePointInstance(String tradePointId);
}

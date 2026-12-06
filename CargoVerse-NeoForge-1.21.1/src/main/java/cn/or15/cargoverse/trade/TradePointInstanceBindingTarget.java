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

    /** Current runtime trade-point instance, or an empty string when unbound. */
    String boundTradePointInstanceId();

    /** Clears a manual binding without changing terminal-specific settings. */
    default void unbindTradePointInstance() {
        bindTradePointInstance("");
    }
}

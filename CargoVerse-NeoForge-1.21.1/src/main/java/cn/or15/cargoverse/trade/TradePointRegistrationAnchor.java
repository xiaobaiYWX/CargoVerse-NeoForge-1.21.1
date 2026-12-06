package cn.or15.cargoverse.trade;

/** A structure terminal that owns and validates one trade-point registration. */
public interface TradePointRegistrationAnchor {
    String effectiveTradePointId();

    void bindTradePointRegistration(String instanceId,
                                    String tradePointDefinitionId);
}

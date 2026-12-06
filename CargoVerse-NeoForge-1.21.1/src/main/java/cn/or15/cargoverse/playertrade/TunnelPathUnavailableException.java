package cn.or15.cargoverse.playertrade;
/** A disconnected, unloaded or still-budgeted route cannot authorize a mutation. */
public final class TunnelPathUnavailableException extends IllegalStateException {
    public TunnelPathUnavailableException(){super("No verified logistics path to a compatible storage endpoint");}
}

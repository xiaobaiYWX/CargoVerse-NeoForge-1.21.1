package cn.or15.cargoverse.cargo;

import java.util.UUID;

/** Server-measured, single-use hold. UI time is not authorization. */
public final class CargoInspectionHold {
    public static final long REQUIRED_NANOS=3_000_000_000L;
    private UUID token;
    private long started;
    private Object fingerprint;
    public UUID begin(long now,Object fingerprint) {
        this.token=UUID.randomUUID();this.started=now;this.fingerprint=fingerprint;return token;
    }
    public UUID token(){return token==null?new UUID(0,0):token;}
    public void cancel(){token=null;fingerprint=null;}
    public boolean consume(UUID provided,long now,Object current) {
        boolean valid=token!=null&&token.equals(provided)&&now>=started
            &&now-started>=REQUIRED_NANOS&&now-started<=15_000_000_000L
            &&java.util.Objects.equals(fingerprint,current);
        cancel();return valid;
    }
}

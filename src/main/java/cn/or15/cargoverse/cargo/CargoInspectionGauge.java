package cn.or15.cargoverse.cargo;

import net.minecraft.network.FriendlyByteBuf;

/** Numeric presentation only: the client never parses formatted text or runs transport evaluation. */
public record CargoInspectionGauge(Kind kind, double axisMin, double axisMax,
    Double lower, Double upper, Double current, String unit) {
    public enum Kind { LIGHT, PRESSURE, HUMIDITY, SEALING, CONTAINMENT, TEMPERATURE, LIFETIME, IMPACT, TILT }

    public CargoInspectionGauge {
        java.util.Objects.requireNonNull(kind);
        java.util.Objects.requireNonNull(unit);
        finite(axisMin); finite(axisMax);
        for(Double value:new Double[]{lower,upper,current})if(value!=null)finite(value);
        if(axisMin>=axisMax || lower!=null&&upper!=null&&lower>upper || unit.length()>16)
            throw new IllegalArgumentException("Invalid inspection gauge");
    }
    private static void finite(double value) {
        if(!Double.isFinite(value)||Math.abs(value)>1e15)throw new IllegalArgumentException("Invalid gauge number");
    }
    public double fraction(double value){return Math.clamp((value-axisMin+(graded()?0.5:0))/(axisMax-axisMin+(graded()?1:0)),0,1);}
    private boolean graded(){return kind==Kind.SEALING||kind==Kind.CONTAINMENT;}
    // Grade artwork has three cells for levels 0, 1, 2. Mark safe cell boundaries, not their centres.
    public double lowerFraction(){return lower==null?0:fraction(lower-(graded()?0.5:0));}
    public double upperFraction(){return upper==null?1:fraction(upper+(graded()?0.5:0));}
    public Boolean compliant(){return current==null?null:(lower==null||current>=lower)&&(upper==null||current<=upper)
        &&(kind!=Kind.LIFETIME||current>0);}

    public void write(FriendlyByteBuf b) {
        b.writeEnum(kind);b.writeDouble(axisMin);b.writeDouble(axisMax);
        optional(b,lower);optional(b,upper);optional(b,current);b.writeUtf(unit,16);
    }
    public static CargoInspectionGauge read(FriendlyByteBuf b) {
        return new CargoInspectionGauge(b.readEnum(Kind.class),b.readDouble(),b.readDouble(),optional(b),optional(b),optional(b),b.readUtf(16));
    }
    private static void optional(FriendlyByteBuf b,Double value){b.writeBoolean(value!=null);if(value!=null)b.writeDouble(value);}
    private static Double optional(FriendlyByteBuf b){return b.readBoolean()?b.readDouble():null;}
}

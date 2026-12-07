package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.content.CargoName;
import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.cargo.content.CargoKind;
import net.minecraft.network.FriendlyByteBuf;
import java.util.List;

/** Bounded player-facing projection, never native cargo NBT or transport rules. */
public record CargoInspectionView(long id, String name, Component cargoName, String good, String quantity,
    String owner, RemainingSpace remainingSpace, String mass, long loss, boolean canClear,
    List<Entry> abilities, List<Entry> readings, LivingSummary living) {
    public CargoInspectionView(long id,String name,Component cargoName,String good,String quantity,
        String owner,RemainingSpace remainingSpace,String mass,long loss,boolean canClear,List<Entry> abilities,List<Entry> readings) {
        this(id,name,cargoName,good,quantity,owner,remainingSpace,mass,loss,canClear,abilities,readings,null);
    }
    /** Living cargo is measured in chamber slots here, including when the chamber is empty. */
    public record RemainingSpace(CargoKind kind, int amount) {
        public RemainingSpace {
            if (amount < 0) throw new IllegalArgumentException("Negative remaining cargo space");
        }
        private void write(FriendlyByteBuf buffer) {
            buffer.writeEnum(kind);
            buffer.writeVarInt(amount);
        }
        private static RemainingSpace read(FriendlyByteBuf buffer) {
            return new RemainingSpace(buffer.readEnum(CargoKind.class), buffer.readVarInt());
        }
    }
    /** Small header metadata; individual state never becomes a transport-condition row. */
    public record LivingSummary(int count,int usedSpace,int capacity,float minimumHealth) {
        public LivingSummary {
            if(count<1||usedSpace<0||capacity<1||!Float.isFinite(minimumHealth)||minimumHealth<=0)
                throw new IllegalArgumentException("Invalid living inspection summary");
        }
        public String slots() {return usedSpace+"/"+capacity;}
        public String hearts() {return cn.or15.cargoverse.cargo.transport.model.TransportPresentation.number(minimumHealth/2.0);}
    }
    public Component cargoLabel() {
        return living == null || cargoName.equals(Component.empty()) ? cargoName : cargoName.copy().append("x" + living.count());
    }
    private static final int MAX_ROWS=32,MAX_TEXT=512,MAX_ARGUMENTS=16;
    /** Readings carry a risk key in state; abilities carry their bounded icon presentation token. */
    public record Entry(String key, String value, String state, CargoInspectionGauge gauge, List<String> arguments) {
        public Entry {
            java.util.Objects.requireNonNull(key);java.util.Objects.requireNonNull(value);java.util.Objects.requireNonNull(state);
            arguments=List.copyOf(arguments);
            if(arguments.size()>MAX_ARGUMENTS)throw new IllegalArgumentException("Too many inspection text arguments");
        }
        public Entry(String key,String value,String state,CargoInspectionGauge gauge){this(key,value,state,gauge,List.of());}
        public static Entry ability(String id,String translationKey,List<String> arguments,String icon) {
            return new Entry(id,translationKey,icon,null,arguments);
        }
    }
    public CargoInspectionView {
        abilities = List.copyOf(abilities); readings = List.copyOf(readings);
        if(abilities.size()>MAX_ROWS||readings.size()>MAX_ROWS)throw new IllegalArgumentException("Too many inspection rows");
        if(abilities.stream().anyMatch(e->e.gauge()!=null)||readings.stream().anyMatch(e->!e.arguments().isEmpty()))
            throw new IllegalArgumentException("Inspection abilities and readings have different presentation contracts");
    }
    public void write(FriendlyByteBuf b) {
        b.writeVarLong(id); text(b,name); CargoName.write(b,cargoName); text(b,good); text(b,quantity);
        text(b,owner); b.writeNullable(remainingSpace, (buffer, space) -> space.write(buffer));
        text(b,mass); b.writeVarLong(loss); b.writeBoolean(canClear);
        rows(b,abilities); rows(b,readings);
        b.writeBoolean(living!=null);if(living!=null){b.writeVarInt(living.count());b.writeVarInt(living.usedSpace());b.writeVarInt(living.capacity());b.writeFloat(living.minimumHealth());}
    }
    public static CargoInspectionView read(FriendlyByteBuf b) {
        return new CargoInspectionView(b.readVarLong(), b.readUtf(MAX_TEXT),CargoName.read(b),b.readUtf(MAX_TEXT),b.readUtf(MAX_TEXT),
            b.readUtf(MAX_TEXT),b.readNullable(RemainingSpace::read),b.readUtf(MAX_TEXT),b.readVarLong(),b.readBoolean(),
            rows(b),rows(b),b.readBoolean()?new LivingSummary(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readFloat()):null);
    }
    private static void text(FriendlyByteBuf b,String s) { b.writeUtf(s.length()>MAX_TEXT?s.substring(0,MAX_TEXT):s,MAX_TEXT); }
    private static void rows(FriendlyByteBuf b,List<Entry> rows) {
        b.writeVarInt(rows.size()); for(var row:rows) {
            text(b,row.key());text(b,row.value());text(b,row.state());
            b.writeBoolean(row.gauge()!=null);if(row.gauge()!=null)row.gauge().write(b);
            b.writeVarInt(row.arguments().size());for(String argument:row.arguments())text(b,argument);
        }
    }
    private static List<Entry> rows(FriendlyByteBuf b) {
        int count=b.readVarInt(); if(count<0||count>MAX_ROWS) throw new IllegalArgumentException("Invalid inspection rows");
        var out=new java.util.ArrayList<Entry>(count);
        for(int i=0;i<count;i++) {
            String key=b.readUtf(MAX_TEXT),value=b.readUtf(MAX_TEXT),state=b.readUtf(MAX_TEXT);
            var gauge=b.readBoolean()?CargoInspectionGauge.read(b):null;
            int size=b.readVarInt();if(size<0||size>MAX_ARGUMENTS)throw new IllegalArgumentException("Invalid inspection text arguments");
            var arguments=new java.util.ArrayList<String>(size);
            for(int j=0;j<size;j++)arguments.add(b.readUtf(MAX_TEXT));
            out.add(new Entry(key,value,state,gauge,arguments));
        }
        return List.copyOf(out);
    }
}

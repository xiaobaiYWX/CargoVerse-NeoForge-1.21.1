package cn.or15.cargoverse.cargo;

import net.minecraft.network.FriendlyByteBuf;
import java.util.List;

/** Bounded player-facing projection, never native cargo NBT or transport rules. */
public record CargoInspectionView(long id, String name, String cargoName, String good, String quantity,
    String owner, String price, String mass, long loss, boolean canClear,
    List<Entry> abilities, List<Entry> readings) {
    /** Readings carry a risk key in state; abilities carry their bounded icon presentation token. */
    public record Entry(String key, String value, String state) { }
    public CargoInspectionView { abilities = List.copyOf(abilities); readings = List.copyOf(readings); }
    public void write(FriendlyByteBuf b) {
        b.writeVarLong(id); text(b,name); text(b,cargoName); text(b,good); text(b,quantity);
        text(b,owner); text(b,price); text(b,mass); b.writeVarLong(loss); b.writeBoolean(canClear);
        rows(b,abilities); rows(b,readings);
    }
    public static CargoInspectionView read(FriendlyByteBuf b) {
        return new CargoInspectionView(b.readVarLong(), b.readUtf(512),b.readUtf(512),b.readUtf(512),b.readUtf(512),
            b.readUtf(512),b.readUtf(512),b.readUtf(512),b.readVarLong(),b.readBoolean(),rows(b),rows(b));
    }
    private static void text(FriendlyByteBuf b,String s) { b.writeUtf(s.length()>512?s.substring(0,512):s,512); }
    private static void rows(FriendlyByteBuf b,List<Entry> rows) {
        if(rows.size()>32) throw new IllegalArgumentException("Too many inspection rows");
        b.writeVarInt(rows.size()); for(var row:rows) {text(b,row.key());text(b,row.value());text(b,row.state());}
    }
    private static List<Entry> rows(FriendlyByteBuf b) {
        int count=b.readVarInt(); if(count<0||count>32) throw new IllegalArgumentException("Invalid inspection rows");
        var out=new java.util.ArrayList<Entry>();
        for(int i=0;i<count;i++) out.add(new Entry(b.readUtf(512),b.readUtf(512),b.readUtf(512)));
        return List.copyOf(out);
    }
}

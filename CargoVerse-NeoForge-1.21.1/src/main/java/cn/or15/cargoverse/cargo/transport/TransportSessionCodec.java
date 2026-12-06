package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.transport.model.*;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Shared persisted numerical session. A load codec quarantines the entire native envelope on failure. */
public final class TransportSessionCodec {
    private TransportSessionCodec() {}
    public static void write(CompoundTag tag,TransportSession session) {
        tag.putString("TransportSession",TransportJson.writeSession(session).toString());
    }
    public static TransportSession read(CompoundTag tag) {
        if(!tag.contains("TransportSession",Tag.TAG_STRING) || tag.getString("TransportSession").length()>65_536)
            throw new IllegalArgumentException("Missing/oversized transport session");
        var result=TransportJson.restoreSession(JsonParser.parseString(tag.getString("TransportSession")).getAsJsonObject(),"cargo.transport_session");
        if(result.quarantined()) throw new IllegalArgumentException(result.error());
        return result.value();
    }
}

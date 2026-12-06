package cn.or15.cargoverse.cargo.data;

import com.google.gson.*;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;

/** Reject duplicate keys BEFORE Gson's object tree can silently overwrite their original values. */
public final class StrictDataJson {
    private StrictDataJson() {}
    public static JsonElement read(Reader source) throws IOException {
        JsonReader reader=new JsonReader(source);
        JsonElement value=read(reader,0);
        if(reader.peek()!=JsonToken.END_DOCUMENT) throw invalid(reader,"Trailing JSON data");
        return value;
    }
    private static JsonElement read(JsonReader reader,int depth) throws IOException {
        if(depth>64) throw invalid(reader,"JSON nesting exceeds 64");
        return switch(reader.peek()) {
            case BEGIN_OBJECT -> {
                reader.beginObject(); var o=new JsonObject();
                while(reader.hasNext()) {
                    String key=reader.nextName();
                    if(o.has(key)) throw invalid(reader,"Duplicate JSON key "+key);
                    o.add(key,read(reader,depth+1));
                }
                reader.endObject(); yield o;
            }
            case BEGIN_ARRAY -> {
                reader.beginArray(); var a=new JsonArray();
                while(reader.hasNext()) a.add(read(reader,depth+1));
                reader.endArray(); yield a;
            }
            case STRING -> new JsonPrimitive(reader.nextString());
            case NUMBER -> new JsonPrimitive(new BigDecimal(reader.nextString()));
            case BOOLEAN -> new JsonPrimitive(reader.nextBoolean());
            case NULL -> { reader.nextNull(); yield JsonNull.INSTANCE; }
            default -> throw invalid(reader,"JSON value required");
        };
    }
    private static IllegalArgumentException invalid(JsonReader reader,String text) {
        return new IllegalArgumentException(reader.getPath()+": "+text);
    }
}

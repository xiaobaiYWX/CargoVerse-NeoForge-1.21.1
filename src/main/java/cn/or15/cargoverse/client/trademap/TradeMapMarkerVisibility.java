package cn.or15.cargoverse.client.trademap;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Set;

/** Visibility is separate from learned marker data and survives cache reloads. */
final class TradeMapMarkerVisibility {
    private static final int MAGIC = 0x48494445; // HIDE: optional old-file-compatible tail
    private final Set<String> hidden = new LinkedHashSet<>();

    boolean hide(String id) { return hidden.add(id); }
    boolean show(String id) { return hidden.remove(id); }
    boolean visible(String id) { return !hidden.contains(id); }

    void write(DataOutputStream output) throws IOException {
        output.writeInt(MAGIC);
        output.writeInt(hidden.size());
        for (String id : hidden) output.writeUTF(id);
    }

    void read(DataInputStream input, int maximum) throws IOException {
        if (input.available() == 0) return;
        if (input.readInt() != MAGIC) throw new IOException("Invalid marker visibility tail");
        int count = input.readInt();
        if (count < 0 || count > maximum) throw new IOException("Invalid hidden marker count");
        for (int index = 0; index < count; index++) hidden.add(input.readUTF());
    }
}

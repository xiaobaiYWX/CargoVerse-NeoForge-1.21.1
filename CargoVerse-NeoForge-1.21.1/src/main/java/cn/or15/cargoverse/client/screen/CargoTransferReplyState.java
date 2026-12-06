package cn.or15.cargoverse.client.screen;

import java.util.LinkedHashSet;
import java.util.UUID;

/** Bounded tombstones prevent delayed previews/results from reopening a dismissed confirmation. */
public final class CargoTransferReplyState {
    private final LinkedHashSet<UUID> dismissed = new LinkedHashSet<>();

    public void dismiss(UUID token) {
        dismissed.add(token);
        while (dismissed.size() > 256) dismissed.removeFirst();
    }

    public boolean mayOpen(UUID token, boolean preview) {
        return preview && !dismissed.contains(token);
    }

    public void clear() { dismissed.clear(); }
}

package cn.or15.cargoverse.trade;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** Read-only test observation adapter; production exposes no test-token lookup API. */
final class CargoTransferTestAccess {
    static UUID pendingToken(ServerPlayer player) {
        try {
            synchronized (read(CargoTransferOrderService.class, null, "SESSION_LOCK")) {
                var states=(Map<?,?>)read(CargoTransferOrderService.class,null,"STATES");
                var state=states.get(player.getServer());
                if (state==null) return null;
                var sessions=(Map<?,?>)read(state.getClass(),state,"sessions");
                var session=sessions.get(player.getUUID());
                return session==null || read(session.getClass(),session,"player")!=player
                    ? null : (UUID)read(session.getClass(),session,"token");
            }
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Confirmation observation adapter no longer matches the runtime ledger",failure);
        }
    }
    private static Object read(Class<?> type,Object owner,String name) throws ReflectiveOperationException {
        Field field=type.getDeclaredField(name);field.setAccessible(true);return field.get(owner);
    }
    private CargoTransferTestAccess() {}
}

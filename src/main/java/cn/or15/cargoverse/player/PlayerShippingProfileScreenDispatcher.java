package cn.or15.cargoverse.player;

/**
 * Common-side bridge for the player shipping profile item.
 *
 * <p>The client binds the actual screen opener during client bootstrap. A
 * dedicated server keeps the no-op implementation and never loads client
 * screen classes.</p>
 */
public final class PlayerShippingProfileScreenDispatcher {
    private static volatile java.util.function.Consumer<
        PlayerShippingProfileViewData> opener = profile -> {};

    public static void bind(java.util.function.Consumer<
        PlayerShippingProfileViewData> clientOpener) {
        opener = clientOpener == null ? profile -> {} : clientOpener;
    }

    public static void open(PlayerShippingProfileViewData profile) {
        opener.accept(profile);
    }

    private PlayerShippingProfileScreenDispatcher() {
    }
}

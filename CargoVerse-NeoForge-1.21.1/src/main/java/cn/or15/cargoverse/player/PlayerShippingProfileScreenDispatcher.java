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
    private static volatile java.util.function.Consumer<
        PlayerShippingProfileViewData> refresher = profile -> {};

    public static void bind(java.util.function.Consumer<
                                PlayerShippingProfileViewData> clientOpener,
                            java.util.function.Consumer<
                                PlayerShippingProfileViewData> clientRefresher) {
        opener = clientOpener == null ? profile -> {} : clientOpener;
        refresher = clientRefresher == null ? opener : clientRefresher;
    }

    public static void open(PlayerShippingProfileViewData profile) {
        opener.accept(profile);
    }

    public static void refresh(PlayerShippingProfileViewData profile) {
        refresher.accept(profile);
    }

    private PlayerShippingProfileScreenDispatcher() {
    }
}

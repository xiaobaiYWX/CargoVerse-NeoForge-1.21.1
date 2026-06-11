package cn.or15.vstrade.vs;

import org.valkyrienskies.mod.api.VsApi;
import org.valkyrienskies.mod.common.ValkyrienSkiesMod;

public final class VsApiLocator {

    private static final VsApi API = ValkyrienSkiesMod.getApi();

    private VsApiLocator() {}

    public static VsApi getOrThrow() {
        return API;
    }
}

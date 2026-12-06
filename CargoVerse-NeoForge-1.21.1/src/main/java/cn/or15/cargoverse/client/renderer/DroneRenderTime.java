package cn.or15.cargoverse.client.renderer;

final class DroneRenderTime {
    static double atFrame(long gameTick, float partialTick) {
        // Promote before adding so long-running worlds retain the frame fraction.
        return (double) gameTick + partialTick;
    }

    private DroneRenderTime() {}
}

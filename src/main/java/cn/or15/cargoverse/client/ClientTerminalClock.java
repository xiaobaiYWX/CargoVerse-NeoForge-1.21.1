package cn.or15.cargoverse.client;

import net.minecraft.Util;

public final class ClientTerminalClock {
    private long syncedAtMillis;

    public ClientTerminalClock() {
        sync();
    }

    public void sync() {
        this.syncedAtMillis = Util.getMillis();
    }

    public long elapsedTicks() {
        return Math.max(0L, (Util.getMillis() - this.syncedAtMillis) / 50L);
    }

    public long remainingTicks(long syncedRemainingTicks) {
        return Math.max(0L, syncedRemainingTicks - elapsedTicks());
    }

    public static String formatTicks(long ticks) {
        long totalSeconds = Math.max(0L, ticks) / 20L;
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes, seconds);
    }
}

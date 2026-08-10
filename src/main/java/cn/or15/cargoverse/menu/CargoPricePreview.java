package cn.or15.cargoverse.menu;

import net.minecraft.network.FriendlyByteBuf;

public record CargoPricePreview(
    String currencyId,
    int currentPrice,
    int marketPrice,
    int deltaPercent,
    double integrityRatio,
    boolean available,
    String invalidReason
) {
    public static final CargoPricePreview EMPTY = new CargoPricePreview("", 0, 0, 0, -1.0D, false, "");

    public CargoPricePreview {
        currencyId = currencyId == null ? "" : currencyId.trim();
        currentPrice = Math.max(0, currentPrice);
        marketPrice = Math.max(0, marketPrice);
        integrityRatio = integrityRatio < 0.0D ? -1.0D : Math.min(1.0D, integrityRatio);
        invalidReason = invalidReason == null ? "" : invalidReason.trim();
    }

    public boolean invalid() {
        return !this.invalidReason.isBlank();
    }

    public static void write(FriendlyByteBuf buf, CargoPricePreview preview) {
        CargoPricePreview safe = preview == null ? EMPTY : preview;
        buf.writeUtf(safe.currencyId(), 128);
        buf.writeVarInt(safe.currentPrice());
        buf.writeVarInt(safe.marketPrice());
        buf.writeVarInt(safe.deltaPercent());
        buf.writeDouble(safe.integrityRatio());
        buf.writeBoolean(safe.available());
        buf.writeUtf(safe.invalidReason(), 128);
    }

    public static CargoPricePreview read(FriendlyByteBuf buf) {
        return new CargoPricePreview(
            buf.readUtf(128),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readDouble(),
            buf.readBoolean(),
            buf.readUtf(128)
        );
    }
}

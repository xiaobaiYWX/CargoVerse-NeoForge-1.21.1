package cn.or15.cargoverse.playertrade.item;

/** One exact variant's independently enabled sale/purchase prices; storage limits are physical. */
public record ItemTradeOffer(int purchasePrice, int salePrice, boolean purchasesEnabled, boolean salesEnabled) {
    public static final ItemTradeOffer DISABLED = new ItemTradeOffer(0, 0, false, false);
    public ItemTradeOffer {
        if (purchasePrice < 0 || salePrice < 0) throw new IllegalArgumentException("Negative item offer price");
    }
    public int sellable(int stock) {
        if (stock < 0) throw new IllegalArgumentException("Negative item stock");
        return salesEnabled ? stock : 0;
    }
    public int purchasable(int stock, int freeSpace) {
        if (stock < 0 || freeSpace < 0) throw new IllegalArgumentException("Invalid warehouse quantities");
        return purchasesEnabled ? freeSpace : 0;
    }
}

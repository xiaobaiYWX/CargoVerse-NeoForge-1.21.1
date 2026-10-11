package cn.or15.cargoverse.playertrade;

/** Shared pagination rules for the warehouse state, surface UI and settings. */
public final class PlayerWarehousePaging {
    public static final int ROWS_PER_PAGE = 4;

    public static int pageCount(int rowCount) {
        return Math.max(1, (Math.max(0, rowCount) + ROWS_PER_PAGE - 1)
            / ROWS_PER_PAGE);
    }

    public static int clampPage(int page, int rowCount) {
        return Math.min(Math.max(0, page), pageCount(rowCount) - 1);
    }

    private PlayerWarehousePaging() {}
}

package cn.or15.cargoverse.client.trademap;

/** Pair of immutable base images prepared during a client resource reload. */
record TradeMapFillMaterialSet(TradeMapFillMaterial explored,
                               TradeMapFillMaterialPyramid unexplored) {
}

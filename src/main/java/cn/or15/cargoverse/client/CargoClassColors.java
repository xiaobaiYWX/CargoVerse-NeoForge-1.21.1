package cn.or15.cargoverse.client;

import cn.or15.cargoverse.trade.CargoClass;

/** Readable on dark tooltip backgrounds; one stable color per transport category. */
public final class CargoClassColors {
    private CargoClassColors() {}

    public static int color(CargoClass type) {
        return switch (type) {
            case SOLID -> 0xE7C078;
            case LIQUID -> 0x76BFEA;
            case GAS -> 0x7FD9B2;
            case LIVING -> 0x95D16B;
            case BULK -> 0xB7A18A;
            case POWDER -> 0x7FD9B2;
            case NONE -> 0xAAAAAA;
            case AGRICULTURE -> 0x95D16B;
            case RAW_RESOURCE -> 0xB7A18A;
            case PROCESSED_RESOURCE -> 0xC8CAD5;
            case CONSTRUCTION_MATERIAL -> 0xE7C078;
            case FOOD -> 0xF4A970;
            case ENERGY_FUEL -> 0xF3D34A;
            case CHEMICAL_MATERIAL -> 0x7FD9B2;
            case MECHANICAL_PARTS -> 0x94ABC0;
            case MACHINERY -> 0xDA9D57;
            case ELECTRONICS -> 0xEF7979;
            case VEHICLE -> 0x76BFEA;
            case LOGISTICS_EQUIPMENT -> 0x6DCAC5;
            case TOOLS_EQUIPMENT -> 0xBA9EE8;
            case GENERAL_SUPPLIES -> 0xD5CDB6;
        };
    }
}

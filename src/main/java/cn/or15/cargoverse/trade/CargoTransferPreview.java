package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.UUID;

/** Read-only transaction projection sent to the cargo confirmation screen. */
record CargoTransferPreview(CargoTransferOrderPacket.Operation operation,
                            String cargoGood, String cargoName,
                            int transferredUnits, double unitMass,
                            long containerCurrent, long containerMaximum,
                            long containerDelta, long walletCurrent,
                            long walletDelta, String currencyId,
                            String currencyName,
                            CargoTransferOrderPacket.Metric thirdMetric,
                            double thirdCurrent, double thirdDelta,
                            double thirdMaximum,
                            double marketModifier, double signedModifier,
                            double integrityRatio, int licenseCurrent,
                            int licenseDelta, int licenseMaximum,
                            double tradePointContribution,
                            boolean confirmable, Component status,
                            long dataRevision) {
    CargoTransferPreview withStatus(Component value) {
        return copy(confirmable, value);
    }

    CargoTransferPreview unavailable(Component value) {
        return copy(false, value);
    }

    private CargoTransferPreview copy(boolean canConfirm, Component message) {
        return new CargoTransferPreview(operation, cargoGood, cargoName,
            transferredUnits, unitMass, containerCurrent, containerMaximum,
            containerDelta, walletCurrent, walletDelta, currencyId,
            currencyName, thirdMetric, thirdCurrent, thirdDelta,
            thirdMaximum, marketModifier, signedModifier, integrityRatio,
            licenseCurrent, licenseDelta, licenseMaximum,
            tradePointContribution, canConfirm, message, dataRevision);
    }

    String fingerprint() {
        return operation + "|" + cargoGood + "|" + transferredUnits + "|"
            + Double.doubleToLongBits(unitMass) + "|" + containerCurrent + "|"
            + containerMaximum + "|" + containerDelta + "|" + walletCurrent
            + "|" + walletDelta + "|" + currencyId + "|" + thirdMetric + "|"
            + Double.doubleToLongBits(thirdCurrent) + "|"
            + Double.doubleToLongBits(thirdDelta) + "|"
            + Double.doubleToLongBits(thirdMaximum) + "|"
            + Double.doubleToLongBits(marketModifier) + "|"
            + Double.doubleToLongBits(signedModifier) + "|"
            + Double.doubleToLongBits(integrityRatio) + "|" + licenseCurrent
            + "|" + licenseDelta + "|" + licenseMaximum
            + "|" + Double.doubleToLongBits(tradePointContribution) + "|"
            + confirmable + "|" + dataRevision;
    }

    CargoTransferOrderPacket packet(BlockPos terminalPos, UUID token,
                                    CargoTransferOrderPacket.Phase phase) {
        return new CargoTransferOrderPacket(terminalPos, token, operation,
            phase, cargoGood, cargoName, transferredUnits,
            unitMass * transferredUnits, containerCurrent, containerMaximum,
            containerDelta, walletCurrent, walletDelta, currencyName,
            thirdMetric, thirdCurrent, thirdDelta, thirdMaximum,
            marketModifier, signedModifier, integrityRatio, licenseCurrent,
            licenseDelta, licenseMaximum,
            tradePointContribution, confirmable, status);
    }
}

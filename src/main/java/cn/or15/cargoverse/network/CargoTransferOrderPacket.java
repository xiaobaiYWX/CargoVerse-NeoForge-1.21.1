package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/** Player-private cargo transfer preview or committed result. */
public record CargoTransferOrderPacket(
    BlockPos terminalPos, UUID token, Operation operation, Phase phase,
    String cargoGood, String cargoName, int transferredUnits, double mass,
    long containerCurrent, long containerMaximum, long containerDelta,
    long walletCurrent, long walletDelta, String currencyName,
    Metric thirdMetric, double thirdCurrent, double thirdDelta,
    double thirdMaximum,
    double marketModifier, double signedModifier,
    int licenseCurrent, int licenseDelta, int licenseMaximum,
    double tradePointContribution,
    boolean confirmable, Component status, int operationStep,
    ManufacturerExperience manufacturerExperience
) implements CustomPacketPayload {
    public CargoTransferOrderPacket(
    BlockPos terminalPos, UUID token, Operation operation, Phase phase,
    String cargoGood, String cargoName, int transferredUnits, double mass,
    long containerCurrent, long containerMaximum, long containerDelta,
    long walletCurrent, long walletDelta, String currencyName,
    Metric thirdMetric, double thirdCurrent, double thirdDelta,
    double thirdMaximum,
    double marketModifier, double signedModifier,
    int licenseCurrent, int licenseDelta, int licenseMaximum,
    double tradePointContribution,
    boolean confirmable, Component status
) {
        this(terminalPos, token, operation, phase, cargoGood, cargoName, transferredUnits, mass, containerCurrent, containerMaximum, containerDelta, walletCurrent, walletDelta, currencyName, thirdMetric, thirdCurrent, thirdDelta, thirdMaximum, marketModifier, signedModifier, licenseCurrent, licenseDelta, licenseMaximum, tradePointContribution, confirmable, status, cn.or15.cargoverse.cargo.content.CargoSelectors.kind(cargoGood).measure().transferStep(), ManufacturerExperience.NONE);
    }
    public CargoTransferOrderPacket withOperationStep(int step) {
        return new CargoTransferOrderPacket(terminalPos, token, operation, phase, cargoGood, cargoName,
            transferredUnits, mass, containerCurrent, containerMaximum, containerDelta, walletCurrent, walletDelta,
            currencyName, thirdMetric, thirdCurrent, thirdDelta, thirdMaximum, marketModifier, signedModifier,
            licenseCurrent, licenseDelta, licenseMaximum, tradePointContribution, confirmable, status,
            step, manufacturerExperience);
    }
    private static final int MAX_TEXT = 256;
    private static final int MAX_COMPONENT_JSON = 4096;

    public static final Type<CargoTransferOrderPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "cargo_transfer_order"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        CargoTransferOrderPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            CargoTransferOrderPacket::decode);

    public CargoTransferOrderPacket {
        if(operationStep<=0) throw new IllegalArgumentException("Invalid cargo operation step");
        terminalPos = terminalPos == null ? BlockPos.ZERO
            : terminalPos.immutable();
        token = token == null ? new UUID(0L, 0L) : token;
        operation = operation == null ? Operation.LOAD : operation;
        phase = phase == null ? Phase.PREVIEW : phase;
        cargoGood = safe(cargoGood);
        cargoName = safe(cargoName);
        transferredUnits = Math.max(0, transferredUnits);
        mass = finite(mass);
        containerCurrent = Math.max(0L, containerCurrent);
        containerMaximum = Math.max(0L, containerMaximum);
        walletCurrent = Math.max(0L, walletCurrent);
        currencyName = safe(currencyName);
        thirdMetric = thirdMetric == null ? Metric.STOCK : thirdMetric;
        thirdCurrent = finite(thirdCurrent);
        thirdMaximum = finite(thirdMaximum);
        marketModifier = finite(marketModifier);
        signedModifier = finite(signedModifier);
        licenseCurrent = Math.max(0, licenseCurrent);
        licenseDelta = Math.max(0, licenseDelta);
        licenseMaximum = Math.max(0, licenseMaximum);
        tradePointContribution = finite(tradePointContribution);
        status = status == null ? Component.empty() : status;
        manufacturerExperience = operation == Operation.SUPPLY && manufacturerExperience != null
            ? manufacturerExperience : ManufacturerExperience.NONE;
    }

    @Override
    public Type<CargoTransferOrderPacket> type() {
        return TYPE;
    }

    private static void encode(CargoTransferOrderPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.terminalPos);
        buffer.writeUUID(packet.token);
        buffer.writeEnum(packet.operation);
        buffer.writeEnum(packet.phase);
        buffer.writeUtf(packet.cargoGood, MAX_TEXT);
        buffer.writeUtf(packet.cargoName, MAX_TEXT);
        buffer.writeVarInt(packet.transferredUnits);
        buffer.writeDouble(packet.mass);
        buffer.writeVarLong(packet.containerCurrent);
        buffer.writeVarLong(packet.containerMaximum);
        buffer.writeLong(packet.containerDelta);
        buffer.writeVarLong(packet.walletCurrent);
        buffer.writeLong(packet.walletDelta);
        buffer.writeUtf(packet.currencyName, MAX_TEXT);
        buffer.writeEnum(packet.thirdMetric);
        buffer.writeDouble(packet.thirdCurrent);
        buffer.writeDouble(packet.thirdDelta);
        buffer.writeDouble(packet.thirdMaximum);
        buffer.writeDouble(packet.marketModifier);
        buffer.writeDouble(packet.signedModifier);
        buffer.writeVarInt(packet.licenseCurrent);
        buffer.writeVarInt(packet.licenseDelta);
        buffer.writeVarInt(packet.licenseMaximum);
        buffer.writeDouble(packet.tradePointContribution);
        buffer.writeBoolean(packet.confirmable);
        writeComponent(buffer, packet.status);
        buffer.writeVarInt(packet.operationStep);
        if (packet.operation == Operation.SUPPLY) packet.manufacturerExperience.write(buffer);
    }

    private static CargoTransferOrderPacket decode(FriendlyByteBuf buffer) {
        BlockPos pos = buffer.readBlockPos();
        UUID token = buffer.readUUID();
        Operation operation = buffer.readEnum(Operation.class);
        return new CargoTransferOrderPacket(pos, token, operation, buffer.readEnum(Phase.class), buffer.readUtf(MAX_TEXT),
            buffer.readUtf(MAX_TEXT), buffer.readVarInt(), buffer.readDouble(),
            buffer.readVarLong(), buffer.readVarLong(), buffer.readLong(),
            buffer.readVarLong(), buffer.readLong(), buffer.readUtf(MAX_TEXT),
            buffer.readEnum(Metric.class), buffer.readDouble(),
            buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
            buffer.readDouble(), buffer.readVarInt(),
            buffer.readVarInt(), buffer.readVarInt(), buffer.readDouble(),
            buffer.readBoolean(), readComponent(buffer), buffer.readVarInt(),
            operation == Operation.SUPPLY ? ManufacturerExperience.read(buffer) : ManufacturerExperience.NONE);
    }

    private static void writeComponent(FriendlyByteBuf buffer,
                                       Component component) {
        String json = ComponentSerialization.CODEC.encodeStart(JsonOps.INSTANCE,
            component).getOrThrow().toString();
        buffer.writeUtf(json, MAX_COMPONENT_JSON);
    }

    private static Component readComponent(FriendlyByteBuf buffer) {
        return ComponentSerialization.CODEC.parse(JsonOps.INSTANCE,
            JsonParser.parseString(buffer.readUtf(MAX_COMPONENT_JSON)))
            .getOrThrow();
    }

    private static String safe(String value) {
        String result = value == null ? "" : value;
        return result.length() <= MAX_TEXT ? result
            : result.substring(0, MAX_TEXT);
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }

    public static void handle(CargoTransferOrderPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() ->
            ClientPacketDispatcher.openCargoTransferOrder(packet));
    }

    public record ManufacturerExperience(String code, double current, double gain, double nextLevel) {
        public static final ManufacturerExperience NONE = new ManufacturerExperience("", 0, 0, 0);

        public ManufacturerExperience {
            code = safe(code);
            if (code.length() > 8) throw new IllegalArgumentException("Invalid manufacturer code");
            current = finite(current);
            gain = finite(gain);
            nextLevel = finite(nextLevel);
        }

        public boolean available() { return !code.isEmpty(); }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUtf(code, 8);
            if (!available()) return;
            buffer.writeDouble(current).writeDouble(gain).writeDouble(nextLevel);
        }

        private static ManufacturerExperience read(FriendlyByteBuf buffer) {
            String code = buffer.readUtf(8);
            return code.isEmpty() ? NONE : new ManufacturerExperience(code, buffer.readDouble(),
                buffer.readDouble(), buffer.readDouble());
        }
    }

    public enum Operation { LOAD, UNLOAD, SUPPLY }
    public enum Phase { PREVIEW, RESULT, FAILURE }
    public enum Metric {
        STOCK,
        UNLIMITED_STOCK,
        REPUTATION,
        TRADE_POINT_CONTRIBUTION,
        PLAYER_STOCK,
        SUPPLY_REMAINING,
        ACQUISITION_REMAINING
    }

    public static CargoTransferOrderPacket unavailable(BlockPos pos, UUID token,
        Operation operation, Component reason) {
        return new CargoTransferOrderPacket(pos, token, operation, Phase.FAILURE,
            "", "---", 0, 0, 0, 0, 0, 0, 0, "VB", Metric.STOCK,
            0, 0, 0, 0, 0, 0, 0, 0, 0, false, reason);
    }
}

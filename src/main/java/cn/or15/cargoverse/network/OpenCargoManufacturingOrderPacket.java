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

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Immutable player-specific manufacturing preview. */
public record OpenCargoManufacturingOrderPacket(
    BlockPos platformPos, UUID token, String containerName,
    int price, String currencyName, boolean confirmable, Component status,
    List<RequirementLine> requirements, List<SelectedItemLine> selectedItems
) implements CustomPacketPayload {
    private static final int MAX_TEXT = 256;
    private static final int MAX_COMPONENT_JSON = 4096;
    private static final int MAX_REQUIREMENT_LINES = 8;
    private static final int MAX_SELECTED_ITEM_LINES = 36;
    public static final Type<OpenCargoManufacturingOrderPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_cargo_manufacturing_order"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenCargoManufacturingOrderPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            OpenCargoManufacturingOrderPacket::decode);

    public OpenCargoManufacturingOrderPacket {
        platformPos = platformPos == null ? BlockPos.ZERO : platformPos.immutable();
        token = token == null ? new UUID(0L, 0L) : token;
        containerName = safe(containerName);
        currencyName = safe(currencyName);
        price = Math.max(0, price);
        status = status == null ? Component.empty() : status;
        requirements = List.copyOf(requirements == null ? List.of() : requirements);
        selectedItems = List.copyOf(selectedItems == null ? List.of() : selectedItems);
        if (requirements.size() > MAX_REQUIREMENT_LINES
            || selectedItems.size() > MAX_SELECTED_ITEM_LINES) {
            throw new IllegalArgumentException("Too many manufacturing preview lines");
        }
    }

    @Override public Type<OpenCargoManufacturingOrderPacket> type() { return TYPE; }

    private static void encode(OpenCargoManufacturingOrderPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.platformPos);
        buffer.writeUUID(packet.token);
        buffer.writeUtf(packet.containerName, MAX_TEXT);
        buffer.writeVarInt(packet.price);
        buffer.writeUtf(packet.currencyName, MAX_TEXT);
        buffer.writeBoolean(packet.confirmable);
        writeComponent(buffer, packet.status);
        buffer.writeVarInt(packet.requirements.size());
        for (RequirementLine line : packet.requirements) line.encode(buffer);
        buffer.writeVarInt(packet.selectedItems.size());
        for (SelectedItemLine line : packet.selectedItems) line.encode(buffer);
    }

    private static OpenCargoManufacturingOrderPacket decode(FriendlyByteBuf buffer) {
        BlockPos pos = buffer.readBlockPos();
        UUID token = buffer.readUUID();
        String name = buffer.readUtf(MAX_TEXT);
        int price = buffer.readVarInt();
        String currency = buffer.readUtf(MAX_TEXT);
        boolean confirmable = buffer.readBoolean();
        Component status = readComponent(buffer);
        int requirementCount = boundedCount(buffer, MAX_REQUIREMENT_LINES);
        List<RequirementLine> requirements = new ArrayList<>(requirementCount);
        for (int i = 0; i < requirementCount; i++) requirements.add(RequirementLine.decode(buffer));
        int selectedCount = boundedCount(buffer, MAX_SELECTED_ITEM_LINES);
        List<SelectedItemLine> selected = new ArrayList<>(selectedCount);
        for (int i = 0; i < selectedCount; i++) selected.add(SelectedItemLine.decode(buffer));
        return new OpenCargoManufacturingOrderPacket(pos, token, name, price,
            currency, confirmable, status, requirements, selected);
    }

    private static int boundedCount(FriendlyByteBuf buffer, int maximum) {
        int count = buffer.readVarInt();
        if (count < 0 || count > maximum) {
            throw new IllegalArgumentException("Invalid manufacturing preview line count " + count);
        }
        return count;
    }

    private static void writeComponent(FriendlyByteBuf buffer, Component value) {
        String json = ComponentSerialization.CODEC.encodeStart(JsonOps.INSTANCE,
            value).getOrThrow().toString();
        buffer.writeUtf(json, MAX_COMPONENT_JSON);
    }

    private static Component readComponent(FriendlyByteBuf buffer) {
        return ComponentSerialization.CODEC.parse(JsonOps.INSTANCE,
            JsonParser.parseString(buffer.readUtf(MAX_COMPONENT_JSON))).getOrThrow();
    }

    private static String safe(String value) {
        String result = value == null ? "" : value;
        return result.length() <= MAX_TEXT ? result : result.substring(0, MAX_TEXT);
    }

    public static void handle(OpenCargoManufacturingOrderPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.openCargoManufacturingOrder(packet));
    }

    public record RequirementLine(String itemId, String label, int required,
                                  int allocated, int missing) {
        public RequirementLine {
            itemId = safe(itemId);
            label = safe(label);
            required = Math.max(0, required);
            allocated = Math.max(0, allocated);
            missing = Math.max(0, missing);
        }

        private void encode(FriendlyByteBuf buffer) {
            buffer.writeUtf(itemId, MAX_TEXT);
            buffer.writeUtf(label, MAX_TEXT);
            buffer.writeVarInt(required);
            buffer.writeVarInt(allocated);
            buffer.writeVarInt(missing);
        }

        private static RequirementLine decode(FriendlyByteBuf buffer) {
            return new RequirementLine(buffer.readUtf(MAX_TEXT), buffer.readUtf(MAX_TEXT),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
        }
    }

    public record SelectedItemLine(String itemId, String label, int count) {
        public SelectedItemLine {
            itemId = safe(itemId);
            label = safe(label);
            count = Math.max(0, count);
        }

        private void encode(FriendlyByteBuf buffer) {
            buffer.writeUtf(itemId, MAX_TEXT);
            buffer.writeUtf(label, MAX_TEXT);
            buffer.writeVarInt(count);
        }

        private static SelectedItemLine decode(FriendlyByteBuf buffer) {
            return new SelectedItemLine(buffer.readUtf(MAX_TEXT), buffer.readUtf(MAX_TEXT),
                buffer.readVarInt());
        }
    }
}

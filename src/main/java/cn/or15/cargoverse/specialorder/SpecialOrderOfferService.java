package cn.or15.cargoverse.specialorder;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.locator.CargoLocatorSavedData;
import cn.or15.cargoverse.locator.CargoLocatorId;
import cn.or15.cargoverse.locator.CargoLocatorService;
import cn.or15.cargoverse.blockentity.CargoLocatorBlockEntity;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.trade.TradePointEconomySavedData;
import cn.or15.cargoverse.trade.TradePointDefinition;
import cn.or15.cargoverse.trade.TradePointRegistration;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** Generates deterministic daily offers by querying persisted trade-point instances only. */
public final class SpecialOrderOfferService {
    public static final int MAX_DAILY_OFFERS = 5;

    private SpecialOrderOfferService() {
    }

    public static List<SpecialOrderOffer> offers(ServerLevel level,
                                                 String sourceTradePointId,
                                                 UUID playerId) {
        return offers(level, sourceTradePointId, List.of());
    }

    /** Daily board shared by every player at one actual trade-point instance. */
    public static List<SpecialOrderOffer> offers(ServerLevel level,
                                                 String sourceTradePointId,
                                                 List<String> checkpointIds) {
        if (level == null || !TradePointRegistrationService.isActive(level,
            sourceTradePointId)) return List.of();
        var definitions = CargoDataReloadListener.INSTANCE.snapshot();
        TradePointEconomySavedData economy = TradePointEconomySavedData.get(level);
        TradePointRegistration sourceRegistration = economy == null ? null
            : economy.registrationFor(sourceTradePointId);
        ResourceLocation sourceDefinitionId = sourceRegistration == null ? null
            : ResourceLocation.tryParse(sourceRegistration.definitionId());
        TradePointDefinition sourceDefinition = sourceDefinitionId == null ? null
            : definitions.tradePoints().get(sourceDefinitionId);
        TradePointDefinition.SpecialOrdersModule board = sourceDefinition == null
            ? null : sourceDefinition.specialOrders();
        if (board == null) return List.of();
        int prosperityLevel = economy.getOrCreate(sourceTradePointId,
            level.getGameTime(), sourceDefinition).prosperityLevel();
        String dimension = level.dimension().location().toString();
        BlockPos sourceCheckpoint = sourceCheckpoint(level, dimension,
            sourceTradePointId, checkpointIds);
        if (sourceCheckpoint == null) return List.of();

        long day = Math.floorDiv(level.getGameTime(), 24_000L);
        long seed = 31L * sourceTradePointId.hashCode() + day;
        Random random = new Random(seed);
        List<TradePointDefinition.SpecialOrderCandidate> pool =
            new ArrayList<>(board.orders().stream()
                .filter(order -> order.availableAt(prosperityLevel)).toList());
        List<SpecialOrderOffer> result = new ArrayList<>();
        int limit = Math.min(MAX_DAILY_OFFERS, board.offerSlots());
        SpecialOrderSavedData orderData = SpecialOrderSavedData.get(level);
        while (!pool.isEmpty() && result.size() < limit) {
            TradePointDefinition.SpecialOrderCandidate selected = draw(pool,
                random);
            pool.remove(selected);
            SpecialOrderDefinition definition = definitions.specialOrders()
                .get(selected.order());
            Destination destination = definition == null ? null
                : selectDestination(level, sourceTradePointId,
                    sourceCheckpoint, definition, random);
            if (destination == null) continue;
            double distance = horizontalDistance(sourceCheckpoint,
                destination.checkpoint());
            String key = sourceTradePointId + '|' + day
                + '|' + definition.id() + '|'
                + destination.tradePointId();
            UUID offerId = UUID.nameUUIDFromBytes(
                key.getBytes(StandardCharsets.UTF_8));
            if (orderData.get(offerId) != null || orderData.isConsumed(offerId)) {
                continue;
            }
            double difficulty = definition.difficultyScore(distance);
            SpecialOrderDefinition.ResolvedRewards rewards = definition.rewards()
                .resolve(difficulty);
            result.add(new SpecialOrderOffer(offerId, definition.id(),
                sourceTradePointId, sourceCheckpoint,
                destination.tradePointId(), destination.definitionId(),
                destination.checkpoint(), distance, difficulty,
                definition.timeLimitTicks(distance),
                rewards.voidBytes(), rewards.licenseExperience(),
                rewards.manufacturerReputation(), rewards.items(),
                definition.constraints(),
                definition.shipment()));
        }
        return List.copyOf(result);
    }

    private static BlockPos sourceCheckpoint(ServerLevel level,
                                             String dimension,
                                             String tradePointId,
                                             List<String> checkpointIds) {
        if (checkpointIds != null && !checkpointIds.isEmpty()) {
            return checkpointIds.stream().flatMap(value ->
                    CargoLocatorId.parse(value).stream())
                .filter(id -> id.type() == CargoLocatorType.SPECIAL_ORDER)
                .filter(id -> id.dimension().equals(level.dimension().location()))
                .map(CargoLocatorId::pos)
                .filter(pos -> level.getBlockEntity(pos)
                    instanceof CargoLocatorBlockEntity point
                    && point.locatorType() == CargoLocatorType.SPECIAL_ORDER)
                .findFirst().orElse(null);
        }
        return checkpoint(level, dimension, tradePointId);
    }

    private static Destination selectDestination(ServerLevel level,
                                                  String sourceTradePointId,
                                                  BlockPos source,
                                                  SpecialOrderDefinition order,
                                                  Random random) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return null;
        String dimension = level.dimension().location().toString();
        List<Destination> candidates = new ArrayList<>();
        for (Map.Entry<String, TradePointRegistration> row
            : data.registrations().entrySet()) {
            if (row.getKey().equals(sourceTradePointId)) continue;
            TradePointRegistration registration = row.getValue();
            if (!dimension.equals(registration.dimensionId())) continue;
            ResourceLocation definitionId = ResourceLocation.tryParse(
                registration.definitionId());
            BlockPos checkpoint = deliveryCheckpoint(level, dimension, row.getKey());
            if (checkpoint == null) continue;
            double distance = horizontalDistance(source, checkpoint);
            if (order.destination().accepts(definitionId, distance)) {
                candidates.add(new Destination(row.getKey(), definitionId,
                    checkpoint));
            }
        }
        candidates.sort(Comparator.comparing(Destination::tradePointId));
        return candidates.isEmpty() ? null
            : candidates.get(random.nextInt(candidates.size()));
    }

    private static BlockPos deliveryCheckpoint(ServerLevel level,
                                                String dimension,
                                                String tradePointId) {
        List<SpecialOrderEndpointSavedData.Entry> endpoints =
            SpecialOrderEndpointSavedData.get(level)
            .forTradePoint(tradePointId, SpecialOrderEndpointType.DELIVERY)
            .stream().filter(entry -> dimension.equals(entry.dimensionId())).toList();
        for (SpecialOrderEndpointSavedData.Entry endpoint : endpoints) {
            BlockPos explicit = CargoLocatorService.parseBindings(
                    endpoint.checkpointBindings(), CargoLocatorType.SPECIAL_ORDER).stream()
                .flatMap(value -> CargoLocatorId.parse(value).stream())
                .filter(value -> value.dimension().equals(level.dimension().location()))
                .map(CargoLocatorId::pos).findFirst().orElse(null);
            if (explicit != null) return explicit;
        }
        return endpoints.isEmpty() ? null : checkpoint(level, dimension, tradePointId);
    }

    private static BlockPos checkpoint(ServerLevel level, String dimension,
                                       String tradePointId) {
        return CargoLocatorSavedData.get(level).entriesFor(
                CargoLocatorType.SPECIAL_ORDER, dimension, tradePointId)
            .stream().map(CargoLocatorSavedData.Entry::pos).findFirst()
            .orElse(null);
    }

    private static TradePointDefinition.SpecialOrderCandidate draw(
        List<TradePointDefinition.SpecialOrderCandidate> entries,
        Random random) {
        long total = entries.stream().mapToLong(
            TradePointDefinition.SpecialOrderCandidate::weight).sum();
        long roll = Math.floorMod(random.nextLong(), total);
        for (TradePointDefinition.SpecialOrderCandidate entry : entries) {
            roll -= entry.weight();
            if (roll < 0L) return entry;
        }
        return entries.getLast();
    }

    static double horizontalDistance(BlockPos first, BlockPos second) {
        long dx = (long) first.getX() - second.getX();
        long dz = (long) first.getZ() - second.getZ();
        return Math.hypot((double) dx, (double) dz);
    }

    private record Destination(String tradePointId,
                               ResourceLocation definitionId,
                               BlockPos checkpoint) {
    }
}

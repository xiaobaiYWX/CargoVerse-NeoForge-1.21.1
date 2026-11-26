package cn.or15.cargoverse.trade;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Owns persisted trade-point registration and validates its terminal anchor. */
public final class TradePointRegistrationService {
    private TradePointRegistrationService() {}

    public static boolean register(ServerLevel level, String tradePointId,
                                   String definitionId, BlockPos pos) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        ResourceLocation parsedDefinition = ResourceLocation.tryParse(
            definitionId == null ? "" : definitionId.trim());
        if (data == null || parsedDefinition == null
            || !TradePointDefinitionReloadListener.INSTANCE
                .contains(parsedDefinition)) return false;
        String effectiveId = TradePointIds.effective(tradePointId);
        if (effectiveId.isBlank()) return false;
        TradePointDefinition definition = TradePointDefinitionReloadListener.INSTANCE
            .get(parsedDefinition.toString());
        data.registerTradePoint(effectiveId, new TradePointRegistration(
            parsedDefinition.toString(),
            level.dimension().location().toString(), pos,
            TradePointModuleSelector.select(effectiveId, definition)));
        return true;
    }

    public static boolean applyDefinition(ServerLevel level, String tradePointId,
                                          ResourceLocation definitionId, BlockPos pos) {
        var definitions = TradePointDefinitionReloadListener.INSTANCE;
        if (!definitions.contains(definitionId)) return false;
        var definition = definitions.get(definitionId.toString());
        TradePointState initial;
        try {
            initial = TradePointState.initial(tradePointId, level.getGameTime(), definition);
        } catch (IllegalArgumentException | IllegalStateException invalidCatalogue) {
            return false;
        }
        var data = TradePointEconomySavedData.get(level);
        var old = data.currentState(tradePointId);
        if (old != null) initial = initial.withLifetimeTotals(old);
        return data.replaceDefinition(tradePointId, new TradePointRegistration(
            definition.id().toString(), level.dimension().location().toString(), pos,
            TradePointModuleSelector.select(tradePointId, definition)), initial);
    }

    public static void unregister(ServerLevel level, String tradePointId, BlockPos pos) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        String effectiveId = TradePointIds.effective(tradePointId);
        if (data != null && !effectiveId.isBlank()) data.unregisterTradePoint(effectiveId,
            level.dimension().location().toString(), pos);
    }

    public static String registeredDefinitionId(ServerLevel level, String tradePointId) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        String effectiveId = TradePointIds.effective(tradePointId);
        return data == null || effectiveId.isBlank() || !isActive(level, effectiveId)
            ? "" : data.definitionIdFor(effectiveId);
    }

    public static TradePointModuleBinding moduleBinding(ServerLevel level, String tradePointId, String moduleId) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null || moduleId == null || !isActive(level, tradePointId)) return null;
        String effectiveId = TradePointIds.effective(tradePointId);
        TradePointRegistration registration = synchronizeModules(data, effectiveId);
        return registration == null ? null : registration.modules().get(moduleId);
    }

    /**
     * Applies module additions/removals from a reloaded definition while the
     * registration store preserves selections for modules that already exist.
     */
    private static TradePointRegistration synchronizeModules(
        TradePointEconomySavedData data, String tradePointId) {
        TradePointRegistration registration = data.registrationFor(tradePointId);
        if (registration == null) return null;
        ResourceLocation definitionId = ResourceLocation.tryParse(
            registration.definitionId());
        TradePointDefinition definition = definitionId == null ? null
            : TradePointDefinitionReloadListener.INSTANCE.get(
                definitionId.toString());
        if (definition == null) return registration;
        data.registerTradePoint(tradePointId, new TradePointRegistration(
            registration.definitionId(), registration.dimensionId(),
            registration.pos(), TradePointModuleSelector.select(
                tradePointId, definition)));
        return data.registrationFor(tradePointId);
    }

    public static boolean isActive(ServerLevel level, String tradePointId) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return false;
        String effectiveId = TradePointIds.effective(tradePointId);
        if (effectiveId.isBlank()) return false;
        TradePointRegistration registration = data.registrationFor(effectiveId);
        if (registration == null || registration.definitionId().isBlank()
            || !level.dimension().location().toString().equals(registration.dimensionId())) return false;
        BlockPos pos = registration.pos();
        if (pos == null || !level.isLoaded(pos)) return true;
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof TradePointRegistrationAnchor terminal
            && effectiveId.equals(terminal.effectiveTradePointId())) return true;
        data.unregisterTradePoint(effectiveId, registration.dimensionId(), pos);
        return false;
    }
}

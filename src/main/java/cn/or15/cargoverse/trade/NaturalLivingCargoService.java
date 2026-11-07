package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.entity.*;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.worldui.terminal.*;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Mob;

import java.util.*;

/**
 * Species quotations for virtual natural-station stock. Individuals exist only in cargo payloads.
 */
public final class NaturalLivingCargoService {
    private static final CargoMeasure MEASURE = CargoMeasure.ENTITIES;

    public record Selection(LivingCargoIdentity identity, int index, int count) {}

    public static Selection select(
            ServerLevel level, String point, CargoContainerInstance asset, int preferred) {
        var choices =
                TradePointDayProcessor.recoveredState(level, point)
                        .resourceCatalog()
                        .sales()
                        .stream()
                        .filter(
                                row ->
                                        CargoSelectors.kind(row.cargoGood().toString())
                                                == CargoKind.LIVING)
                        .map(
                                row ->
                                        new LivingCargoIdentity(
                                                CargoSelectors.entityId(
                                                        row.cargoGood().toString())))
                        .filter(
                                id ->
                                        asset == null
                                                || !asset.hasCargo()
                                                || id.equals(asset.load().identity()))
                        .sorted(Comparator.comparing(id -> id.key().toString()))
                        .toList();
        int index = choices.isEmpty() ? 0 : Math.floorMod(preferred, choices.size());
        return new Selection(choices.isEmpty() ? null : choices.get(index), index, choices.size());
    }

    public record Preview(
            CargoContainerInstance asset,
            LivingCargoIdentity identity,
            int amount,
            int current,
            int capacity,
            int stock,
            int stockCapacity,
            int price,
            double market,
            double signed,
            String reason) {
        public boolean allowed() {
            return reason == null;
        }

        public String key() {
            return identity == null ? "" : identity.key().toString();
        }

        public String name(ServerLevel level) {
            return identity == null
                    ? ""
                    : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                            .get(identity.entityType())
                            .getDescription()
                            .getString();
        }
    }

    public static Preview preview(
            ServerLevel level,
            ServerPlayer player,
            PlayerTradePointBlockEntity core,
            String point,
            CargoContainerInstance asset,
            LivingCargoIdentity id,
            boolean unloading,
            int requested,
            boolean management) {
        var data = CargoDataReloadListener.INSTANCE.get();
        var living =
                asset != null && asset.load().content() instanceof LivingCargoLoad l ? l : null;
        var properties = id == null ? null : data.entityProperties(id.entityType()).orElse(null);
        var chamber =
                living != null
                        ? living.chamber()
                        : asset == null
                                ? null
                                : data.livingChamber(
                                                ResourceLocation.parse(
                                                        asset.containerDefinitionId()))
                                        .orElse(null);
        int current = living == null ? 0 : living.amount();
        int capacity =
                asset == null || properties == null
                        ? 0
                        : asset.container().capacity()
                                / Math.max(
                                        1,
                                        living == null
                                                ? properties.spaceUnits()
                                                : living.spacePerEntity());
        var state = TradePointDayProcessor.recoveredState(level, point);
        String key = id == null ? "" : id.key().toString();
        var sale = state.resourceCatalog().sale(key).orElse(null);
        var buy = state.resourceCatalog().acquisition(key).orElse(null);
        int stock =
                sale == null
                        ? 0
                        : !sale.createInventory()
                                ? Integer.MAX_VALUE
                                : (int)
                                        Math.min(
                                                Integer.MAX_VALUE,
                                                TradePointInventoryService.outputUnits(
                                                        level, point, key));
        int amount =
                Math.min(
                        Math.max(0, requested),
                        unloading
                                ? Math.min(
                                        current,
                                        TradePointAcquisitionLimit.remainingNative(
                                                state, key, MEASURE))
                                : Math.min(stock, Math.max(0, capacity - current)));
        String reason = null;
        if (asset == null) reason = "not_found";
        else if (!LivingCargoService.handles(asset) || chamber == null || properties == null)
            reason = "incompatible_container";
        else if (!asset.isActive() || asset.isInvalid() || asset.load().isInvalid())
            reason = "invalid";
        else if (id == null) reason = unloading ? "empty" : "stock_empty";
        else if (asset.hasCargo() && !id.equals(asset.load().identity()))
            reason = "other_cargo_loaded";
        else if (requested < 1 || requested > 256) reason = "invalid_amount";
        else if (!TradePointRegistrationService.isActive(level, point)) reason = "unbound";
        else if (unloading ? buy == null : sale == null)
            reason = unloading ? "not_demanded" : "not_sold";
        else if (!unloading && !chamber.environment().equals(properties.environment()))
            reason = "living_environment";
        else if (amount <= 0)
            reason = unloading ? "daily_limit_exceeded" : stock == 0 ? "stock_empty" : "overload";
        else if (!unloading
                && living != null
                && (!living.transport().equals(properties.transport())
                        || living.spacePerEntity() != properties.spaceUnits()
                        || !cn.or15.cargoverse.cargo.transport.CargoTransportService.compatible(
                                asset,
                                data.container(
                                                ResourceLocation.parse(
                                                        asset.containerDefinitionId()))
                                        .orElseThrow(),
                                properties.transport().properties()))) reason = "transport_changed";
        if (reason == null && unloading)
            for (var individual : living.last(amount)) {
                var tag = individual.data();
                if (tag.contains("CustomName") || tag.hasUUID("Owner")) {
                    reason = "living_not_authorized";
                    break;
                }
            }
        if (reason == null && !unloading) {
            try {
                var sample = newIndividual(level, id);
                long used =
                        living == null
                                ? 0
                                : living.entities().stream()
                                        .mapToLong(LivingCargoEntity::storedSize)
                                        .sum();
                if (!chamber.accepts(sample, properties.environment()))
                    reason = "living_data_limit";
                else {
                    amount =
                            (int)
                                    Math.min(
                                            amount,
                                            Math.max(0, chamber.maxTotalBytes() - used)
                                                    / sample.storedSize());
                    if (amount == 0) reason = "living_data_limit";
                }
            } catch (IllegalArgumentException rejected) {
                reason = "living_unsupported";
            }
        }
        double market =
                unloading
                        ? TradePointPricingService.currentSellModifier(level, point, key)
                        : TradePointPricingService.currentBuyModifier(level, point, key);
        double signed =
                player == null
                        ? 1
                        : unloading
                                ? ManufacturerTradeService.signedSellModifier(
                                        level, point, player.getUUID())
                                : ManufacturerTradeService.signedBuyModifier(
                                        level, point, player.getUUID());
        int price = 0;
        try {
            price =
                    MEASURE.priceFor(
                            amount,
                            unloading
                                    ? buy == null ? 0 : buy.unitPrice()
                                    : sale == null ? 0 : sale.unitPrice(),
                            market,
                            signed);
        } catch (ArithmeticException e) {
            reason = "invalid_amount";
        }
        if (reason == null && player != null) {
            if (!asset.ownerId().equals(player.getUUID())) reason = "not_owner";
            else if (!PlayerShippingProfileSavedData.get(level).isRegistered(player.getUUID()))
                reason = "license_required";
            else if (unloading
                    ? !CurrencyService.canCredit(player, CurrencyService.DEFAULT_CURRENCY_ID, price)
                    : CurrencyService.availableValue(player, CurrencyService.DEFAULT_CURRENCY_ID)
                            < price) reason = unloading ? "wallet_full" : "insufficient_funds";
        }
        return new Preview(
                asset,
                id,
                amount,
                current,
                capacity,
                stock,
                sale == null ? 0 : (int) sale.capacityPerGood(),
                price,
                market,
                signed,
                reason);
    }

    private static LivingCargoEntity newIndividual(
            ServerLevel level, LivingCargoIdentity identity) {
        var entity =
                net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                        .get(identity.entityType())
                        .create(level);
        if (!(entity instanceof Mob mob))
            throw new IllegalArgumentException("Species is not a Mob");
        return LivingCargoEntity.capture(mob);
    }

    public static CargoContainerInstance append(
            ServerLevel level,
            CargoContainerInstance asset,
            LivingCargoIdentity id,
            int amount,
            int cost) {
        var data = CargoDataReloadListener.INSTANCE.get();
        var properties = data.entityProperties(id.entityType()).orElseThrow();
        var chamber =
                data.livingChamber(ResourceLocation.parse(asset.containerDefinitionId()))
                        .orElseThrow();
        var entries = new ArrayList<LivingCargoEntity>();
        for (int i = 0; i < amount; i++) {
            entries.add(newIndividual(level, id));
        }
        var content =
                asset.hasCargo()
                        ? ((LivingCargoLoad) asset.load().content())
                                .append(entries, properties, asset.container())
                        : new LivingCargoLoad(
                                id,
                                entries,
                                properties.spaceUnits(),
                                properties.transport(),
                                chamber,
                                cn.or15.cargoverse.cargo.transport.model.TransportSession.draft(
                                        properties.transport().properties()));
        content =
                (LivingCargoLoad)
                        cn.or15.cargoverse.cargo.transport.CargoTransportService.prepare(
                                level,
                                asset,
                                content,
                                data.container(
                                                ResourceLocation.parse(
                                                        asset.containerDefinitionId()))
                                        .orElseThrow());
        return asset.withLoad(
                new CargoLoad(
                        content,
                        asset.hasCargo() ? asset.load().affixState() : new CompoundTag(),
                        Math.addExact(asset.hasCargo() ? asset.load().acquisitionCost() : 0, cost),
                        "active",
                        "",
                        0));
    }

    public static boolean commit(
            ServerLevel level,
            ServerPlayer player,
            PlayerTradePointBlockEntity core,
            String point,
            Preview preview,
            boolean unloading,
            boolean management) {
        if (!preview.allowed()) return false;
        var asset = preview.asset();
        var repository = CargoInstanceRepository.get(level);
        int units = preview.amount();
        try (var tx = new CargoTradeTransaction()) {
            CurrencyService.PaymentResult payment = null;
            CurrencyService.CreditResult credit = null;
            if (!management) {
                if (unloading) {
                    credit =
                            CurrencyService.credit(
                                    player, CurrencyService.DEFAULT_CURRENCY_ID, preview.price());
                    if (!credit.success()) return false;
                    tx.addCompensation("natural_living.credit", credit.receipt()::refund);
                } else {
                    payment =
                            CurrencyService.take(
                                    player, CurrencyService.DEFAULT_CURRENCY_ID, preview.price());
                    if (!payment.success()) return false;
                    tx.addCompensation("natural_living.payment", payment.receipt()::refund);
                }
            }
            var previousStation = TradePointDayProcessor.recoveredState(level, point);
            tx.addCompensation(
                    "living.station",
                    () -> TradePointEconomySavedData.get(level).put(previousStation));
            if (!unloading
                    && !TradePointInventoryService.consumeOutputAmount(
                            level, point, preview.key(), units, MEASURE)) return false;
            var updated =
                    unloading
                            ? asset.withLoad(
                                    CargoLoadMutation.remove(asset.load(), preview.amount()))
                            : append(
                                    level,
                                    asset,
                                    preview.identity(),
                                    preview.amount(),
                                    preview.price());
            tx.apply(
                    "natural_living.asset",
                    () -> repository.save(updated),
                    () -> repository.save(asset));
            if (!management && core == null) {
                var style = PlayerShippingStyleSavedData.get(level);
                var completedLeg = style.completedLeg(player.getUUID(), point, asset);
                if (unloading) {
                    var offer =
                            TradePointDayProcessor.recoveredState(level, point)
                                    .resourceCatalog()
                                    .acquisition(preview.key())
                                    .orElseThrow();
                    var award =
                            NaturalTransportExperienceService.quote(
                                    level, point, asset.load(), preview.amount(), offer);
                    TradePointTransactionService.recordSale(
                            level,
                            point,
                            preview.key(),
                            preview.price(),
                            award.prosperityExperience(),
                            units);
                    var licenses = CargoShippingLicenseSavedData.get(level);
                    tx.apply(
                            "natural_living.license",
                            () ->
                                    licenses.addExperience(
                                            player.getUUID(), award.licenseExperience()),
                            licenses.compensationFor(player.getUUID()));
                } else
                    TradePointTransactionService.recordPurchase(
                            level, point, preview.key(), preview.price(), units);
                tx.apply(
                        "natural_living.style",
                        () ->
                                style.recordPortMutation(
                                        level, player.getUUID(), point, asset, updated),
                        style.compensationFor(player.getUUID(), asset.containerId()));
                var career = cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData.get(level);
                tx.apply(
                        "natural_living.career",
                        () -> {
                            if (unloading)
                                CargoTradeCareerStatistics.recordDelivery(
                                        career,
                                        player.getUUID(),
                                        completedLeg,
                                        point,
                                        asset.load(),
                                        updated.load(),
                                        preview.amount(),
                                        preview.price(),
                                        System.currentTimeMillis());
                            else
                                CargoTradeCareerStatistics.recordPurchase(
                                        career,
                                        player.getUUID(),
                                        completedLeg,
                                        point,
                                        preview.price());
                        },
                        career.compensationFor(player.getUUID()));
                ManufacturerTradeService.recordDiscovery(
                        tx, level, point, player.getUUID(), "natural_living.manufacturer");
                if (unloading) {
                    var contribution =
                            ManufacturerTradeService.supplyContribution(
                                    level, point, preview.key(), MEASURE.operations(units));
                    if (contribution.awarded()) {
                        var profiles = PlayerShippingProfileSavedData.get(level);
                        var previous =
                                profiles.manufacturerReputation(
                                        player.getUUID(), contribution.manufacturer());
                        tx.apply(
                                "natural_living.reputation",
                                () ->
                                        profiles.addManufacturerReputation(
                                                player.getUUID(),
                                                contribution.manufacturer(),
                                                contribution.points()),
                                () ->
                                        profiles.setManufacturerReputation(
                                                player.getUUID(),
                                                contribution.manufacturer(),
                                                previous));
                    }
                }
            }
            if (payment != null) payment.receipt().complete();
            if (credit != null) credit.receipt().complete();
            tx.commit();
            CargoPhysicalRefreshService.scheduleAfterTransaction(level, updated);
            return true;
        } catch (RuntimeException error) {
            cn.or15.cargoverse.CargoVerseMod.LOGGER.error(
                    "Natural living transaction failed for {}", asset.containerId(), error);
            return false;
        }
    }

    public static ContainerLoaderDisplaySnapshot loaderDisplay(
            ServerLevel level,
            PlayerTradePointBlockEntity core,
            String point,
            CargoContainerInstance asset,
            int index,
            int requested) {
        var choice = select(level, point, asset, index);
        var p =
                preview(
                        level,
                        null,
                        core,
                        point,
                        asset,
                        choice.identity(),
                        false,
                        requested,
                        false);
        var rules =
                choice.identity() == null
                        ? null
                        : CargoDataReloadListener.INSTANCE
                                .get()
                                .entityProperties(choice.identity().entityType())
                                .orElseThrow()
                                .transport();
        return new ContainerLoaderDisplaySnapshot(
                        asset == null ? -1 : asset.containerId(),
                        asset == null ? "" : asset.displayName(),
                        asset != null && asset.hasCargo()
                                ? asset.load().goodId()
                                : ItemCargoKey.NONE.id(),
                        p.current(),
                        p.capacity(),
                        asset == null ? 0 : asset.totalMass(),
                        1,
                        p.identity() == null ? ItemCargoKey.NONE.id() : p.key(),
                        p.name(level),
                        rules == null ? "" : rules.affixIdsRaw(),
                        p.stock(),
                        p.stockCapacity(),
                        rules == null ? 0 : rules.unitMass(),
                        p.price(),
                        CurrencyService.displayAbbreviation(CurrencyService.DEFAULT_CURRENCY_ID),
                        requested,
                        rules == null ? 0 : MEASURE.massFor(p.amount(), rules.unitMass()),
                        "overload".equals(p.reason()))
                .withKind(CargoKind.LIVING);
    }

    public static CargoUnloaderDisplaySnapshot unloaderDisplay(
            ServerLevel level,
            PlayerTradePointBlockEntity core,
            String point,
            CargoContainerInstance asset,
            int requested) {
        var id =
                asset != null && asset.load().content() instanceof LivingCargoLoad f
                        ? f.identity()
                        : null;
        var p = preview(level, null, core, point, asset, id, true, requested, false);
        return new CargoUnloaderDisplaySnapshot(
                        asset == null ? -1 : asset.containerId(),
                        asset == null ? "" : asset.displayName(),
                        id == null ? ItemCargoKey.NONE.id() : p.key(),
                        p.name(level),
                        p.current(),
                        p.capacity(),
                        1,
                        p.market(),
                        p.price(),
                        CurrencyService.displayAbbreviation(CurrencyService.DEFAULT_CURRENCY_ID),
                        requested,
                        p.allowed())
                .withKind(CargoKind.LIVING);
    }
}

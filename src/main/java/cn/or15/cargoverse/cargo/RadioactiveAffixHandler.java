package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import com.google.gson.JsonElement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;

public final class RadioactiveAffixHandler implements CargoAffixHandler {
    @Override
    public CargoAffixCategory category() {
        return CargoAffixCategory.ENVIRONMENT;
    }

    @Override
    public void tick(ServerLevel level, CargoBoxSavedData.CargoBoxEntry cargoBox, CargoRuntimeSavedData.Entry entry,
                     CargoAffixDefinition definition, CompoundTag affixState, CargoAffixRuntime runtime,
                     CargoPhysicsAdapter.CargoPhysicsState physicsState, int elapsedTicks) {
        BlockPos pos = CargoAffixPosition.sample(cargoBox, physicsState);
        double radius = Math.max(2.0D, Math.min(16.0D, definition.paramAsDouble("radius", 2.0D)));
        double radiusSquared = radius * radius;
        int duration = Math.max(20, Math.min(12000, definition.paramAsInt("effect_duration_ticks", 120)));
        int amplifier = Math.max(0, Math.min(255, definition.paramAsInt("effect_amplifier", 0)));
        if (definition.params() == null || !definition.params().has("effect_ids") || !definition.params().get("effect_ids").isJsonArray()) return;

        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > radiusSquared) continue;
            for (JsonElement element : definition.params().getAsJsonArray("effect_ids")) {
                ResourceLocation id = element == null || !element.isJsonPrimitive() ? null : ResourceLocation.tryParse(element.getAsString());
                if (id == null || !BuiltInRegistries.MOB_EFFECT.containsKey(id)) continue;
                MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(id);
                Holder<MobEffect> holder = BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect);
                MobEffectInstance current = player.getEffect(holder);
                int refreshThreshold = Math.max(20, duration - Math.max(1, elapsedTicks / 2));
                if (current != null && current.getAmplifier() >= amplifier && current.getDuration() >= refreshThreshold) continue;
                player.addEffect(new MobEffectInstance(holder, duration, amplifier, false, true, true));
            }
        }
    }
}

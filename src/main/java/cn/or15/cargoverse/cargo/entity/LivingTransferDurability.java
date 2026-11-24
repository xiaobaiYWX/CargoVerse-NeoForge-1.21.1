package cn.or15.cargoverse.cargo.entity;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.mixin.minecraft.*;
import cn.or15.cargoverse.playertrade.enclosure.EnclosureEjection;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Durable release intents share the only cargo ledger; native chunk flushes are bounded to touched chunks. */
@EventBusSubscriber(modid="cargoverse")
public final class LivingTransferDurability {
    private static final String RELEASE_TAG="cargoverse_living_release";
    private static final Set<UUID> reportedFailures=new HashSet<>();
    public static void requireReady(ServerLevel level,Collection<BlockPos> positions) {
        if(!(level instanceof ServerLevelEntityStorageAccessor accessor)
            || !(accessor.cargoverse$entityManager() instanceof PersistentEntityStorageAccessor)) throw new IllegalStateException("Entity storage bridge unavailable");
        for(var pos:positions) if(!level.areEntitiesLoaded(ChunkPos.asLong(pos))) throw new IllegalStateException("Entity chunk is not fully loaded");
    }
    public static void flush(ServerLevel level,Collection<BlockPos> positions) {
        requireReady(level,positions);
        var storage=(PersistentEntityStorageAccessor)((ServerLevelEntityStorageAccessor)level).cargoverse$entityManager();
        for(long chunk:positions.stream().mapToLong(ChunkPos::asLong).distinct().toArray())
            if(!storage.cargoverse$storeChunk(chunk,entity->{})) throw new IllegalStateException("Entity chunk save pending");
        storage.cargoverse$storage().flush(true);
    }
    public static UUID intent(ServerLevel level,LivingCargoEntity entity,Vec3 position) {
        var token=UUID.randomUUID();var row=new CompoundTag();row.putUUID("Token",token);row.put("Individual",entity.write());
        row.putString("Dimension",level.dimension().location().toString());row.putDouble("X",position.x);row.putDouble("Y",position.y);row.putDouble("Z",position.z);
        CargoInstanceRepository.get(level).beginLivingRelease(token,row);return token;
    }
    public static Mob restore(ServerLevel level,LivingCargoEntity individual,Vec3 position,UUID token) {
        var entity=EntityType.loadEntityRecursive(individual.data(),level,value->value);
        if(!(entity instanceof Mob mob)||!mob.getUUID().equals(individual.uuid())) throw new IllegalArgumentException("Entity could not be restored faithfully");
        mob.moveTo(position.x,position.y,position.z,mob.getYRot(),mob.getXRot());mob.setDeltaMovement(Vec3.ZERO);mob.fallDistance=0;
        mob.getPersistentData().putUUID(RELEASE_TAG,token);return mob;
    }
    @SubscribeEvent public static void preventDuplicateWorldEntity(EntityJoinLevelEvent event) {
        if(event.getLevel() instanceof ServerLevel level && CargoInstanceRepository.get(level).livingOwner(event.getEntity().getUUID())!=null) event.setCanceled(true);
    }
    @SubscribeEvent public static void removeStaleCapturedEntity(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        if (CargoInstanceRepository.get(level).livingOwner(mob.getUUID()) != null) {
            event.setCanceled(true);
            mob.discard();
        } else if (EnclosureEjection.waiting(mob)) {
            event.setCanceled(true);
        }
    }
    /** No force-loading or replacement UUIDs. A rejected spawn leaves its durable recovery data intact. */
    @SubscribeEvent public static void recover(ServerTickEvent.Post event) {
        var server=event.getServer();
        EnclosureEjection.tick(server);
        var data=CargoInstanceRepository.get(server.overworld());
        int budget=4;
        for(var entry:data.livingReleases(4).entrySet()) {
            if(budget--<=0) break;
            try {
            var row=entry.getValue();var level=server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                net.minecraft.resources.ResourceLocation.parse(row.getString("Dimension"))));
            if(level==null) continue;var position=new Vec3(row.getDouble("X"),row.getDouble("Y"),row.getDouble("Z"));
            if(!level.areEntitiesLoaded(ChunkPos.asLong(BlockPos.containing(position)))) continue;
                var individual=LivingCargoEntity.read(row.getCompound("Individual"));
                if(data.livingOwner(individual.uuid())!=null) continue;
                Entity existing=null;for(var world:server.getAllLevels()) {var candidate=world.getEntity(individual.uuid());if(candidate!=null) {existing=candidate;break;}}
                if(existing!=null && (!existing.getPersistentData().hasUUID(RELEASE_TAG)
                    || !entry.getKey().equals(existing.getPersistentData().getUUID(RELEASE_TAG)))) continue;
                if(existing==null) {
                    var mob=restore(level,individual,position,entry.getKey());
                    if(!level.noCollision(mob,mob.getBoundingBox()) || !level.addFreshEntity(mob)) continue;
                    existing=mob;
                }
                flush((ServerLevel)existing.level(),List.of(existing.blockPosition()));
                data.completeLivingRelease(entry.getKey());data.persistLivingTransfer();reportedFailures.remove(entry.getKey());
            } catch(RuntimeException failure) {
                // Preserve recovery records; one unsupported addon cannot destroy the native save.
                if(reportedFailures.size()<4096 && reportedFailures.add(entry.getKey()))
                    cn.or15.cargoverse.CargoVerseMod.LOGGER.warn("Living release {} remains pending: {}",entry.getKey(),failure.toString());
            }
        }
    }
    private LivingTransferDurability() {}
}

package cn.or15.cargoverse.mixin.minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(ServerLevel.class)
public interface ServerLevelEntityStorageAccessor {
    @Accessor("entityManager") PersistentEntitySectionManager<Entity> cargoverse$entityManager();
}

package cn.or15.cargoverse.mixin.minecraft;
import net.minecraft.world.level.entity.*;
import net.minecraft.world.entity.Entity;
import java.util.function.Consumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(PersistentEntitySectionManager.class)
public interface PersistentEntityStorageAccessor {
    @Invoker("storeChunkSections") boolean cargoverse$storeChunk(long chunk,Consumer<Entity> consumer);
    @Accessor("permanentStorage") EntityPersistentStorage<Entity> cargoverse$storage();
}

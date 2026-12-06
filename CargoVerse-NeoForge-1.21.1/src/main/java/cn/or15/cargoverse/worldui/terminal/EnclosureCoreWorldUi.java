package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.*;

/** Upper faces of the four retained, -22.5 degree instrument bases, numbered 1 through 4. */
public final class EnclosureCoreWorldUi {
    public static final ResourceLocation ID=ResourceLocation.parse("cargoverse:enclosure_core");
    public static final String PERIMETER="perimeter", STATUS="status", AREA="area", CAPACITY="capacity";
    private static final Vec3 PIVOT=new Vec3(16,11,-16);
    public static void bootstrap() {
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(ID,List.of(
            WorldUiSurfaceDefinition.overlay(PERIMETER,144,32),WorldUiSurfaceDefinition.overlay(STATUS,160,32),
            WorldUiSurfaceDefinition.overlay(AREA,160,32),WorldUiSurfaceDefinition.overlay(CAPACITY,144,32))));
    }
    public static List<SurfaceAnchor> surfaces(BlockPos root,Direction facing) {
        return List.of(surface(root,facing,STATUS,22,-7,10),surface(root,facing,PERIMETER,11,-7,9),
            surface(root,facing,AREA,22,-11,10),surface(root,facing,CAPACITY,11,-11,9));
    }
    private static SurfaceAnchor surface(BlockPos root,Direction facing,String id,double x,double z,double width) {
        return new SurfaceAnchor(root,id,modelPointToWorld(root,facing,rotateAroundX(new Vec3(x,11.51,z),PIVOT,-22.5)),
            rotateVectorForFacing(new Vec3(-1,0,0),facing),
            rotateVectorForFacing(rotateVectorAroundX(new Vec3(0,0,-1),-22.5),facing),
            rotateVectorForFacing(rotateVectorAroundX(new Vec3(0,1,0),-22.5),facing),
            width/16,2d/16,(int)(width*16),32,Direction.UP);
    }
    private EnclosureCoreWorldUi() {}
}

package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;
import static cn.or15.cargoverse.worldui.terminal.CargoTradeTerminalGeometry.*;

/** Authored acquisition faces; the player unloader has its own layout. */
public final class CargoUnloaderSurfaces {
    public static List<SurfaceAnchor> create(BlockPos pos, Direction facing, double amount) {
        return create(pos,facing,amount,false);
    }
    static List<SurfaceAnchor> create(BlockPos pos, Direction facing, double amount, boolean player) {
        return create(pos, facing, amount, player, false);
    }

    public static List<SurfaceAnchor> createSupply(BlockPos pos, Direction facing, double amount) {
        return create(pos, facing, amount, false, true);
    }

    private static List<SurfaceAnchor> create(BlockPos pos, Direction facing, double amount, boolean player, boolean supply) {
        var result = new ArrayList<SurfaceAnchor>();
        result.add(panel(pos,facing,"goods_icon",31,12.501,22,4,4));
        result.add(panel(pos,facing,"goods_name",26,12.501,21,15,3));
        result.add(panel(pos,facing,"price",23,12.501,17,12,2));
        result.add(panel(pos,facing,"mass",23,12.501,14.5,12,2));
        result.add(panel(pos,facing,"stock",23,12.501,12,12,2));
        result.add(anchor(pos,facing,"container_name",rotate(new Vec3(31,21,22.499),new Vec3(29,19,22.5),22.5),
            new Vec3(-1,0,0),vector(new Vec3(0,-1,0),22.5),vector(new Vec3(0,0,-1),22.5),20,2,160,16));
        var right=facingVector(new Vec3(-1,0,0),facing);
        var down=facingVector(vector(new Vec3(0,0,-1),-22.5),facing);
        var normal=facingVector(vector(new Vec3(0,1,0),-22.5),facing);
        result.add((player ? PlayerCargoTerminalWorldUi.ACQUISITION_PREVIEW_BUTTON : CargoUnloaderWorldUi.PREVIEW_BUTTON).place(pos,world(new Vec3(28.5,12.001,player?11.5:15.5),pos,facing),right,down,normal,facing));
        addFasciaControls(result, pos, facing, player,
            player ? PlayerCargoTerminalWorldUi.UNLOAD_START_BUTTON : CargoUnloaderWorldUi.START_BUTTON);
        if (player) result.add(areaVisibilityToggle(pos, facing, 11.5));
        else if (!supply) result = new ArrayList<>(mirrorX(result,pos,facing));
        result.add(amountSlider(pos, facing, player ? PlayerCargoTerminalWorldUi.UNLOAD_AMOUNT_SLIDER : CargoUnloaderWorldUi.AMOUNT_SLIDER, amount, !player && !supply));
        if (!supply) return List.copyOf(result);
        Vec3 delta = facingVector(new Vec3(0, 0, -1), facing);
        return result.stream().map(anchor -> new SurfaceAnchor(pos, anchor.surfaceId(), anchor.origin().add(delta),
            anchor.right(), anchor.down(), anchor.normal(), anchor.worldWidth(), anchor.worldHeight(),
            anchor.canvasWidth(), anchor.canvasHeight(), anchor.interactionFace())).toList();
    }
    private CargoUnloaderSurfaces() {}
}

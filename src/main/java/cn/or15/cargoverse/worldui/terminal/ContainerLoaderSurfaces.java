package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;
import static cn.or15.cargoverse.worldui.terminal.CargoTradeTerminalGeometry.*;

/** Authored numbered faces of the natural cargo sales terminal, in model pixels. */
public final class ContainerLoaderSurfaces {
    public static List<SurfaceAnchor> create(BlockPos pos, Direction facing) { return create(pos,facing,1); }
    public static List<SurfaceAnchor> create(BlockPos pos, Direction facing,double amount) {
        return create(pos, facing, amount, false);
    }
    static List<SurfaceAnchor> create(BlockPos pos, Direction facing, double amount, boolean player) {
        var result=new ArrayList<SurfaceAnchor>();
        result.add(panel(pos,facing,"goods_icon",31,12.501,22,4,4));
        result.add(panel(pos,facing,"goods_name",26,12.501,21,15,3));
        result.add(panel(pos,facing,"price",23,12.501,17,12,2));
        result.add(panel(pos,facing,"mass",23,12.501,14.5,12,2));
        result.add(panel(pos,facing,"stock",23,12.501,12,12,2));
        var pivot=new Vec3(29,19,22.5);
        result.add(anchor(pos,facing,"container_name",rotate(new Vec3(31,21,22.499),pivot,22.5),new Vec3(-1,0,0),vector(new Vec3(0,-1,0),22.5),vector(new Vec3(0,0,-1),22.5),20,2,160,16));
        var right=facingVector(new Vec3(-1,0,0),facing);
        var down=facingVector(vector(new Vec3(0,0,-1),-22.5),facing);
        var normal=facingVector(vector(new Vec3(0,1,0),-22.5),facing);
        result.add((player ? PlayerCargoTerminalWorldUi.PREVIOUS_CARGO_BUTTON : ContainerLoaderWorldUi.PREVIOUS_CARGO_BUTTON).place(pos,world(new Vec3(player?27:30,12.001,11.5),pos,facing),right.scale(-1),down.scale(-1),normal,facing));
        result.add((player ? PlayerCargoTerminalWorldUi.NEXT_CARGO_BUTTON : ContainerLoaderWorldUi.NEXT_CARGO_BUTTON).place(pos,world(new Vec3(player?30:27,12.001,11.5),pos,facing),right.scale(-1),down.scale(-1),normal,facing));
        result.add((player ? PlayerCargoTerminalWorldUi.SELECT_BUTTON : ContainerLoaderWorldUi.SELECT_BUTTON).place(pos,world(new Vec3(28.5,12.001,15.5),pos,facing),right,down,normal,facing));
        // The upper right fascia is authored as a +22.5 degree prism. Its north
        // face carries the lever; the component supplies rail, handle and hit plane.
        double leverZ = player ? 10 : 16;
        var leverCenter=rotate(new Vec3(5,22.5,leverZ-.001),new Vec3(5.7,16,leverZ),22.5);
        result.add((player ? PlayerCargoTerminalWorldUi.START_BUTTON : ContainerLoaderWorldUi.START_BUTTON).place(pos,
            facingPoint(leverCenter.scale(1d/16),facing).add(Vec3.atLowerCornerOf(pos)),
            facingVector(new Vec3(-1,0,0),facing),
            facingVector(vector(new Vec3(0,-1,0),22.5),facing),
            facingVector(vector(new Vec3(0,0,-1),22.5),facing),facing));
        if (player) {
            result.add(areaVisibilityToggle(pos, facing, 15.5));
            result = new ArrayList<>(mirrorX(result,pos,facing));
        }
        result.add(amountSlider(pos, facing, player ? PlayerCargoTerminalWorldUi.AMOUNT_SLIDER : ContainerLoaderWorldUi.AMOUNT_SLIDER, amount, player));
        return List.copyOf(result);
    }
    private ContainerLoaderSurfaces() {}
}

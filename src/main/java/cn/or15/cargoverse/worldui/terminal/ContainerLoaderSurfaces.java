package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Authored numbered faces of the natural cargo sales terminal, in model pixels. */
public final class ContainerLoaderSurfaces {
    public static List<SurfaceAnchor> create(BlockPos pos, Direction facing) { return create(pos,facing,1); }
    public static List<SurfaceAnchor> create(BlockPos pos, Direction facing,double amount) {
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
        result.add(ContainerLoaderWorldUi.PREVIOUS_CARGO_BUTTON.place(pos,world(new Vec3(30,12.001,11.5),pos,facing),right.scale(-1),down.scale(-1),normal,facing));
        result.add(ContainerLoaderWorldUi.NEXT_CARGO_BUTTON.place(pos,world(new Vec3(27,12.001,11.5),pos,facing),right.scale(-1),down.scale(-1),normal,facing));
        result.add(ContainerLoaderWorldUi.SELECT_BUTTON.place(pos,world(new Vec3(28.5,12.001,15.5),pos,facing),right,down,normal,facing));
        result.add(ContainerLoaderWorldUi.AMOUNT_SLIDER.place(pos,world(new Vec3(29,12.001,8.25),pos,facing),right,down,normal,facing,amount));
        // The upper right fascia is authored as a +22.5 degree prism. Its north
        // face carries the lever; the component supplies rail, handle and hit plane.
        var leverCenter=rotate(new Vec3(5,22.5,15.999),new Vec3(5.7,16,16),22.5);
        result.add(ContainerLoaderWorldUi.START_BUTTON.place(pos,
            facingPoint(leverCenter.scale(1d/16),facing).add(Vec3.atLowerCornerOf(pos)),
            facingVector(new Vec3(-1,0,0),facing),
            facingVector(vector(new Vec3(0,-1,0),22.5),facing),
            facingVector(vector(new Vec3(0,0,-1),22.5),facing),facing));
        return List.copyOf(result);
    }
    private static SurfaceAnchor panel(BlockPos pos,Direction facing,String id,double x,double y,double z,double w,double h) {
        return anchor(pos,facing,id,rotate(new Vec3(x,y,z),new Vec3(26,12,6),-22.5),new Vec3(-1,0,0),vector(new Vec3(0,0,-1),-22.5),vector(new Vec3(0,1,0),-22.5),w,h,(int)(w*8),(int)(h*8));
    }
    private static Vec3 world(Vec3 raw,BlockPos pos,Direction facing) {
        return facingPoint(rotate(raw,new Vec3(26,12,6),-22.5).scale(1d/16),facing).add(Vec3.atLowerCornerOf(pos));
    }
    private static SurfaceAnchor anchor(BlockPos pos,Direction facing,String id,Vec3 origin,Vec3 right,Vec3 down,Vec3 normal,double w,double h,int cw,int ch) {
        return new SurfaceAnchor(pos,id,facingPoint(origin.scale(1d/16),facing).add(Vec3.atLowerCornerOf(pos)),facingVector(right,facing),facingVector(down,facing),facingVector(normal,facing),w/16,h/16,cw,ch,facing);
    }
    private static Vec3 rotate(Vec3 point,Vec3 pivot,double degrees) { return pivot.add(vector(point.subtract(pivot),degrees)); }
    private static Vec3 vector(Vec3 v,double degrees) {
        double a=Math.toRadians(degrees),c=Math.cos(a),s=Math.sin(a);
        return new Vec3(v.x,v.y*c-v.z*s,v.y*s+v.z*c);
    }
    public static Vec3 facingPoint(Vec3 point,Direction facing) {
        var pivot=new Vec3(.5,0,.5);return pivot.add(facingVector(point.subtract(pivot),facing));
    }
    private static Vec3 facingVector(Vec3 v,Direction facing) {
        return switch(facing) {
            case EAST -> new Vec3(-v.z,v.y,v.x);
            case SOUTH -> new Vec3(-v.x,v.y,-v.z);
            case WEST -> new Vec3(v.z,v.y,-v.x);
            default -> v;
        };
    }
    private ContainerLoaderSurfaces() {}
}

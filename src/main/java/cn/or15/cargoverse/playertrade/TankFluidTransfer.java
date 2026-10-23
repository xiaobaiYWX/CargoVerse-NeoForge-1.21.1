package cn.or15.cargoverse.playertrade;

import java.util.*;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Bounded journal of native Create tanks, not an owned fluid inventory. Server-thread only. */
public final class TankFluidTransfer {
    public static Receipt execute(List<IFluidHandler> handlers, FluidStack sample, int amount, boolean insert) {
        if (sample.isEmpty() || amount <= 0) throw new IllegalArgumentException("Invalid fluid transfer");
        var plan=new ArrayList<Change>(); int left=amount;
        for (var handler: handlers) {
            if (!(handler instanceof FluidTank tank)) throw new IllegalStateException("Non-journalled tank capability");
            var before=tank.getFluid().copy();
            if (!before.isEmpty() && !FluidStack.isSameFluidSameComponents(before,sample)) continue;
            int moved=insert ? tank.fill(sample.copyWithAmount(left),IFluidHandler.FluidAction.SIMULATE)
                : tank.drain(sample.copyWithAmount(left),IFluidHandler.FluidAction.SIMULATE).getAmount();
            if(moved<=0) continue;
            int next=before.getAmount()+(insert?moved:-moved);
            plan.add(new Change(tank,before,next==0?FluidStack.EMPTY:sample.copyWithAmount(next),moved));
            left-=moved; if(left==0) break;
        }
        if(left!=0) throw new IllegalStateException(insert?"Fluid storage full":"Insufficient exact fluid stock");
        var applied=new ArrayList<Change>(); var receipt=new Receipt(applied);
        try {
            for(var change: plan) {
                if(!FluidStack.matches(change.tank.getFluid(),change.before)) throw new IllegalStateException("Tank changed");
                applied.add(change);
                int moved=insert ? change.tank.fill(sample.copyWithAmount(change.amount),IFluidHandler.FluidAction.EXECUTE)
                    : change.tank.drain(sample.copyWithAmount(change.amount),IFluidHandler.FluidAction.EXECUTE).getAmount();
                if(moved!=change.amount || !FluidStack.matches(change.tank.getFluid(),change.after)) throw new IllegalStateException("Tank transfer mismatch");
            }
            return receipt;
        } catch(RuntimeException error) { receipt.rollback(); throw error; }
    }
    private record Change(FluidTank tank, FluidStack before, FluidStack after, int amount) {}
    public static final class Receipt {
        private final List<Change> changes; private boolean active=true;
        private Receipt(List<Change> changes) { this.changes=changes; }
        public void complete() { active=false; }
        public void rollback() {
            if(!active) return;
            for(var c:changes) if(!FluidStack.matches(c.tank.getFluid(),c.before) && !FluidStack.matches(c.tank.getFluid(),c.after))
                throw new IllegalStateException("Refusing to overwrite unrelated tank changes");
            for(int i=changes.size()-1;i>=0;i--) {var c=changes.get(i); c.tank.setFluid(c.before.copy());}
            active=false;
        }
    }
    private TankFluidTransfer() {}
}

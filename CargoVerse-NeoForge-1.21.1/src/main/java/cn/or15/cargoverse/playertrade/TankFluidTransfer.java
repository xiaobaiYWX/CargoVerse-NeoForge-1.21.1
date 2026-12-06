package cn.or15.cargoverse.playertrade;
import java.util.*;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
/** Capability transfers with simulated planning and compensating receipts, including multi-tank handlers. */
public final class TankFluidTransfer {
    private record Plan(IFluidHandler handler,int amount,List<FluidStack> before){}
    private record Change(IFluidHandler handler,int amount,List<FluidStack> before,List<FluidStack> after){}
    private static List<FluidStack> snapshot(IFluidHandler h){var list=new ArrayList<FluidStack>();for(int n=0;n<h.getTanks();n++)list.add(h.getFluidInTank(n).copy());return List.copyOf(list);}
    private static boolean same(List<FluidStack> a,List<FluidStack> b){if(a.size()!=b.size())return false;for(int i=0;i<a.size();i++)if(!FluidStack.matches(a.get(i),b.get(i)))return false;return true;}
    private static boolean sameContents(List<FluidStack> a,List<FluidStack> b){
        for(var list:List.of(a,b))for(var sample:list)if(!sample.isEmpty()&&amount(a,sample)!=amount(b,sample))return false;return true;
    }
    private static long amount(List<FluidStack> rows,FluidStack sample){long total=0;for(var f:rows)if(FluidStack.isSameFluidSameComponents(f,sample))total+=f.getAmount();return total;}

    public static boolean hasMatchingStock(List<IFluidHandler> handlers, FluidStack sample) {
        return handlers.stream().anyMatch(handler -> hasMatchingStock(handler, sample));
    }

    private static boolean hasMatchingStock(IFluidHandler handler, FluidStack sample) {
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            var stored = handler.getFluidInTank(tank);
            if (!stored.isEmpty() && FluidStack.isSameFluidSameComponents(stored, sample)) return true;
        }
        return false;
    }

    public static int insertable(List<IFluidHandler> handlers, FluidStack sample, int amount) {
        if (sample.isEmpty() || amount <= 0) return 0;
        int remaining = amount;
        for (var handler : handlers) {
            remaining -= simulate(handler, sample, remaining, true);
            if (remaining == 0) break;
        }
        return amount - remaining;
    }

    private static int simulate(IFluidHandler handler, FluidStack sample, int amount, boolean insert) {
        var requested = sample.copyWithAmount(amount);
        int moved = insert ? handler.fill(requested, IFluidHandler.FluidAction.SIMULATE)
            : handler.drain(requested, IFluidHandler.FluidAction.SIMULATE).getAmount();
        if (moved < 0 || moved > amount) throw new IllegalStateException("Invalid fluid capability response");
        return moved;
    }

    public static Receipt execute(List<IFluidHandler> handlers,FluidStack sample,int amount,boolean insert){
        if(sample.isEmpty()||amount<=0)throw new IllegalArgumentException("Invalid fluid transfer");
        var plans=new ArrayList<Plan>();int left=amount;
        var ordered=insert?handlers.stream().sorted(Comparator.comparingInt(h->hasMatchingStock(h,sample)?0:1)).toList():handlers;
        for(var handler:ordered){int moved=simulate(handler,sample,left,insert);
            if(moved>0){plans.add(new Plan(handler,moved,snapshot(handler)));left-=moved;}if(left==0)break;}
        if(left!=0)throw new IllegalStateException((insert?"Fluid storage full":"Insufficient exact fluid stock")+": handlers="+handlers.size()+", missing="+left);
        var receipt=new Receipt(sample.copyWithAmount(1));
        try{for(var plan:plans){if(!same(snapshot(plan.handler),plan.before))throw new IllegalStateException("Fluid storage changed");
            int moved;
            try{moved=insert?plan.handler.fill(sample.copyWithAmount(plan.amount),IFluidHandler.FluidAction.EXECUTE):plan.handler.drain(sample.copyWithAmount(plan.amount),IFluidHandler.FluidAction.EXECUTE).getAmount();}
            finally{var after=snapshot(plan.handler);int delta=Math.toIntExact(amount(after,sample)-amount(plan.before,sample));if(!same(plan.before,after))receipt.changes.add(new Change(plan.handler,delta,plan.before,after));}
            if(moved!=plan.amount||amount(snapshot(plan.handler),sample)-amount(plan.before,sample)!=(insert?plan.amount:-plan.amount))throw new IllegalStateException("Fluid capability transfer mismatch");
        }return receipt;}catch(RuntimeException failure){try{receipt.rollback();}catch(RuntimeException compensation){failure.addSuppressed(compensation);}throw failure;}
    }
    public static final class Receipt {
        private final FluidStack sample;private final List<Change> changes=new ArrayList<>();private boolean active=true;
        private Receipt(FluidStack sample){this.sample=sample;}
        public void complete(){active=false;}
        public void rollback(){if(!active)return;
            for(var c:changes)if(!same(snapshot(c.handler),c.after)&&!same(snapshot(c.handler),c.before))throw new IllegalStateException("Refusing unrelated fluid changes");
            for(int i=changes.size()-1;i>=0;i--){var c=changes.get(i);if(same(snapshot(c.handler),c.before))continue;
                if(c.handler instanceof net.neoforged.neoforge.fluids.capability.templates.FluidTank tank&&c.before.size()==1)tank.setFluid(c.before.getFirst().copy());
                else if(c.amount>0)c.handler.drain(sample.copyWithAmount(c.amount),IFluidHandler.FluidAction.EXECUTE);
                else if(c.amount<0)c.handler.fill(sample.copyWithAmount(-c.amount),IFluidHandler.FluidAction.EXECUTE);
                if(!sameContents(snapshot(c.handler),c.before))throw new IllegalStateException("Fluid capability refused compensation");
            }active=false;
        }
    }
    private TankFluidTransfer(){}
}

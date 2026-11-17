package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.client.gui.instrument.*;
import cn.or15.cargoverse.client.worldui.*;
import cn.or15.cargoverse.client.worldui.terminal.ContainerLoaderViewState;
import cn.or15.cargoverse.worldui.SurfaceRect;
import java.math.*;

/** Numbered instrument layout of the natural station sales terminal. */
public final class NaturalCargoSalesDisplay {
    private static final IconMonitor ICON=new IconMonitor(InstrumentInfo.localized("selected_cargo_icon"));
    private static final SplitFlapDisplay GOODS=new SplitFlapDisplay(18,SplitFlapDisplay.Alignment.LEFT,InstrumentInfo.localized("selected_cargo"));
    private static final SplitFlapDisplay CONTAINER=new SplitFlapDisplay(26,SplitFlapDisplay.Alignment.LEFT,InstrumentInfo.localized("container_name"));
    private static final SplitFlapDisplay PRICE=new SplitFlapDisplay(16,SplitFlapDisplay.Alignment.RIGHT,InstrumentInfo.localized("loading_price"));
    private static final SplitFlapDisplay MASS=new SplitFlapDisplay(16,SplitFlapDisplay.Alignment.RIGHT,InstrumentInfo.localized("loading_mass"));
    private static final SplitFlapDisplay STOCK=new SplitFlapDisplay(16,SplitFlapDisplay.Alignment.RIGHT,InstrumentInfo.localized("trade_point_stock"));
    private final InstrumentStateCache<State> animations=new InstrumentStateCache<>(key->new State());
    public void render(WorldUiRenderContext context,ContainerLoaderViewState state) {
        var a=animations.stateFor(state.animationKey());var d=state.snapshot();
        var rect=new SurfaceRect(0,0,context.canvasWidth(),context.canvasHeight());
        boolean goods=state.bound()&&d.hasCargo();
        String unavailable=state.bound()?"---":TerminalDisplayText.unbound();
        switch(context.surfaceId()) {
            case "goods_icon" -> {if(goods)ICON.renderAnimated(context,ItemCargoIcon.monitorIcon(d.cargoGood()),rect,WorldUiRenderLayers.CONTENT,a.icon);else ICON.renderEmpty(context,rect,WorldUiRenderLayers.CONTENT,a.icon);}
            case "goods_name" -> GOODS.renderAnimated(context,goods?d.cargoName():unavailable,rect,WorldUiRenderLayers.CONTENT,a.goods);
            case "container_name" -> CONTAINER.renderAnimated(context,state.bound()&&d.hasContainer()?d.containerName():unavailable,rect,WorldUiRenderLayers.CONTENT,a.container);
            case "price" -> PRICE.renderAnimated(context,goods?d.cargoTotalPrice()+d.currencyName():"---",rect,WorldUiRenderLayers.CONTENT,a.price);
            case "mass" -> MASS.renderAnimated(context,goods?number(d.requestedMass())+"Kpg":"---",rect,WorldUiRenderLayers.CONTENT,a.mass);
            case "stock" -> STOCK.renderAnimated(context,goods?stock(d):"---",rect,WorldUiRenderLayers.CONTENT,a.stock);
            default -> {}
        }
    }
    private static String stock(cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot snapshot) {
        double amount=snapshot.tradePointStock();
        if(amount>=Integer.MAX_VALUE)return "∞";
        if(snapshot.kind()!=cn.or15.cargoverse.cargo.content.CargoKind.SOLID)
            return number(amount)+snapshot.kind().unit();
        String groups=BigDecimal.valueOf(amount).divide(BigDecimal.valueOf(snapshot.operationStep()),6,RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString();
        return groups+"stk";
    }
    private static String number(double value) {return BigDecimal.valueOf(value).setScale(1,RoundingMode.CEILING).stripTrailingZeros().toPlainString();}
    private static final class State {
        final IconMonitor.AnimationState icon=ICON.createAnimationState();
        final SplitFlapDisplay.AnimationState goods=GOODS.createAnimationState(),container=CONTAINER.createAnimationState(),price=PRICE.createAnimationState(),mass=MASS.createAnimationState(),stock=STOCK.createAnimationState();
    }
}

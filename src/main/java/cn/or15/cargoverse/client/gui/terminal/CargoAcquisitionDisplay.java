package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.client.gui.instrument.*;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.terminal.CargoAcquisitionViewState;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Cargo identity and amount remain visible even when this station has no acquisition quote. */
public final class CargoAcquisitionDisplay {
    private static final IconMonitor ICON=new IconMonitor(InstrumentInfo.localized("cargo_icon"));
    private static final SplitFlapDisplay GOODS=flap(18,SplitFlapDisplay.Alignment.LEFT,"container_cargo_name");
    private static final SplitFlapDisplay CONTAINER=flap(26,SplitFlapDisplay.Alignment.LEFT,"container_name");
    private static final SplitFlapDisplay PRICE=flap(16,SplitFlapDisplay.Alignment.RIGHT,"sale_total_price");
    private static final SplitFlapDisplay SUPPLY=flap(16,SplitFlapDisplay.Alignment.RIGHT,"supply_remaining");
    private static final SplitFlapDisplay MASS=flap(16,SplitFlapDisplay.Alignment.RIGHT,"unloading_mass");
    private static final SplitFlapDisplay AMOUNT=flap(16,SplitFlapDisplay.Alignment.RIGHT,"loaded_cargo_amount");
    private final InstrumentStateCache<State> animations=new InstrumentStateCache<>(key->new State());

    public void render(WorldUiRenderContext context,CargoAcquisitionViewState state) {
        var animation=animations.stateFor(state.animationKey());
        var data=state.snapshot();
        var bounds=new SurfaceRect(0,0,context.canvasWidth(),context.canvasHeight());
        boolean hasCargo=state.bound()&&data.hasCargo();
        String unavailable=state.bound()?"---":TerminalDisplayText.unbound();
        switch(context.surfaceId()) {
            case "goods_icon" -> {
                if(hasCargo)ICON.renderAnimated(context,ItemCargoIcon.monitorIcon(data.cargoGood()),bounds,WorldUiRenderLayers.CONTENT,animation.icon);
                else ICON.renderEmpty(context,bounds,WorldUiRenderLayers.CONTENT,animation.icon);
            }
            case "goods_name" -> GOODS.renderAnimated(context,hasCargo?data.cargoName():unavailable,bounds,WorldUiRenderLayers.CONTENT,animation.goods);
            case "container_name" -> CONTAINER.renderAnimated(context,state.bound()&&data.hasContainer()?data.containerName():unavailable,bounds,WorldUiRenderLayers.CONTENT,animation.container);
            case "price" -> {
                if (state.supplyRemaining() >= 0) {
                    SUPPLY.renderAnimated(context, hasCargo ? state.supplyRemaining() + data.kind().unit() : "---",
                        bounds, WorldUiRenderLayers.CONTENT, animation.supply);
                } else {
                    PRICE.renderAnimated(context,hasCargo&&data.sellable()?data.totalPrice()+data.currencyName():"---",
                        bounds,WorldUiRenderLayers.CONTENT,animation.price);
                }
            }
            case "mass" -> MASS.renderAnimated(context,hasCargo?number(state.requestedMass())+"Kpg":"---",bounds,WorldUiRenderLayers.CONTENT,animation.mass);
            case "stock" -> AMOUNT.renderAnimated(context,hasCargo?amount(data):"---",bounds,WorldUiRenderLayers.CONTENT,animation.amount);
            default -> {}
        }
    }
    static String amount(CargoUnloaderDisplaySnapshot data) {
        if(data.kind()!=CargoKind.SOLID)return data.currentUnits()+data.kind().unit();
        return BigDecimal.valueOf(data.currentUnits()).divide(BigDecimal.valueOf(data.operationStep()),6,RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString()+"stk";
    }
    private static String number(double value) {return BigDecimal.valueOf(value).setScale(1,RoundingMode.CEILING).stripTrailingZeros().toPlainString();}
    private static SplitFlapDisplay flap(int count,SplitFlapDisplay.Alignment alignment,String purpose) {
        return new SplitFlapDisplay(count,alignment,InstrumentInfo.localized(purpose));
    }
    private static final class State {
        final IconMonitor.AnimationState icon=ICON.createAnimationState();
        final SplitFlapDisplay.AnimationState goods=GOODS.createAnimationState(),container=CONTAINER.createAnimationState(),
            price=PRICE.createAnimationState(),supply=SUPPLY.createAnimationState(),mass=MASS.createAnimationState(),amount=AMOUNT.createAnimationState();
    }
}

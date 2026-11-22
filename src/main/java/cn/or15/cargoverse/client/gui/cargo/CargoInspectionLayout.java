package cn.or15.cargoverse.client.gui.cargo;

import static cn.or15.cargoverse.client.gui.cargo.CargoInspectionAtlas.Part.*;

/** Pure geometry shared by drawing, scrolling and the destructive-button hit test. */
public record CargoInspectionLayout(int x,int y,int visibleRows,int totalRows) {
    private static final int MAX_VISIBLE_ROWS=3;
    public static final int READINGS_X=66,READINGS_Y=111,ROW_HEIGHT=16,READINGS_HEIGHT=ROW_HEIGHT*MAX_VISIBLE_ROWS;
    public static final int GAUGE_X=99,GAUGE_Y_OFFSET=3,STATUS_CENTER_X=174,SCROLL_X=192;
    public static final int CLEAR_X=CLEAR_BUTTON.u()-MAIN.u(),CLEAR_Y=CLEAR_BUTTON.v()-MAIN.v();
    public static final int CLEAR_WIDTH=CLEAR_BUTTON.width(),CLEAR_HEIGHT=CLEAR_BUTTON.height();

    public static CargoInspectionLayout fit(int width,int height,int count) {
        if(count<0)throw new IllegalArgumentException("Negative inspection row count");
        return new CargoInspectionLayout((width-MAIN.width()-ABILITY.width())/2,
            (height-MAIN.height())/2,Math.min(count,MAX_VISIBLE_ROWS),count);
    }
    public int readingTop(int index){return READINGS_Y+index*ROW_HEIGHT;}
    public int maxScroll(){return totalRows-visibleRows;}
    public boolean contains(double mx,double my,int px,int py,int width,int height) {
        return mx>=x+px&&mx<x+px+width&&my>=y+py&&my<y+py+height;
    }
    public boolean clearContains(double mx,double my){return contains(mx,my,CLEAR_X,CLEAR_Y,CLEAR_WIDTH,CLEAR_HEIGHT);}
    public boolean readingsContain(double mx,double my){return contains(mx,my,READINGS_X,READINGS_Y,MAIN.width()-READINGS_X-2,READINGS_HEIGHT);}
}

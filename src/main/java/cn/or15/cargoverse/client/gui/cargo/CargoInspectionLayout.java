package cn.or15.cargoverse.client.gui.cargo;

import static cn.or15.cargoverse.client.gui.cargo.CargoInspectionAtlas.Part.*;

/** Pure geometry shared by drawing, scrolling and the destructive-button hit test. */
public record CargoInspectionLayout(int x,int y,int visibleRows,int totalRows) {
    public static final int READINGS_X=83,READINGS_Y=MAIN.height(),ROW_HEIGHT=READING_MIDDLE.height();
    public static final int CLEAR_X=READINGS_X+CLEAR_BUTTON.u(),CLEAR_WIDTH=CLEAR_BUTTON.width(),CLEAR_HEIGHT=CLEAR_BUTTON.height();

    public static CargoInspectionLayout fit(int width,int height,int count) {
        if(count<0)throw new IllegalArgumentException("Negative inspection row count");
        int extra=READING_HEAD.height()-ROW_HEIGHT+READING_FOOT.height();
        int capacity=Math.max(1,(height-12-READINGS_Y-extra-ACTION.height())/ROW_HEIGHT);
        int rows=Math.min(count,capacity);
        int panelHeight=rows==0?0:READING_HEAD.height()+(rows-1)*ROW_HEIGHT+READING_FOOT.height();
        return new CargoInspectionLayout((width-MAIN.width()-ABILITY.width())/2,
            (height-Math.max(182,READINGS_Y+panelHeight+ACTION.height()))/2,rows,count);
    }
    public int readingsHeight(){return visibleRows==0?0:READING_HEAD.height()+(visibleRows-1)*ROW_HEIGHT+READING_FOOT.height();}
    public int readingTop(int index){return READINGS_Y+index*ROW_HEIGHT;}
    public int actionY(){return READINGS_Y+readingsHeight();}
    public int clearButtonY(){return actionY()+CLEAR_BUTTON.v()-ACTION.v();}
    public int maxScroll(){return totalRows-visibleRows;}
    public boolean contains(double mx,double my,int px,int py,int width,int height) {
        return mx>=x+px&&mx<x+px+width&&my>=y+py&&my<y+py+height;
    }
    public boolean clearContains(double mx,double my){return contains(mx,my,CLEAR_X,clearButtonY(),CLEAR_WIDTH,CLEAR_HEIGHT);}
    public boolean readingsContain(double mx,double my){return visibleRows>0&&contains(mx,my,READINGS_X,READINGS_Y,117,readingsHeight());}
}

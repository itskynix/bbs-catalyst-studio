package mchorse.bbs_mod.ui.framework.elements.utils;

import mchorse.bbs_mod.ui.utils.Area;

public interface IViewportStack
{
    public void reset();

    public Area getViewport();

    public void pushViewport(Area area);

    public void popViewport();

    public int getShiftX();

    public int getShiftY();

    public int globalX(int x);

    public int globalY(int y);

    public int localX(int x);

    public int localY(int y);

    public void shiftX(int x);

    public void shiftY(int y);
}
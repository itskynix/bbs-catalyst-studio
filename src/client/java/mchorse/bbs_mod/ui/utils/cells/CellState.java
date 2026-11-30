package mchorse.bbs_mod.ui.utils.cells;

public class CellState
{
    public boolean hover;

    public boolean selected;

    public boolean picked;

    public boolean dragged;

    public boolean dropTarget;

    public CellState reset()
    {
        this.hover = this.selected = this.picked = this.dragged = this.dropTarget = false;

        return this;
    }

    public boolean isLit()
    {
        return this.selected || this.dropTarget;
    }
}

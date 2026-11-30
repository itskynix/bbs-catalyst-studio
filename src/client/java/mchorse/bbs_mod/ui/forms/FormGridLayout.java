package mchorse.bbs_mod.ui.forms;

import mchorse.bbs_mod.ui.utils.GridLayout;

public class FormGridLayout extends GridLayout
{
    public static final int HEADER = 20;

    public static final int MIN_CELL = 40;
    public static final int MAX_CELL = 140;

    public static final int MARGIN = 6;

    public static final int GAP = 3;

    public static final int GRID_TOP = 3;
    public static final int GRID_BOTTOM = 7;

    public FormGridLayout()
    {
        super(HEADER, MARGIN, GAP, GRID_TOP, GRID_BOTTOM, 4 / 3F);
    }

    public static int cellHeightFor(int cellWidth)
    {
        return cellWidth * 4 / 3;
    }
}

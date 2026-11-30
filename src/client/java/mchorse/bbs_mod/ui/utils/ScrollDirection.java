package mchorse.bbs_mod.ui.utils;

public enum ScrollDirection
{
    VERTICAL()
    {
        @Override
        public int getPosition(Area area, float x)
        {
            return area.y(x);
        }

        @Override
        public int getSide(Area area)
        {
            return area.h;
        }

        @Override
        public int getScroll(Area area, Scroll scroll, int x, int y)
        {
            return y - area.y + (int) scroll.getScroll();
        }

        @Override
        public float getMouse(int x, int y)
        {
            return y;
        }
    },
    HORIZONTAL()
    {
        @Override
        public int getPosition(Area area, float x)
        {
            return area.x(x);
        }

        @Override
        public int getSide(Area area)
        {
            return area.w;
        }

        @Override
        public int getScroll(Area area, Scroll scroll, int x, int y)
        {
            return x - area.x + (int) scroll.getScroll();
        }

        @Override
        public float getMouse(int x, int y)
        {
            return x;
        }
    };

    public abstract int getPosition(Area area,  float x);

    public abstract int getSide(Area area);

    public abstract int getScroll(Area area, Scroll scroll, int x, int y);

    public abstract float getMouse(int x, int y);
}
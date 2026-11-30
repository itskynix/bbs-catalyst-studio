package org.qualet.irl.light.shadow;

final class ShadowRect
{
    static final long FULL = -1L;

    private ShadowRect()
    {}

    static long pack(int x0, int y0, int x1, int y1)
    {
        return ((long) x0 << 48) | ((long) y0 << 32) | ((long) x1 << 16) | (long) y1;
    }

    static int x0(long r)
    {
        return (int) (r >>> 48);
    }

    static int y0(long r)
    {
        return (int) (r >>> 32) & 0xFFFF;
    }

    static int x1(long r)
    {
        return (int) (r >>> 16) & 0xFFFF;
    }

    static int y1(long r)
    {
        return (int) r & 0xFFFF;
    }

    static long union(long a, long b)
    {
        if (a == FULL || b == FULL)
        {
            return FULL;
        }
        return pack(Math.min(x0(a), x0(b)), Math.min(y0(a), y0(b)),
                    Math.max(x1(a), x1(b)), Math.max(y1(a), y1(b)));
    }

    static boolean coversMost(long r, int ts, int shareNum, int shareDen)
    {
        if (r == FULL)
        {
            return true;
        }
        long area = (long) (x1(r) - x0(r)) * (y1(r) - y0(r));
        return area * shareDen >= (long) ts * ts * shareNum;
    }
}

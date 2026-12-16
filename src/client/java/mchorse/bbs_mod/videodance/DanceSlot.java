package mchorse.bbs_mod.videodance;

import java.util.List;
import java.util.TreeMap;

public class DanceSlot
{
    public final TreeMap<Integer, DancePin> pins = new TreeMap<>();
    final DanceDepthKeys depth = new DanceDepthKeys();

    public List<DanceFrame> raw;
    public List<DanceFrame> frames;
    public DanceMotion motion;
    public int person = -1;
}

package mchorse.bbs_mod.videodance;

import java.util.List;
import java.util.TreeMap;

public class DanceSlot
{
    public final TreeMap<Integer, DancePin> pins = new TreeMap<>();

    public List<DanceFrame> raw;
    public List<DanceFrame> frames;
    public DanceMotion motion;
}

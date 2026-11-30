package mchorse.bbs_mod.cubic.jem;

import java.util.HashMap;
import java.util.Map;

public class CemVanillaSeed
{
    public static class Part
    {
        public float tx, ty, tz;

        public float ax, ay, az;

        public float rx, ry, rz;

        public float sx, sy, sz;
        public boolean visible;
    }

    private final Map<String, Part> parts = new HashMap<>();

    public Part part(String name)
    {
        return this.parts.computeIfAbsent(name, (key) -> new Part());
    }

    public Part get(String name)
    {
        return this.parts.get(name);
    }
}

package mchorse.bbs_mod.graphics.lights;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class LightManager
{
    public static final int MAX_LIGHTS = 256;

    private static final List<Light> LIGHTS = new ArrayList<>();

    private LightManager()
    {}

    public static void beginFrame()
    {
        LIGHTS.clear();
    }

    public static void submit(Light light)
    {
        if (LIGHTS.size() < MAX_LIGHTS)
        {
            LIGHTS.add(light);
        }
    }

    public static List<Light> lights()
    {
        return Collections.unmodifiableList(LIGHTS);
    }
}

package org.qualet.irl.light.shadow;

public interface ShadowBakeProbe
{
    void section(String name);

    void counter(String key, int amount);

    default boolean detailedTimings()
    {
        return false;
    }
}

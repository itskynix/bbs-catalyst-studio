package org.qualet.irl.light.shadow;

public record CasterRevision(boolean known, long transform, long pose, long morph,
                             long geometry, long material, long resources)
{
    public static final CasterRevision UNKNOWN = new CasterRevision(false, 0, 0, 0, 0, 0, 0);
}

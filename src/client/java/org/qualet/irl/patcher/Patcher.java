package org.qualet.irl.patcher;

public final class Patcher
{
    private static volatile PatcherHost host;

    private Patcher()
    {}

    public static void install(PatcherHost h)
    {
        host = h;
    }

    public static PatcherHost host()
    {
        PatcherHost h = host;
        if (h == null)
        {
            throw new IllegalStateException("PatcherHost not installed — call Patcher.install(...) at mod init");
        }
        return h;
    }
}

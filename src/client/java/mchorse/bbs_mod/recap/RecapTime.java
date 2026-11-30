package mchorse.bbs_mod.recap;

import java.util.Locale;

public final class RecapTime
{
    private RecapTime()
    {}

    public static String format(int ticks)
    {
        int seconds = Math.max(0, ticks) / 20;
        int hours = seconds / 3600;
        int minutes = (seconds / 60) % 60;
        int rest = seconds % 60;

        return hours > 0
            ? String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, rest)
            : String.format(Locale.ROOT, "%02d:%02d", minutes, rest);
    }

    public static String formatWithTicks(int ticks)
    {
        return format(ticks) + String.format(Locale.ROOT, ".%02d", Math.max(0, ticks) % 20);
    }
}

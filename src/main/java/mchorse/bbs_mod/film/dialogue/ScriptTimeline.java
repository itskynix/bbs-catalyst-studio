package mchorse.bbs_mod.film.dialogue;

import mchorse.bbs_mod.camera.clips.misc.DialogueClip;
import mchorse.bbs_mod.film.dialogue.ScriptParser.Entry;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ScriptTimeline
{
    private static final int[] COLORS = {0x65f9ff, 0xffd170, 0xc9acff, 0x98e991, 0xff8589, 0x8bbcff, 0xffaade};

    public static int color(Map<String, Integer> colors, String speaker)
    {
        String name = ScriptParser.normalize(speaker);

        return colors.computeIfAbsent(name, key -> COLORS[colors.size() % COLORS.length]);
    }

    public static List<DialogueClip> build(List<Entry> entries, int cursor, int layer, int speed, int gap, Map<String, Integer> colors)
    {
        List<DialogueClip> clips = new ArrayList<>();
        List<Integer> ends = new ArrayList<>();
        long position = cursor;

        for (Entry entry : entries)
        {
            if (entry.review || entry.skipped || entry.line.isBlank())
            {
                continue;
            }

            long start = entry.start >= 0 ? (long) cursor + entry.start : position;
            int duration = entry.length(speed);
            if (start < 0 || duration < 1 || start + duration > Integer.MAX_VALUE || entry.line.length() > 10000 || entry.note.length() > 10000)
            {
                throw new IllegalArgumentException();
            }

            int lane = 0;
            while (lane < ends.size() && ends.get(lane) > start)
            {
                lane++;
            }

            if (lane == ends.size())
            {
                ends.add(0);
            }
            ends.set(lane, (int) start + duration);

            DialogueClip cue = new DialogueClip();

            cue.tick.set((int) start);
            cue.duration.set(duration);
            cue.layer.set(Math.addExact(layer, lane));
            cue.speaker.set(entry.speaker.strip());
            cue.actor.set(entry.actor.strip());
            cue.line.set(entry.line.strip());
            cue.note.set(entry.note.strip());
            cue.accent.set(color(colors, entry.speaker));
            clips.add(cue);
            position = start + duration + gap;
        }

        return clips;
    }
}

package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.core.ValuePlacement;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class DialogueClip extends CameraClip
{
    private static final Comparator<DialogueClip> ORDER = Comparator.comparingInt((DialogueClip clip) -> clip.tick.get()).thenComparingInt(clip -> clip.layer.get());

    public final ValueString speaker = new ValueString("speaker", "");
    public final ValueString actor = new ValueString("actor", "");
    public final ValueString line = new ValueString("line", "");
    public final ValueString note = new ValueString("note", "");
    public final ValueBoolean recording = new ValueBoolean("recording", true);
    public final ValueBoolean showNote = new ValueBoolean("showNote", true);
    public final ValueBoolean showNext = new ValueBoolean("showNext", true);
    public final ValueInt accent = new ValueInt("accent", 0x65f9ff).color();
    public final ValuePlacement placement = new ValuePlacement("placement", defaultPlacement());

    public DialogueClip()
    {
        this.add(this.speaker);
        this.add(this.actor);
        this.add(this.line);
        this.add(this.note);
        this.add(this.recording);
        this.add(this.showNote);
        this.add(this.showNext);
        this.add(this.accent);
        this.add(this.placement);
    }

    public static Placement defaultPlacement()
    {
        Placement result = new Placement();

        result.windowY = result.anchorY = 1F;

        return result;
    }

    public record Cues(List<DialogueClip> active, DialogueClip next)
    {}

    public static Cues at(List<Clip> clips, int tick, boolean recording)
    {
        List<DialogueClip> active = null;
        DialogueClip next = null;

        for (Clip item : clips)
        {
            if (!(item instanceof DialogueClip cue) || !cue.enabled.get() || recording && !cue.recording.get() || cue.line.get().isBlank())
            {
                continue;
            }

            if (cue.isInside(tick))
            {
                if (active == null)
                {
                    active = new ArrayList<>();
                }

                active.add(cue);
            }
            else if (cue.tick.get() > tick && (next == null || ORDER.compare(cue, next) < 0))
            {
                next = cue;
            }
        }

        if (active == null)
        {
            return next != null && next.showNext.get() && next.tick.get() - tick <= 100 ? new Cues(List.of(), next) : null;
        }

        active.sort(ORDER);

        return new Cues(active, next);
    }

    @Override
    public OverlapKind overlapKind()
    {
        return OverlapKind.NONE;
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {}

    @Override
    protected Clip create()
    {
        return new DialogueClip();
    }
}

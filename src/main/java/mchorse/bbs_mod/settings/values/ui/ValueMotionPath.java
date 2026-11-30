package mchorse.bbs_mod.settings.values.ui;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

public class ValueMotionPath extends ValueGroup
{
    public final ValueBoolean enabled = new ValueBoolean("enabled", false);

    public final ValueInt color = new ValueInt("color", 0xff45c8ff);
    public final ValueFloat width = new ValueFloat("width", 0.05F, 0.005F, 0.5F);

    public final ValueBoolean frames = new ValueBoolean("frames", true);
    public final ValueFloat frameSize = new ValueFloat("frame_size", 0.03F, 0.005F, 0.5F);

    public final ValueBoolean keyframes = new ValueBoolean("keyframes", true);
    public final ValueFloat keyframeSize = new ValueFloat("keyframe_size", 0.055F, 0.005F, 0.5F);
    public final ValueInt keyframeColor = new ValueInt("keyframe_color", 0xffffffff);

    public final ValueBoolean current = new ValueBoolean("current", true);
    public final ValueFloat currentSize = new ValueFloat("current_size", 0.075F, 0.005F, 0.5F);
    public final ValueInt currentColor = new ValueInt("current_color", 0xffff9e3d);

    public final ValueBoolean gradient = new ValueBoolean("gradient", true);
    public final ValueInt pastColor = new ValueInt("past_color", 0xff1b3a52);
    public final ValueInt futureColor = new ValueInt("future_color", 0xffe6f6ff);

    public final ValueBoolean aroundCurrent = new ValueBoolean("around_current", false);
    public final ValueInt before = new ValueInt("before", 20, 1, 1000);
    public final ValueInt after = new ValueInt("after", 20, 1, 1000);

    public ValueMotionPath(String id)
    {
        super(id);

        this.add(this.enabled);
        this.add(this.color);
        this.add(this.width);
        this.add(this.frames);
        this.add(this.frameSize);
        this.add(this.keyframes);
        this.add(this.keyframeSize);
        this.add(this.keyframeColor);
        this.add(this.current);
        this.add(this.currentSize);
        this.add(this.currentColor);
        this.add(this.gradient);
        this.add(this.pastColor);
        this.add(this.futureColor);
        this.add(this.aroundCurrent);
        this.add(this.before);
        this.add(this.after);
    }
}

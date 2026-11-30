package qualet.irlite.client.ui.replays;

import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIFloatKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import qualet.irlite.client.ui.forms.editors.panels.IrliteTrackpads;

public final class UILightFloatKeyframeFactory extends UIFloatKeyframeFactory
{
    private final LightKeyframeRanges.Range range;

    public UILightFloatKeyframeFactory(Keyframe<Float> keyframe, UIKeyframes editor, LightKeyframeRanges.Range range)
    {
        super(keyframe, editor);
        this.range = range;

        UITrackpad previous = this.value;
        this.value = IrliteTrackpads.create((v) ->
        {
            Keyframe<Float> target = this.getEditTarget();
            this.setKeyframeValue(target, v);
            this.editor.getGraph().setValue(target.getValue(), true, true);
        }, range.min(), range.max());
        this.value.setValue(keyframe.getValue());
        this.scroll.addBefore(previous, this.value);
        previous.removeFromParent();
    }

    @Override
    protected void setKeyframeValue(Keyframe<Float> keyframe, double value)
    {
        super.setKeyframeValue(keyframe, this.range.clamp(value));
    }
}

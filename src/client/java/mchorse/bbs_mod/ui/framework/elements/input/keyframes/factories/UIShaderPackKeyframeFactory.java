package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.ui.film.shadergraph.UIShaderPacks;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

public class UIShaderPackKeyframeFactory extends UIKeyframeFactory<String>
{
    private final UIButton pick;

    public UIShaderPackKeyframeFactory(Keyframe<String> keyframe, UIKeyframes editor)
    {
        super(keyframe, editor);

        this.pick = new UIButton(UIShaderPacks.label(keyframe.getValue()), (b) -> UIShaderPacks.pick(this.getContext(), (pack) ->
        {
            this.setValue(pack);
            this.updateLabel();
        }));

        this.updateLabel();
        this.scroll.add(this.pick);
    }

    private void updateLabel()
    {
        this.pick.label = UIShaderPacks.label(this.keyframe.getValue());
        this.pick.tooltip(this.pick.label);
    }

    @Override
    public void update()
    {
        super.update();

        this.updateLabel();
    }
}

package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.utils.UIBezierHandles;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

public class UIWeatherKeyframeFactory extends UIKeyframeFactory<Double>
{
    private static final String[] NAMES = {"clear", "rain", "storm"};
    private static final Icon[] ICONS = {Icons.SUN, Icons.DROP, Icons.CLIP_SCREEN_SHAKE};

    private final UIButton pick;
    private final UIBezierHandles handles;

    private static IKey label(int index)
    {
        return L10n.lang("bbs.ui.camera.panels.curves.weather." + NAMES[index]);
    }

    private static int index(Double value)
    {
        return value == null ? 0 : (int) Math.min(Math.max(Math.round(value), 0L), NAMES.length - 1L);
    }

    public UIWeatherKeyframeFactory(Keyframe<Double> keyframe, UIKeyframes editor)
    {
        super(keyframe, editor);

        this.pick = new UIButton(label(index(keyframe.getValue())), (b) -> this.getContext().replaceContextMenu((menu) ->
        {
            for (int i = 0; i < NAMES.length; i++)
            {
                double value = i;

                menu.action(ICONS[i], label(i), () ->
                {
                    this.setValue(value);
                    this.updateLabel();
                });
            }
        }));
        this.handles = new UIBezierHandles(keyframe);

        this.scroll.add(this.pick, this.handles.createColumn());
    }

    private void updateLabel()
    {
        this.pick.label = label(index(this.getDisplayValue()));
    }

    @Override
    public void render(UIContext context)
    {
        this.updateLabel();

        super.render(context);

        context.batcher.icon(Icons.MOVE_DOWN, this.pick.area.ex() - 12, this.pick.area.my(), 0.5F, 0.5F);
    }

    @Override
    public void update()
    {
        super.update();

        this.updateLabel();
        this.handles.update();
    }
}

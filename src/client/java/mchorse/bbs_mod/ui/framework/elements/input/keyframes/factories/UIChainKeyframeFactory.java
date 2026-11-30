package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.cubic.chains.ChainControl;
import mchorse.bbs_mod.cubic.chains.ChainControls;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.FormBone;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditorUtils;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public abstract class UIChainKeyframeFactory <C extends ChainControl<C>, S extends ChainControls<C, S>> extends UIKeyframeFactory<S>
{
    public UIStringList chains;

    private final List<UIElement> inputs = new ArrayList<>();

    protected ModelForm form;
    protected String selected = "";

    private boolean syncing;

    public UIChainKeyframeFactory(Keyframe<S> keyframe, UIKeyframes editor)
    {
        super(keyframe, editor);

        UIKeyframeSheet sheet = editor.getGraph().getSheet(keyframe);

        if (sheet != null && sheet.form instanceof ModelForm modelForm)
        {
            this.form = modelForm;
        }

        this.chains = new UIStringList((l) ->
        {
            this.selected = l.isEmpty() ? "" : l.get(0);
            this.display();
        });
        this.chains.background().h(UIConstants.LIST_ITEM_HEIGHT * 6).expand();
    }

    protected <T extends UIElement> T input(T element)
    {
        this.inputs.add(element);

        return element;
    }

    protected void setup(UIElement... rows)
    {
        this.fillChains();

        UIElement column = UI.column(this.chains);

        column.add(rows);
        this.scroll.add(column.expand());

        this.display();
    }

    protected abstract boolean hasChain(FormBone bone);

    protected abstract void sync(C control);

    protected abstract C configControl(String bone);

    private void fillChains()
    {
        List<String> bones = new ArrayList<>();

        if (this.form != null)
        {
            for (BaseValue value : this.form.bones.getAll())
            {
                if (value instanceof FormBone bone && this.hasChain(bone))
                {
                    bones.add(bone.getId());
                }
            }
        }

        Collections.sort(bones);
        this.chains.setList(bones);

        if (!bones.isEmpty())
        {
            this.selected = bones.get(0);
            this.chains.setCurrentScroll(this.selected);
        }
    }

    private void display()
    {
        boolean has = !this.selected.isEmpty();

        for (UIElement input : this.inputs)
        {
            input.setEnabled(has);
        }

        if (!has)
        {
            return;
        }

        C control = this.displayControl(this.selected);

        this.syncing = true;

        try
        {
            this.sync(control);
        }
        finally
        {
            this.syncing = false;
        }
    }

    private C displayControl(String bone)
    {
        S controls = this.keyframe.getValue();

        if (controls != null && controls.controls.containsKey(bone))
        {
            return controls.controls.get(bone);
        }

        return this.configControl(bone);
    }

    protected void edit(Consumer<C> consumer)
    {
        if (this.syncing || this.selected.isEmpty())
        {
            return;
        }

        UIReplaysEditorUtils.forEachSelectedKeyframe(this.editor, this.keyframe, (selected) ->
        {
            S controls = (S) selected.getValue();

            selected.preNotify();

            boolean fresh = !controls.controls.containsKey(this.selected);
            C control = controls.get(this.selected);

            if (fresh)
            {
                control.copy(this.configControl(this.selected));
            }

            consumer.accept(control);

            selected.postNotify();
        });
    }
}

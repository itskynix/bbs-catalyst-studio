package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utils.bones.UIBoneScope;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditorUtils;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.pose.BoneMask;
import mchorse.bbs_mod.utils.pose.SlicePose;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.function.Consumer;

public class UISlicePoseKeyframeFactory extends UIKeyframeFactory<SlicePose>
{
    public UIToggle enabled;
    public UIToggle invert;
    public UISliceTransforms transform;
    public UIBoneScope bones;

    public UISlicePoseKeyframeFactory(Keyframe<SlicePose> keyframe, UIKeyframes editor)
    {
        super(keyframe, editor);

        SlicePose pose = keyframe.getValue();

        this.enabled = new UIToggle(UIKeys.FORMS_EDITORS_MASK_SLICE_ENABLED, (b) -> this.applyFlags((p) -> p.enabled = b.getValue()));
        this.enabled.setValue(pose.enabled);
        this.invert = new UIToggle(UIKeys.FORMS_EDITORS_MASK_SLICE_INVERT, (b) -> this.applyFlags((p) -> p.invert = b.getValue()));
        this.invert.setValue(pose.invert);

        this.transform = new UISliceTransforms(this);
        this.transform.noScale();
        this.transform.enableHotkeys();
        this.transform.setTransform(pose);

        this.bones = new UIBoneScope(() -> this.keyframe.getValue().bones, (edit) ->
        {
            BoneMask result = this.keyframe.getValue().bones.copy();

            edit.accept(result);
            this.applyFlags((p) -> p.bones.copy(result));
        });

        UIKeyframeSheet sheet = editor.getGraph().getSheet(keyframe);
        ModelInstance model = sheet != null && FormUtils.getForm(sheet.property) instanceof ModelForm modelForm ? ModelFormRenderer.getModel(modelForm) : null;

        this.bones.fill(model == null ? null : model.model);

        this.scroll.add(
            this.enabled,
            this.invert,
            this.bones,
            UI.label(UIKeys.FORMS_EDITORS_MASK_SLICE_PLANE).marginTop(6),
            this.transform,
            new UIText(UIKeys.FORMS_EDITORS_MASK_SLICE_NOTE).padding(0, 0).lineHeight(10)
        );
    }

    private void applyFlags(Consumer<SlicePose> consumer)
    {
        UIReplaysEditorUtils.forEachSelectedKeyframe(this.editor, this.keyframe, (selected) ->
        {
            selected.preNotify();
            consumer.accept((SlicePose) selected.getValue());
            selected.postNotify();
        });
    }

    public static class UISliceTransforms extends UIKeyframePropTransform
    {
        private final UISlicePoseKeyframeFactory editor;

        public UISliceTransforms(UISlicePoseKeyframeFactory editor)
        {
            this.editor = editor;
        }

        @Override
        protected UIKeyframes getKeyframes()
        {
            return this.editor.editor;
        }

        @Override
        protected void applyToSelection(Consumer<Transform> consumer)
        {
            UIReplaysEditorUtils.forEachSelectedKeyframe(this.editor.editor, this.editor.keyframe, (selected) ->
            {
                selected.preNotify();
                consumer.accept((Transform) selected.getValue());
                selected.postNotify();
            });
        }

        @Override
        protected Transform getAutoKeyTransform(float tick)
        {
            UIKeyframeSheet sheet = this.editor.editor.getGraph().getSheet(this.editor.keyframe);
            Keyframe<SlicePose> target = sheet == null ? null : sheet.ensureKeyframe(tick);

            return target == null ? null : target.getValue();
        }
    }
}

package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.utils.Gizmo;

public record ModelSlotTarget(String bone, ModelSlotKind kind, UIPropTransform editor, Runnable apply, Gizmo.HandleMask mask, int cube)
{
    public ModelSlotTarget(String bone, ModelSlotKind kind, UIPropTransform editor)
    {
        this(bone, kind, editor, null, null, -1);
    }

    public ModelSlotTarget(String bone, ModelSlotKind kind, UIPropTransform editor, Runnable apply)
    {
        this(bone, kind, editor, apply, null, -1);
    }

    public ModelSlotTarget(String bone, ModelSlotKind kind, UIPropTransform editor, Runnable apply, Gizmo.HandleMask mask)
    {
        this(bone, kind, editor, apply, mask, -1);
    }
}

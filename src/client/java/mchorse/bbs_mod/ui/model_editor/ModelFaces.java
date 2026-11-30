package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.cubic.data.model.CubeFace;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.List;

public final class ModelFaces
{
    public static final List<CubeFace> ALL = List.of(CubeFace.values());

    private static final Icon[] ICONS = {Icons.FORWARD, Icons.BACKWARD, Icons.ARROW_RIGHT, Icons.ARROW_LEFT, Icons.ARROW_UP, Icons.ARROW_DOWN};
    private static final IKey[] LABELS = {
        UIKeys.MODEL_EDITOR_FACE_FRONT, UIKeys.MODEL_EDITOR_FACE_BACK, UIKeys.MODEL_EDITOR_FACE_RIGHT,
        UIKeys.MODEL_EDITOR_FACE_LEFT, UIKeys.MODEL_EDITOR_FACE_TOP, UIKeys.MODEL_EDITOR_FACE_BOTTOM
    };

    private ModelFaces()
    {}

    public static Icon icon(CubeFace face)
    {
        return ICONS[face.ordinal()];
    }

    public static IKey label(CubeFace face)
    {
        return LABELS[face.ordinal()];
    }

    public static Icon icon(String face)
    {
        CubeFace value = CubeFace.fromName(face);

        return value == null ? null : icon(value);
    }
}

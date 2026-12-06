package mchorse.bbs_mod.ui.model_editor.paint;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;

/**
 * Available pixel-painting tools in the Paint & Skin Editor.
 */
public enum PaintTool
{
    BRUSH(Icons.BRUSH, UIKeys.MODEL_EDITOR_PAINT_TOOL_BRUSH),
    ERASER(Icons.REMOVE, UIKeys.MODEL_EDITOR_PAINT_TOOL_ERASER),
    FILL(Icons.BUCKET, UIKeys.MODEL_EDITOR_PAINT_TOOL_FILL),
    EYEDROPPER(Icons.EYEDROPPER, UIKeys.MODEL_EDITOR_PAINT_TOOL_EYEDROPPER);

    public final Icon icon;
    public final IKey label;

    PaintTool(Icon icon, IKey label)
    {
        this.icon = icon;
        this.label = label;
    }
}

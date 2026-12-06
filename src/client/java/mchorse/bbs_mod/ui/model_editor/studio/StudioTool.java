package mchorse.bbs_mod.ui.model_editor.studio;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Axis;

import java.util.EnumSet;

/**
 * Active manipulation tool in the Blockbench-style model studio viewport.
 */
public enum StudioTool
{
    SELECT(Icons.MAIN_HANDLE, UIKeys.MODEL_EDITOR_STUDIO_TOOL_SELECT, null),
    MOVE(Icons.MOVE_TO, UIKeys.MODEL_EDITOR_STUDIO_TOOL_MOVE, Gizmo.HandleMask.of(
        EnumSet.of(Gizmo.Op.MOVE, Gizmo.Op.SCREEN),
        EnumSet.noneOf(Axis.class)
    )),
    RESIZE(Icons.SCALE, UIKeys.MODEL_EDITOR_STUDIO_TOOL_RESIZE, Gizmo.HandleMask.of(
        EnumSet.of(Gizmo.Op.SCALE, Gizmo.Op.SCALE_ALL),
        EnumSet.noneOf(Axis.class)
    )),
    ROTATE(Icons.REFRESH, UIKeys.MODEL_EDITOR_STUDIO_TOOL_ROTATE, Gizmo.HandleMask.of(
        EnumSet.of(Gizmo.Op.ROTATE, Gizmo.Op.VIEW, Gizmo.Op.TRACKBALL),
        EnumSet.allOf(Axis.class)
    )),
    PIVOT(Icons.SPHERE, UIKeys.MODEL_EDITOR_STUDIO_TOOL_PIVOT, Gizmo.HandleMask.of(
        EnumSet.of(Gizmo.Op.MOVE, Gizmo.Op.SCREEN),
        EnumSet.noneOf(Axis.class)
    ));

    public final Icon icon;
    public final IKey label;
    public final Gizmo.HandleMask cubeMask;
    public final Gizmo.HandleMask groupMask;

    StudioTool(Icon icon, IKey label, Gizmo.HandleMask mask)
    {
        this.icon = icon;
        this.label = label;
        this.cubeMask = mask;
        this.groupMask = mask;
    }

    public Gizmo.HandleMask maskFor(boolean isCube, boolean singleSelection)
    {
        if (this == SELECT)
        {
            return null;
        }

        if (!singleSelection)
        {
            return MOVE.cubeMask;
        }

        return isCube ? this.cubeMask : this.groupMask;
    }
}

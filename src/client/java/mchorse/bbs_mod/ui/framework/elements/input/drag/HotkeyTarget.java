package mchorse.bbs_mod.ui.framework.elements.input.drag;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.settings.values.ui.ValueOrder;
import mchorse.bbs_mod.utils.Axis;

import java.util.ArrayList;
import java.util.List;

public enum HotkeyTarget
{
    VIEW("view", null, true),
    SPHERE("sphere", null, true),
    SCREEN("screen", null, true),
    ALL("all", null, false),
    X("x", Axis.X, false),
    Y("y", Axis.Y, false),
    Z("z", Axis.Z, false);

    public final String token;
    public final Axis axis;
    public final boolean needsRay;

    HotkeyTarget(String token, Axis axis, boolean needsRay)
    {
        this.token = token;
        this.axis = axis;
        this.needsRay = needsRay;
    }

    public static HotkeyTarget byToken(String token)
    {
        for (HotkeyTarget target : values())
        {
            if (target.token.equals(token))
            {
                return target;
            }
        }

        return null;
    }

    public static List<HotkeyTarget> steps(TransformOp op, boolean ray)
    {
        ValueOrder order = op == TransformOp.TRANSLATE
            ? BBSSettings.translateHotkeyOrder
            : (op == TransformOp.SCALE ? BBSSettings.scaleHotkeyOrder : BBSSettings.rotateHotkeyOrder);

        List<HotkeyTarget> steps = new ArrayList<>();

        for (String token : order.get())
        {
            HotkeyTarget target = byToken(token);

            if (target == null || (target.needsRay && !ray))
            {
                continue;
            }

            steps.add(target);
        }

        return steps;
    }

    public static HotkeyTarget next(TransformOp op, boolean ray, HotkeyTarget current)
    {
        List<HotkeyTarget> steps = steps(op, ray);

        if (steps.isEmpty())
        {
            return X;
        }

        return steps.get((steps.indexOf(current) + 1) % steps.size());
    }
}

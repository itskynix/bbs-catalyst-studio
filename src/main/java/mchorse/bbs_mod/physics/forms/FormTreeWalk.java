package mchorse.bbs_mod.physics.forms;

import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.utils.StringUtils;
import java.util.function.Predicate;

public final class FormTreeWalk
{
    private FormTreeWalk()
    {}

    public static boolean any(Form form, Predicate<Form> predicate)
    {
        if (form == null)
        {
            return false;
        }

        if (predicate.test(form))
        {
            return true;
        }

        for (BodyPart part : form.parts.getAllTyped())
        {
            if (any(part.getForm(), predicate))
            {
                return true;
            }
        }

        return false;
    }

    public interface Visitor
    {
        boolean visit(Form form, String path, String anchor);
    }

    public static void walk(Form root, Visitor visitor)
    {
        walk(root, "", null, visitor);
    }

    public static void walk(Form root, String path, Visitor visitor)
    {
        walk(root, path, null, visitor);
    }

    private static void walk(Form form, String path, String anchor, Visitor visitor)
    {
        if (form == null || !visitor.visit(form, path, anchor))
        {
            return;
        }

        for (BodyPart part : form.parts.getAllTyped())
        {
            Form child = part.getForm();

            if (child == null)
            {
                continue;
            }

            String childAnchor = form instanceof ModelForm
                ? StringUtils.combinePaths(path, part.bone.get())
                : anchor;

            walk(child, StringUtils.combinePaths(path, part.getId()), childAnchor, visitor);
        }
    }
}

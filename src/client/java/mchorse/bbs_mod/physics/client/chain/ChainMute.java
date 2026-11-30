package mchorse.bbs_mod.physics.client.chain;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.physics.chain.FormChain;
import mchorse.bbs_mod.physics.chain.FormChains;

import java.util.List;
import java.util.Set;

public final class ChainMute
{
    private ChainMute()
    {}

    public static boolean claims(Form form, String root, String end, List<String> bones)
    {
        if (form == null)
        {
            return false;
        }

        FormChain chain = FormChains.get(form);

        if (!chain.enabled() || chain.bones().isEmpty())
        {
            return false;
        }

        Set<String> claimed = chain.bones();

        if (bones != null)
        {
            for (int i = 0; i < bones.size(); i++)
            {
                if (claimed.contains(bones.get(i)))
                {
                    return true;
                }
            }

            return false;
        }

        return claimed.contains(root) || (end != null && !end.isEmpty() && claimed.contains(end));
    }
}

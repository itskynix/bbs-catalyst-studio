package mchorse.bbs_mod.ui.utils.pose;

import mchorse.bbs_mod.BBSSettings;

import java.util.Collection;

public class PoseBones
{
    private PoseBones()
    {}

    public static boolean isHidden(Collection<String> disabledBones, String bone)
    {
        return disabledBones != null
            && !disabledBones.isEmpty()
            && !BBSSettings.poseShowDisabledBones.get()
            && disabledBones.contains(bone);
    }
}

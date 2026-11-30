package mchorse.bbs_mod.physics.forms;

import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.misc.ValueVector4f;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;

public interface ITexturedForm
{
    ValueLink getTexture();

    ValueColor getColor();

    ValueBoolean getLinear();

    ValueBoolean getMipmap();

    ValueBoolean getShading();

    ValueVector4f getCrop();
}

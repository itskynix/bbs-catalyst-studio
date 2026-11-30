package mchorse.bbs_mod.cubic.chains;

import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.utils.interps.IInterp;

public abstract class ChainControl <C extends ChainControl<C>> implements IMapSerializable
{
    public abstract void identity();

    public abstract C copy();

    public abstract void copy(C other);

    public abstract boolean isDefault();

    public abstract void lerp(C preA, C a, C b, C postB, IInterp interp, float x);

    public abstract void autoLerp(C preA, C a, C b, C postB, float pt, float at, float bt, float qt, boolean clamped, float x);
}

package mchorse.bbs_mod.l10n.keys;

import java.util.List;

public interface IKey
{
    public static final IKey EMPTY = new StringKey("");

    public static IKey raw(String string)
    {
        return new StringKey(string);
    }

    public static IKey constant(String string)
    {
        return new StringKey(string);
    }

    public static IKey comp(List<IKey> keys)
    {
        return new CompoundKey(keys);
    }

    public String get();

    public default IKey format(Object... args)
    {
        return new FormatKey(this, args);
    }
}
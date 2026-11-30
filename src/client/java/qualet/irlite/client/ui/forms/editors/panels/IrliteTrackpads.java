package qualet.irlite.client.ui.forms.editors.panels;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.function.Consumer;

import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import net.fabricmc.loader.api.FabricLoader;

public final class IrliteTrackpads
{
    private static final Constructor<?> ADAPTER_CTOR = resolveAdapter();

    private static final Method LIMIT = resolveLimit();

    private IrliteTrackpads()
    {
    }

    private static Constructor<?> resolveAdapter()
    {
        if (!FabricLoader.getInstance().isModLoaded("refreshedui"))
        {
            return null;
        }

        try
        {
            Class<?> adapter = Class.forName("org.qualet.refreshedui.client.ui.UISliderTrackpadAdapter");

            return adapter.getDeclaredConstructor(Consumer.class);
        }
        catch (Throwable ignored)
        {
            return null;
        }
    }

    private static Method resolveLimit()
    {
        try
        {
            return UITrackpad.class.getMethod("limit", double.class, double.class);
        }
        catch (Throwable ignored)
        {
            return null;
        }
    }

    public static UITrackpad create(Consumer<Double> callback)
    {
        if (ADAPTER_CTOR != null)
        {
            try
            {
                return (UITrackpad) ADAPTER_CTOR.newInstance(callback);
            }
            catch (Throwable ignored)
            {
            }
        }

        return new UITrackpad(callback);
    }

    public static UITrackpad create(Consumer<Double> callback, double min, double max)
    {
        UITrackpad trackpad = create(callback);

        if (LIMIT != null)
        {
            try
            {
                LIMIT.invoke(trackpad, min, max);
            }
            catch (Throwable ignored)
            {
            }
        }

        return trackpad;
    }
}

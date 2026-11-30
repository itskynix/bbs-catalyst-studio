package mchorse.bbs_mod.forms.structure;

import net.minecraft.client.texture.Sprite;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

public class SodiumSpriteHook
{
    private static MethodHandle markSpriteActive;
    private static Object instance;
    private static boolean resolved;

    private static void resolve()
    {
        resolved = true;

        MethodHandles.Lookup lookup = MethodHandles.lookup();

        try
        {
            Class<?> util = Class.forName("me.jellysquid.mods.sodium.client.render.texture.SpriteUtil");

            markSpriteActive = lookup.findStatic(util, "markSpriteActive", MethodType.methodType(void.class, Sprite.class));

            return;
        }
        catch (Throwable ignored)
        {}

        try
        {
            Class<?> util = Class.forName("net.caffeinemc.mods.sodium.api.texture.SpriteUtil");

            instance = util.getField("INSTANCE").get(null);
            markSpriteActive = lookup.findVirtual(util, "markSpriteActive", MethodType.methodType(void.class, Sprite.class));
        }
        catch (Throwable ignored)
        {}
    }

    public static void markActive(Iterable<Sprite> sprites)
    {
        if (!resolved)
        {
            resolve();
        }

        if (markSpriteActive == null)
        {
            return;
        }

        try
        {
            if (instance == null)
            {
                for (Sprite sprite : sprites)
                {
                    markSpriteActive.invoke(sprite);
                }
            }
            else
            {
                for (Sprite sprite : sprites)
                {
                    markSpriteActive.invoke(instance, sprite);
                }
            }
        }
        catch (Throwable e)
        {
            markSpriteActive = null;
        }
    }
}

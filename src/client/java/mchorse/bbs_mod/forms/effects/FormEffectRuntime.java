package mchorse.bbs_mod.forms.effects;

import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.List;

public class FormEffectRuntime
{
    public static void applyTransform(Form form, FormRenderingContext context)
    {
        if (form.effects.isEmpty())
        {
            return;
        }

        float clock = context.entity == null ? System.nanoTime() / 1_000_000_000F : seconds(context);

        for (FormEffect effect : form.effects.active(FormEffect.class))
        {
            effect.setStrength(strength(effect, context));

            if (effect instanceof GlintEffect glint)
            {
                glint.setTime(clock);
            }
        }

        List<ShakeEffect> shakes = form.effects.active(ShakeEffect.class);

        if (shakes.isEmpty())
        {
            return;
        }

        float seconds = seconds(context);
        Transform transform = new Transform();
        boolean any = false;

        for (ShakeEffect shake : shakes)
        {
            float strength = strength(shake, context);

            if (strength > 0F)
            {
                shake.apply(transform, seconds, strength);
                any = true;
            }
        }

        if (!any)
        {
            return;
        }

        MatrixStackUtils.applyTransform(context.stack, transform);

        if (context.world != null)
        {
            MatrixStackUtils.applyTransform(context.world, transform);
        }
    }

    public static float seconds(FormRenderingContext context)
    {
        IEntity entity = context.entity;

        return entity == null ? 0F : (entity.getAge() + context.transition) / 20F;
    }

    public static float strength(FormEffect effect, FormRenderingContext context)
    {
        if (!effect.isActive())
        {
            return 0F;
        }

        FormDriver driver = effect.driver;

        if (!driver.isActive())
        {
            return effect.power.get();
        }

        return effect.power.get() * driver.shape(raw(driver, context));
    }

    private static float raw(FormDriver driver, FormRenderingContext context)
    {
        IEntity entity = context.entity;

        if (entity == null)
        {
            return 0F;
        }

        float range = driver.range.get();

        if (driver.source.get() == FormDriver.SPEED)
        {
            double dx = entity.getX() - entity.getPrevX();
            double dy = entity.getY() - entity.getPrevY();
            double dz = entity.getZ() - entity.getPrevZ();
            double speed = Math.sqrt(dx * dx + dy * dy + dz * dz) * 20D;

            return (float) Math.min(1D, speed / range);
        }

        if (driver.source.get() == FormDriver.DISTANCE)
        {
            double x = Lerps.lerp(entity.getPrevX(), entity.getX(), context.transition);
            double y = Lerps.lerp(entity.getPrevY(), entity.getY(), context.transition);
            double z = Lerps.lerp(entity.getPrevZ(), entity.getZ(), context.transition);
            double distance = context.camera.position.distance(x, y, z);

            return (float) Math.max(0D, Math.min(1D, 1D - distance / range));
        }

        return 0F;
    }
}

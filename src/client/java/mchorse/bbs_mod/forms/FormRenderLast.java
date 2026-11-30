package mchorse.bbs_mod.forms;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

public class FormRenderLast
{
    private static final List<Frame> postponed = new ArrayList<>();
    private static boolean active;

    public static boolean isActive()
    {
        return active && !BBSRendering.isIrisShadowPass();
    }

    public static boolean open()
    {
        if (active)
        {
            return false;
        }

        active = true;

        return true;
    }

    public static void close(boolean opened)
    {
        if (!opened)
        {
            return;
        }

        active = false;

        flush();
    }

    public static boolean suspend()
    {
        boolean wasActive = active;

        active = false;

        return wasActive;
    }

    public static void restore(boolean wasActive)
    {
        active = wasActive;
    }

    public static boolean postpone(Form form, FormRenderingContext context)
    {
        if (form == null || !form.renderLast.get() || !isActive() || context.isPicking())
        {
            return false;
        }

        postponed.add(new Frame(form, context));

        return true;
    }

    private static void flush()
    {
        if (postponed.isEmpty())
        {
            return;
        }

        List<Frame> forms = new ArrayList<>(postponed);

        postponed.clear();

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();

        for (Frame form : forms)
        {
            form.render();
        }

        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
    }

    static class Frame
    {
        private final Form form;
        private final FormRenderType type;
        private final IEntity entity;
        private final Matrix4f position;
        private final Matrix3f normal;
        private final Matrix4f worldPosition;
        private final Matrix3f worldNormal;
        private final int light;
        private final int overlay;
        private final int color;
        private final float transition;
        private final Camera camera = new Camera();

        Frame(Form form, FormRenderingContext context)
        {
            MatrixStack.Entry entry = context.stack.peek();
            MatrixStack.Entry world = context.world == null ? null : context.world.peek();

            this.form = form;
            this.type = context.type;
            this.entity = context.entity;
            this.position = new Matrix4f(entry.getPositionMatrix());
            this.normal = new Matrix3f(entry.getNormalMatrix());
            this.worldPosition = world == null ? null : new Matrix4f(world.getPositionMatrix());
            this.worldNormal = world == null ? null : new Matrix3f(world.getNormalMatrix());
            this.light = context.light;
            this.overlay = context.overlay;
            this.color = context.color;
            this.transition = context.transition;
            this.camera.copy(context.camera);
        }

        void render()
        {
            MatrixStack stack = new MatrixStack();

            stack.peek().getPositionMatrix().set(this.position);
            stack.peek().getNormalMatrix().set(this.normal);

            FormRenderingContext context = new FormRenderingContext()
                .set(this.type, this.entity, stack, this.light, this.overlay, this.transition)
                .camera(this.camera)
                .color(this.color);

            if (this.worldPosition != null)
            {
                context.world.peek().getPositionMatrix().set(this.worldPosition);
                context.world.peek().getNormalMatrix().set(this.worldNormal);
            }

            FormUtilsClient.render(this.form, context);
        }
    }
}

package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.api.client.events.FormPoseEvents;
import mchorse.bbs_mod.api.client.render.RenderAttachment;
import java.util.IdentityHashMap;
import java.util.Map;

import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.forms.utils.FormIllusionValues;
import mchorse.bbs_mod.forms.renderers.utils.FormIllusions;
import org.joml.Vector3f;
import mchorse.bbs_mod.cubic.IBoneHierarchy;
import mchorse.bbs_mod.forms.FormMasking;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.effects.FormEffectRuntime;
import mchorse.bbs_mod.forms.effects.FormGlowRenderer;
import mchorse.bbs_mod.forms.effects.GlintCompositor;
import mchorse.bbs_mod.forms.effects.GlintEffect;
import mchorse.bbs_mod.forms.effects.GlowEffect;
import org.lwjgl.opengl.GL11;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.settings.values.core.ValueTransform;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.keys.KeyCodes;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.profiler.BBSProfiler;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Hand;
import org.joml.Vector3f;
import org.joml.Matrix4f;

import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

public abstract class FormRenderer <T extends Form>
{
    protected T form;
    private Map<RenderAttachment<?>, Object> attachments;

    @SuppressWarnings("unchecked")
    public <V> V getAttachment(RenderAttachment<V> key)
    {
        return this.attachments == null ? null : (V) this.attachments.get(key);
    }

    public <V> void setAttachment(RenderAttachment<V> key, V value)
    {
        if (value == null)
        {
            if (this.attachments != null) this.attachments.remove(key);
        }
        else
        {
            if (this.attachments == null) this.attachments = new IdentityHashMap<>();
            this.attachments.put(key, value);
        }
    }

    public FormRenderer(T form)
    {
        this.form = form;
    }

    public T getForm()
    {
        return this.form;
    }

    public List<String> getBones()
    {
        return Collections.emptyList();
    }

    public IBoneHierarchy getBoneHierarchy()
    {
        return null;
    }

    public final void renderUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        this.renderInUI(context, x1, y1, x2, y2);

        FontRenderer font = context.batcher.getFont();
        String name = this.form.name.get();

        if (!name.isEmpty())
        {
            name = font.limitToWidth(name, x2 - x1 - 3);

            int w = font.getWidth(name);

            context.batcher.textCard(name, (x2 + x1 - w) / 2, y1 + 6, Colors.WHITE, Colors.ACTIVE | Colors.A50);
        }

        int keybind = this.form.hotkey.get();

        if (keybind > 0)
        {
            name = KeyCodes.getName(keybind);
            name = font.limitToWidth(name, x2 - x1 - 3);

            int w = font.getWidth(name);

            context.batcher.textCard(name, (x2 + x1 - w) / 2, y2 - 6 - font.getHeight(), Colors.WHITE, Colors.A50);
        }
    }

    public final void renderPreview(UIContext context, int x1, int y1, int x2, int y2)
    {
        this.renderInUI(context, x1, y1, x2, y2);
    }

    protected abstract void renderInUI(UIContext context, int x1, int y1, int x2, int y2);

    public boolean renderArm(MatrixStack matrices, int light, AbstractClientPlayerEntity player, Hand hand)
    {
        return false;
    }

    public final void render(FormRenderingContext context)
    {
        if (!this.form.shaderShadow.get() && BBSRendering.isIrisShadowPass())
        {
            return;
        }

        BBSProfiler.count(BBSProfiler.Section.FORM_RENDER);

        this.form.applyStates(context.transition);

        int light = context.light;
        boolean visible = this.form.visible.get();
        boolean isPicking = context.isPicking();

        if (!visible || (isPicking && !this.form.pickable.get()))
        {
            this.form.unapplyStates();

            return;
        }

        context.stack.push();
        if (context.world != null)
        {
            context.world.push();
        }
        this.applyTransforms(context.stack, false, context.getTransition());
        if (context.world != null)
        {
            this.applyTransforms(context.world, false, context.getTransition());
        }

        FormEffectRuntime.applyTransform(this.form, context);

        float lf = 1F - MathUtils.clamp(this.form.lighting.get(), 0F, 1F);
        int u = context.light & '\uffff';
        int v = context.light >> 16 & '\uffff';

        u = (int) Lerps.lerp(u, LightmapTextureManager.MAX_BLOCK_LIGHT_COORDINATE, lf);
        context.light = u | v << 16;

        FormMasking.render(context, this.form, () ->
        {
            this.render3D(context);

            if (isPicking)
            {
                this.updateStencilMap(context);
            }

            this.renderBodyParts(context);

            if (!isPicking)
            {
                this.renderIllusions(context);
                this.renderGlow(context);
                this.renderGlint(context);
            }
        });

        context.stack.pop();
        if (context.world != null)
        {
            context.world.pop();
        }

        context.light = light;

        this.form.unapplyStates();
    }

    private void renderIllusions(FormRenderingContext context)
    {
        FormIllusionValues illusions = this.form.illusions;

        if (!illusions.isActive() || illusions.delay.get() > 0 || FormIllusions.isDrawing())
        {
            return;
        }

        List<FormIllusionValues.Placement> layout = illusions.layout();
        Transform step = illusions.offset.get();
        boolean cumulative = illusions.cumulative.get();
        float jitter = illusions.jitter.get();
        int color = context.color;
        long moment = System.nanoTime() / 45_000_000L;

        FormIllusions.begin();

        try
        {
            for (int n = 1; n <= layout.size(); n++)
            {
                float opacity = illusions.opacityOf(n);

                if (opacity <= 0.003F)
                {
                    continue;
                }

                FormIllusionValues.Placement place = layout.get(n - 1);

                context.stack.push();

                if (context.world != null)
                {
                    context.world.push();
                }

                this.illusionStep(context.stack, place, step, cumulative, jitter, n, moment);

                if (context.world != null)
                {
                    this.illusionStep(context.world, place, step, cumulative, jitter, n, moment);
                }

                context.color = Colors.mulA(color, opacity);

                this.render3D(context);
                this.renderBodyParts(context);

                context.stack.pop();

                if (context.world != null)
                {
                    context.world.pop();
                }
            }
        }
        finally
        {
            FormIllusions.end();
            context.color = color;
        }
    }

    private void renderGlow(FormRenderingContext context)
    {
        if (this.form.effects.isEmpty() || FormIllusions.isDrawing())
        {
            return;
        }

        List<GlowEffect> glows = this.form.effects.active(GlowEffect.class);

        if (glows.isEmpty() || BBSRendering.isIrisShadowPass())
        {
            return;
        }

        if (FormGlowRenderer.supported())
        {
            this.renderGlowBloom(context, glows);

            return;
        }

        int color = context.color;
        int light = context.light;
        float base = (color >>> 24) / 255F;

        FormIllusions.begin();

        try
        {
            for (GlowEffect glow : glows)
            {
                float strength = glow.getStrength() * glow.intensity.get();

                if (strength <= 0.003F)
                {
                    continue;
                }

                int layers = 4;
                float radius = glow.radius.get() / 300F;
                float height = this.form.hitboxHeight.get() * 0.5F;
                mchorse.bbs_mod.utils.colors.Color tint = glow.color.get();
                int rgb = (Math.round(tint.r * 255F) << 16) | (Math.round(tint.g * 255F) << 8) | Math.round(tint.b * 255F);

                context.light = LightmapTextureManager.MAX_LIGHT_COORDINATE;

                GL11.glCullFace(GL11.GL_FRONT);

                try
                {
                    for (int n = layers; n >= 1; n--)
                    {
                        float t = n / (float) layers;
                        float alpha = Math.min(1F, strength * 0.35F * (1.15F - t)) * base;
                        float scale = 1F + radius * t;

                        context.color = (Math.round(alpha * 255F) << 24) | rgb;

                        context.stack.push();
                        context.stack.translate(0F, height, 0F);
                        context.stack.scale(scale, scale, scale);
                        context.stack.translate(0F, -height, 0F);

                        if (context.world != null)
                        {
                            context.world.push();
                            context.world.translate(0F, height, 0F);
                            context.world.scale(scale, scale, scale);
                            context.world.translate(0F, -height, 0F);
                        }

                        this.render3D(context);
                        this.renderBodyParts(context);

                        context.stack.pop();

                        if (context.world != null)
                        {
                            context.world.pop();
                        }
                    }
                }
                finally
                {
                    GL11.glCullFace(GL11.GL_BACK);
                }
            }
        }
        finally
        {
            FormIllusions.end();
            context.color = color;
            context.light = light;
        }
    }

    private void renderGlint(FormRenderingContext context)
    {
        if (!(this.form instanceof mchorse.bbs_mod.forms.forms.ModelForm) || this.form.effects.isEmpty() || FormIllusions.isDrawing() || BBSRendering.isIrisShadowPass())
        {
            return;
        }

        List<GlintEffect> glints = this.form.effects.active(GlintEffect.class);

        if (glints.isEmpty())
        {
            return;
        }

        int color = context.color;
        int light = context.light;
        float base = (color >>> 24) / 255F;
        float height = this.form.hitboxHeight.get() * 0.5F;

        FormIllusions.begin();

        try
        {
            for (GlintEffect glint : glints)
            {
                float opacity = glint.getStrength();

                if (opacity <= 0.003F)
                {
                    continue;
                }

                GlintCompositor.begin(this.form, glint);

                try
                {
                    context.color = (Math.round(Math.min(1F, opacity) * base * 255F) << 24) | 0xFFFFFF;
                    context.light = LightmapTextureManager.MAX_LIGHT_COORDINATE;

                    context.stack.push();
                    context.stack.translate(0F, height, 0F);
                    context.stack.scale(1.003F, 1.003F, 1.003F);
                    context.stack.translate(0F, -height, 0F);

                    if (context.world != null)
                    {
                        context.world.push();
                        context.world.translate(0F, height, 0F);
                        context.world.scale(1.003F, 1.003F, 1.003F);
                        context.world.translate(0F, -height, 0F);
                    }

                    this.render3D(context);

                    context.stack.pop();

                    if (context.world != null)
                    {
                        context.world.pop();
                    }
                }
                finally
                {
                    GlintCompositor.end();
                }
            }
        }
        finally
        {
            FormIllusions.end();
            context.color = color;
            context.light = light;
        }
    }

    private void renderGlowBloom(FormRenderingContext context, List<GlowEffect> glows)
    {
        int color = context.color;
        int light = context.light;

        FormIllusions.begin();

        try
        {
            for (GlowEffect glow : glows)
            {
                float intensity = glow.getStrength() * glow.intensity.get();

                if (intensity <= 0.003F || glow.radius.get() <= 0.01F)
                {
                    continue;
                }

                FormGlowRenderer.State state = FormGlowRenderer.begin();

                if (state == null)
                {
                    continue;
                }

                try
                {
                    context.color = (color & 0xFF000000) | 0xFFFFFF;
                    context.light = LightmapTextureManager.MAX_LIGHT_COORDINATE;

                    this.render3D(context);
                    this.renderBodyParts(context);
                }
                catch (Throwable e)
                {
                    FormGlowRenderer.abort(state);

                    throw e;
                }

                FormGlowRenderer.end(state, glow.color.get(), intensity, glow.radius.get(), glow.mix.get());
            }
        }
        finally
        {
            FormIllusions.end();
            context.color = color;
            context.light = light;
        }
    }

    private void illusionStep(MatrixStack stack, FormIllusionValues.Placement place, Transform step, boolean cumulative, float jitter, int n, long moment)
    {
        stack.translate(place.position().x, place.position().y, place.position().z);

        if (place.turned())
        {
            Vector3f axis = place.axis() == 0 ? new Vector3f(1F, 0F, 0F) : place.axis() == 2 ? new Vector3f(0F, 0F, 1F) : new Vector3f(0F, 1F, 0F);

            stack.multiply(new org.joml.Quaternionf().fromAxisAngleRad(axis, place.angle()));
        }

        if (jitter > 0F)
        {
            stack.translate(FormIllusions.noise(n, 1, moment) * jitter, FormIllusions.noise(n, 2, moment) * jitter, FormIllusions.noise(n, 3, moment) * jitter);
        }

        Transform total = new Transform();
        int times = cumulative ? n : 1;

        total.translate.set(step.translate).mul(times);
        total.rotate.set(step.rotate).mul(times);
        total.scale.set((float) Math.pow(step.scale.x, times), (float) Math.pow(step.scale.y, times), (float) Math.pow(step.scale.z, times));

        MatrixStackUtils.applyTransform(stack, total);
    }

    protected void applyTransforms(MatrixStack stack, boolean origin, float transition)
    {
        Transform transform = this.createEvaluatedTransform(transition);

        if (origin)
        {
            stack.translate(transform.translate.x, transform.translate.y, transform.translate.z);
        }
        else
        {
            MatrixStackUtils.applyTransform(stack, transform);
        }
    }

    protected void applyTransforms(Matrix4f matrix, float transition)
    {
        matrix.mul(this.createEvaluatedTransform(transition).createMatrix());
    }

    public Transform createEvaluatedTransform(float transition)
    {
        Transform transform = this.createTransform();
        FormPoseEvents.TRANSFORM.invoker().apply(this.form, transform, transition);
        return transform;
    }

    public Transform createTransform()
    {
        this.form.syncOverlayTracks();
        Transform transform = new Transform();

        transform.copy(this.form.transform.get());
        this.applyTransform(transform, this.form.transformOverlay.get());

        for (ValueTransform t : this.form.additionalTransforms)
        {
            this.applyTransform(transform, t.get());
        }

        return transform;
    }

    private void applyTransform(Transform transform, Transform overlay)
    {
        transform.translate.add(overlay.translate);
        transform.scale.add(overlay.scale).sub(1, 1, 1);
        transform.addRotation(overlay);
    }

    public Vector3f getShadowDisplacement(IEntity entity, float transition)
    {
        MatrixStack stack = new MatrixStack();

        stack.push();
        this.applyTransforms(stack, false, transition);

        Vector3f displacement = stack.peek().getPositionMatrix().getTranslation(new Vector3f());

        stack.pop();

        return displacement;
    }

    protected Supplier<ShaderProgram> getShader(FormRenderingContext context, Supplier<ShaderProgram> normal, Supplier<ShaderProgram> picking)
    {
        if (context.isPicking())
        {
            this.setupTarget(context, picking.get());

            return picking;
        }

        return normal;
    }

    protected void setupTarget(FormRenderingContext context, ShaderProgram program)
    {
        GlUniform target = program.getUniform("Target");

        if (target != null)
        {
            int pickingIndex = context.getPickingIndex();

            target.set(pickingIndex);
        }
    }

    protected void updateStencilMap(FormRenderingContext context)
    {
        context.stencilMap.addPicking(this.form);
    }

    protected void render3D(FormRenderingContext context)
    {}

    public void renderBodyParts(FormRenderingContext context)
    {
        for (BodyPart part : this.form.parts.getAllTyped())
        {
            this.renderBodyPart(part, context);
        }
    }

    protected void renderBodyPart(BodyPart part, FormRenderingContext context)
    {
        IEntity oldEntity = context.entity;

        context.entity = part.getRenderEntity(oldEntity);

        if (part.getForm() != null)
        {
            context.stack.push();
            if (context.world != null)
            {
                context.world.push();
            }
            MatrixStackUtils.applyTransform(context.stack, part.transform.get());
            if (context.world != null)
            {
                MatrixStackUtils.applyTransform(context.world, part.transform.get());
            }

            FormUtilsClient.render(part.getForm(), context);

            context.stack.pop();
            if (context.world != null)
            {
                context.world.pop();
            }
        }

        context.entity = oldEntity;
    }

    public MatrixCache collectMatrices(IEntity entity, float transition)
    {
        BBSProfiler.count(BBSProfiler.Section.COLLECT_MATRICES);

        MatrixCache map = new MatrixCache();
        MatrixStack stack = new MatrixStack();

        this.collectMatrices(entity, stack, map, "", transition);

        return map;
    }

    public void collectMatrices(IEntity entity, MatrixStack stack, MatrixCache matrices, String prefix, float transition)
    {
        FormPoseEvents.PARENT_FRAME.invoker().capture(this.form, entity, stack.peek().getPositionMatrix(), prefix, transition);

        Matrix4f mm = new Matrix4f();
        Matrix4f oo = new Matrix4f();

        stack.push();
        this.applyTransforms(stack, true, transition);
        oo.set(stack.peek().getPositionMatrix());
        stack.pop();

        stack.push();
        this.applyTransforms(stack, false, transition);
        mm.set(stack.peek().getPositionMatrix());

        matrices.put(prefix, mm, oo);

        for (BodyPart part : this.form.parts.getAllTyped())
        {
            Form form = part.getForm();

            if (form != null)
            {
                stack.push();
                MatrixStackUtils.applyTransform(stack, part.transform.get());

                FormUtilsClient.getRenderer(form).collectMatrices(entity, stack, matrices, StringUtils.combinePaths(prefix, part.getId()), transition);

                stack.pop();
            }
        }

        stack.pop();
    }
}

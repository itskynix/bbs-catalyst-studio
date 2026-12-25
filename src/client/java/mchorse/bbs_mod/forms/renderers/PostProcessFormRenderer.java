package mchorse.bbs_mod.forms.renderers;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.camera.clips.fx.FxOverlay;
import mchorse.bbs_mod.camera.clips.fx.PostEffect;
import mchorse.bbs_mod.camera.clips.fx.PostEffectStack;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.forms.FormPortals;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.PostProcessForm;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.physics.forms.FormTreeWalk;
import mchorse.bbs_mod.shadergraph.ShaderGraphCode;
import mchorse.bbs_mod.shadergraph.ShaderGraphFrame;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.PostFxRenderer;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockPanel;
import mchorse.bbs_mod.utils.Bufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.FrustumIntersection;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.qualet.irl.light.shadow.ShadowBakeState;
import qualet.irlite.client.light.IRLightPositionResolver;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class PostProcessFormRenderer extends FormRenderer<PostProcessForm>
{
    private record Entry(PostProcessFormRenderer renderer, int priority, PostFxRenderer.Volume volume) {}

    private static final List<Entry> QUEUE = new ArrayList<>();
    private static final List<Entry> PENDING = new ArrayList<>();
    private static final List<PostFxRenderer.Volume> FLAT = new ArrayList<>();

    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final Matrix4f VIEW = new Matrix4f();

    private static final float GUIDE_R = 0.35F;
    private static final float GUIDE_G = 0.85F;
    private static final float GUIDE_B = 1F;

    public PostProcessFormRenderer(PostProcessForm form)
    {
        super(form);
    }

    public static void captureView(Matrix4f projection, Matrix4f view)
    {
        PROJECTION.set(projection);
        VIEW.set(view).setTranslation(0F, 0F, 0F);
    }

    public static Matrix4f getProjection()
    {
        return PROJECTION;
    }

    public static Matrix4f getView()
    {
        return VIEW;
    }

    public static void clearQueue()
    {
        QUEUE.clear();
    }

    public static void startFrame()
    {
        QUEUE.clear();
        QUEUE.addAll(PENDING);
        PENDING.clear();
    }

    private static boolean previewsWorld()
    {
        return UIScreen.getCurrentMenu() instanceof UIDashboard dashboard
            && dashboard.getPanels().panel instanceof UIModelBlockPanel panel
            && panel.isImmersiveEditing();
    }

    public static void collectUnbound()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.world == null)
        {
            return;
        }

        float transition = mc./*$ gtd*/getTickDelta()/**/;
        List<Map<String, IEntity>> scenes = new ArrayList<>();

        for (BaseFilmController controller : BBSModClient.getFilms().getControllers())
        {
            scenes.add(controller.getEntities());
        }

        if (UIScreen.getCurrentMenu() instanceof UIDashboard dashboard && dashboard.getPanels().panel instanceof UIFilmPanel panel && panel.getController() != null)
        {
            scenes.add(panel.getController().getEntities());
        }

        for (Map<String, IEntity> entities : scenes)
        {
            for (IEntity entity : new ArrayList<>(entities.values()))
            {
                collectUnbound(entity.getForm(), transition);
            }
        }

        for (ModelBlockEntity block : new ArrayList<>(BBSRendering.capturedModelBlocks))
        {
            if (!block.isRemoved() && block.getProperties().isEnabled())
            {
                collectUnbound(block.getProperties().getForm(), transition);
            }
        }
    }

    private static void collectUnbound(Form root, float transition)
    {
        if (root == null)
        {
            return;
        }

        FormTreeWalk.walk(root, (form, path, anchor) ->
        {
            if (!form.visible.get())
            {
                return false;
            }

            if (form instanceof PostProcessForm volume && volume.unbound.get() && FormUtilsClient.getRenderer(form) instanceof PostProcessFormRenderer renderer)
            {
                renderer.queue(QUEUE, null, transition);
            }

            return true;
        });
    }

    public static boolean wantsDepth()
    {
        for (Entry entry : QUEUE)
        {
            if (entry.volume.box() != null)
            {
                return true;
            }

            for (FxOverlay overlay : entry.volume.overlays())
            {
                if (overlay.graph == null ? overlay.params[10] > 0.5F : overlay.graph.code().depth())
                {
                    return true;
                }
            }
        }

        return false;
    }

    public static void flush()
    {
        if (QUEUE.isEmpty())
        {
            return;
        }

        QUEUE.sort(Comparator.comparingInt(Entry::priority));
        FLAT.clear();

        for (Entry entry : QUEUE)
        {
            PostFxRenderer.Volume volume = entry.volume;

            if (volume.box() == null || isOnScreen(volume.box()))
            {
                FLAT.add(volume);
            }
        }

        QUEUE.clear();
        PostFxRenderer.renderVolumes(FLAT, new Matrix4f(new Matrix4d(PROJECTION).mul(new Matrix4d(VIEW)).invert()));
        FLAT.clear();
    }

    private static boolean isOnScreen(PostFxRenderer.Box box)
    {
        Vector3f scale = box.toWorld().getScale(new Vector3f());
        float margin = box.blend() / Math.max(Math.min(scale.x, Math.min(scale.y, scale.z)), 1.0E-4F);

        return new FrustumIntersection(new Matrix4f(PROJECTION).mul(VIEW).mul(box.toWorld())).testAab(
            -box.halfWidth() - margin, -margin, -box.halfLength() - margin,
            box.halfWidth() + margin, box.height() + margin, box.halfLength() + margin
        );
    }

    @Override
    protected void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        int accent = 0xff59d9ff;

        context.batcher.gradientVBox(x1 + 4, y1 + 4, x2 - 4, y2 - 4, 0x1059d9ff, 0x6059d9ff);
        context.batcher.outline(x1 + 4, y1 + 4, x2 - 4, y2 - 4, accent);
        context.batcher.outline(x1 + 8, y1 + 8, x2 - 8, y2 - 8, 0x5059d9ff);
    }

    @Override
    protected void render3D(FormRenderingContext context)
    {
        super.render3D(context);

        if (context.isPicking() || BBSRendering.isIrisShadowPass() || ShadowBakeState.isBaking() || FormPortals.isRenderingPortal())
        {
            return;
        }

        FormRenderType type = context.type;

        if (type == FormRenderType.ITEM_FP || type == FormRenderType.ITEM_TP || type == FormRenderType.ITEM || type == FormRenderType.ITEM_INVENTORY)
        {
            this.renderBox(context.stack, -0.4F, 0F, -0.4F, 0.4F, 0.8F, 0.4F, 0.02F, 1F, false);

            return;
        }

        boolean editor = context.ui || context.modelRenderer || type == FormRenderType.PREVIEW;

        if (editor)
        {
            if (context.modelRenderer && previewsWorld())
            {
                this.queue(PENDING, new Matrix4f(VIEW).invert().mul(context.stack.peek().getPositionMatrix()), context.getTransition());
            }

            if (this.form.showGuides.get())
            {
                this.renderGuide(context.stack);
            }

            return;
        }

        if (type != FormRenderType.ENTITY && type != FormRenderType.MODEL_BLOCK)
        {
            return;
        }

        this.queue(context);

        if (this.form.showGuides.get() && this.guidesInWorld(type))
        {
            this.renderGuide(context.stack);
        }
    }

    private boolean guidesInWorld(FormRenderType type)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.options.hudHidden || BBSModClient.getVideoRecorder().isRecording())
        {
            return false;
        }

        return type == FormRenderType.MODEL_BLOCK || mc.currentScreen instanceof UIScreen;
    }

    private void queue(FormRenderingContext context)
    {
        this.queue(QUEUE, this.relativeToEye(context), context.getTransition());
    }

    private void queue(List<Entry> target, Matrix4f relative, float transition)
    {
        boolean everywhere = this.form.unbound.get();
        boolean inside = !everywhere && this.form.insideOnly.get();

        if (inside && Math.abs(relative.determinant()) < 1.0E-9F)
        {
            return;
        }

        float weight = (everywhere || inside ? 1F : this.weight(relative)) * this.form.intensity.get();

        if (weight <= 0.001F || this.form.stack.getAllTyped().isEmpty())
        {
            return;
        }

        for (Entry entry : target)
        {
            if (entry.renderer == this)
            {
                return;
            }
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        float seconds = mc.world == null ? 0F : (mc.world.getTime() % 72000L + transition) / 20F;
        List<FxOverlay> overlays = new ArrayList<>();

        for (PostEffectStack.Layer layer : this.form.stack.getAllTyped())
        {
            int slot = layer.slot.get();
            PostEffect effect = PostEffect.get(layer.effect.get());

            if (!layer.enabled.get() || (effect == null && !layer.isGraph()) || slot < 0 || slot >= PostProcessForm.SLOTS)
            {
                continue;
            }

            double intensity = Math.max(0D, Math.min(1D, this.form.slotIntensity[slot].get())) * weight;

            if (intensity <= 0.001D)
            {
                continue;
            }

            if (effect == null)
            {
                FxOverlay graph = this.graphOverlay(layer, slot, seconds, (float) intensity);

                if (graph != null)
                {
                    overlays.add(graph);
                }

                continue;
            }

            FxOverlay overlay = new FxOverlay(FxOverlay.LIBRARY);

            overlay.set(0, effect.mode).set(1, intensity);

            for (int p = 0; p < PostEffectStack.PARAMS; p++)
            {
                overlay.set(2 + p, p < effect.params.length ? this.form.slotParams[slot][p].get() : 0D);
            }

            overlay.rgb(6, effect.hasColor() ? layer.color.get() : 0xffffff);
            overlay.set(9, seconds);
            overlay.set(10, effect.depth ? 1D : 0D);
            overlays.add(overlay);
        }

        if (!overlays.isEmpty())
        {
            PostFxRenderer.Box box = !inside ? null : new PostFxRenderer.Box(
                relative,
                Math.max(0.5F, this.form.width.get()) / 2F,
                Math.max(0.5F, this.form.height.get()),
                Math.max(0.5F, this.form.length.get()) / 2F,
                Math.max(0F, this.form.blendRadius.get())
            );

            target.add(new Entry(this, this.form.priority.get(), new PostFxRenderer.Volume(overlays, box)));
        }
    }

    private FxOverlay graphOverlay(PostEffectStack.Layer layer, int slot, float seconds, float intensity)
    {
        ShaderGraphCode code = layer.graph.getCode();

        if (code.source() == null)
        {
            return null;
        }

        float[][] values = new float[code.parameters().size()][];

        for (int i = 0; i < values.length; i++)
        {
            ShaderGraphCode.Parameter parameter = code.parameters().get(i);

            values[i] = this.form.graphValue(slot, parameter.node(), parameter.fallback());
        }

        FxOverlay overlay = new FxOverlay(FxOverlay.SHADER_GRAPH);

        overlay.graph = new ShaderGraphFrame(code, values, seconds, intensity);

        return overlay;
    }

    private Matrix4f relativeToEye(FormRenderingContext context)
    {
        Matrix4f world;

        if (context.world != null && context.entity != null)
        {
            world = new Matrix4f(context.world.peek().getPositionMatrix());
        }
        else
        {
            Vector3d origin = IRLightPositionResolver.resolve(context);

            world = new Matrix4f().translation((float) origin.x, (float) origin.y, (float) origin.z);
        }

        Vec3d eye = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();

        return new Matrix4f().translation((float) -eye.x, (float) -eye.y, (float) -eye.z).mul(world);
    }

    private float weight(Matrix4f relative)
    {
        if (Math.abs(relative.determinant()) < 1.0E-9F)
        {
            return 0F;
        }

        Vector3f local = new Matrix4f(relative).invert().transformPosition(new Vector3f());
        float hw = Math.max(0.5F, this.form.width.get()) / 2F;
        float hl = Math.max(0.5F, this.form.length.get()) / 2F;
        float top = Math.max(0.5F, this.form.height.get());

        Vector3f nearest = new Vector3f(
            Math.max(-hw, Math.min(hw, local.x)),
            Math.max(0F, Math.min(top, local.y)),
            Math.max(-hl, Math.min(hl, local.z))
        );

        if (nearest.equals(local, 1.0E-5F))
        {
            return 1F;
        }

        float blend = this.form.blendRadius.get();

        if (blend <= 0F)
        {
            return 0F;
        }

        double distance = relative.transformPosition(new Vector3f(nearest)).length();

        if (distance >= blend)
        {
            return 0F;
        }

        float t = 1F - (float) (distance / blend);

        return t * t * (3F - 2F * t);
    }

    private void renderGuide(MatrixStack stack)
    {
        float hw = Math.max(0.5F, this.form.width.get()) / 2F;
        float hl = Math.max(0.5F, this.form.length.get()) / 2F;
        float top = Math.max(0.5F, this.form.height.get());
        float blend = this.form.blendRadius.get();

        this.renderBox(stack, -hw, 0F, -hl, hw, top, hl, -1F, 1F, false);

        if (blend > 0F && !this.form.unbound.get())
        {
            this.renderBox(stack, -hw - blend, -blend, -hl - blend, hw + blend, top + blend, hl + blend, -0.6F, 0.35F, true);
        }
    }

    private void renderBox(MatrixStack stack, float x1, float y1, float z1, float x2, float y2, float z2, float thickness, float alpha, boolean dashed)
    {
        float[][] corners = {{x1, z1}, {x2, z1}, {x2, z2}, {x1, z2}};

        RenderSystem.enableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        if (alpha < 1F)
        {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        }

        BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        for (int i = 0; i < 4; i++)
        {
            float[] a = corners[i];
            float[] b = corners[(i + 1) % 4];

            edge(builder, stack, a[0], y1, a[1], b[0], y1, b[1], thickness, alpha, dashed);
            edge(builder, stack, a[0], y2, a[1], b[0], y2, b[1], thickness, alpha, dashed);
            edge(builder, stack, a[0], y1, a[1], a[0], y2, a[1], thickness, alpha, dashed);
        }

        Bufs.draw(builder);

        if (alpha < 1F)
        {
            RenderSystem.disableBlend();
        }
    }

    private static void edge(BufferBuilder builder, MatrixStack stack, float x1, float y1, float z1, float x2, float y2, float z2, float thickness, float alpha, boolean dashed)
    {
        if (thickness < 0F)
        {
            Vector3f mid = stack.peek().getPositionMatrix().transformPosition(new Vector3f((x1 + x2) / 2F, (y1 + y2) / 2F, (z1 + z2) / 2F));

            thickness = Math.max(0.03F, Math.min(1F, mid.length() * 0.004F)) * -thickness;
        }

        float length = (float) Math.sqrt((x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1) + (z2 - z1) * (z2 - z1));
        int pieces = dashed ? Math.max(1, Math.min(256, (int) Math.ceil(length))) : 1;
        float h = thickness / 2F;

        for (int i = 0; i < pieces; i++)
        {
            float from = i / (float) pieces;
            float to = dashed ? (i + 0.5F) / pieces : 1F;

            float ax = x1 + (x2 - x1) * from, ay = y1 + (y2 - y1) * from, az = z1 + (z2 - z1) * from;
            float bx = x1 + (x2 - x1) * to, by = y1 + (y2 - y1) * to, bz = z1 + (z2 - z1) * to;

            Draw.fillBox(builder, stack,
                Math.min(ax, bx) - h, Math.min(ay, by) - h, Math.min(az, bz) - h,
                Math.max(ax, bx) + h, Math.max(ay, by) + h, Math.max(az, bz) + h,
                GUIDE_R, GUIDE_G, GUIDE_B, alpha);
        }
    }
}

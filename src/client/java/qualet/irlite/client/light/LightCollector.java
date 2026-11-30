package qualet.irlite.client.light;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.controller.FilmEditorController;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.BlockEntityTickInvoker;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import qualet.irlite.client.diag.VlProfiler;
import qualet.irlite.client.light.cookie.CookieArray;
import qualet.irlite.forms.PointLightForm;
import qualet.irlite.forms.SpotlightForm;
import mchorse.bbs_mod.mixin.client.WorldBlockEntityTickersAccessor;

import org.qualet.irl.light.ClusterGridBuffer;
import org.qualet.irl.light.LightBuffer;
import org.qualet.irl.light.LightMath;
import org.qualet.irl.light.LightRegistry;
import org.qualet.irl.light.VlGlobalsBuffer;
import org.qualet.irl.light.iris.IrisShadersState;
import net.fabricmc.loader.api.FabricLoader;

import qualet.irlite.IrliteConfig;

import java.util.ArrayList;
import java.util.List;

public final class LightCollector
{
    public static final double MAX_DIST = 256.0;
    private static final double MAX_DIST_SQ = MAX_DIST * MAX_DIST;
    private static final ThreadLocal<TraversalScratch> SCRATCH = ThreadLocal.withInitial(TraversalScratch::new);

    static final class TraversalScratch
    {
        private final List<ScratchFrame> frames = new ArrayList<>();
        private int depth;

        int mark() { return depth; }
        ScratchFrame push()
        {
            if (depth == frames.size()) frames.add(new ScratchFrame());
            return frames.get(depth++);
        }
        void rewind(int mark) { depth = mark; }
    }

    static final class ScratchFrame
    {
        final Matrix4f local = new Matrix4f();
        final Matrix4f transform = new Matrix4f();
        final Matrix4f child = new Matrix4f();
        final Vector4f origin = new Vector4f();
        final Vector4f forward = new Vector4f();
    }

    public static final boolean VL_BILATERAL = !Boolean.getBoolean("irlite.vlNoBilateral");

    private LightCollector()
    {}

    public static boolean isHandledByScanner(FormRenderingContext context)
    {
        if (context == null)
        {
            return false;
        }
        if (context.type == FormRenderType.MODEL_BLOCK)
        {
            return true;
        }
        if (context.type == FormRenderType.ENTITY)
        {
            IEntity entity = context.entity;
            if (entity == null)
            {
                return false;
            }
            FilmEditorController editor = getActiveEditorController();
            if (editor == null)
            {
                return false;
            }
            try
            {
                for (IEntity rosterEntity : editor.getEntities().values())
                {
                    if (rosterEntity == entity)
                    {
                        return true;
                    }
                }
            }
            catch (Throwable t)
            {
                return false;
            }
        }
        return false;
    }

    public static void collect(ClientWorld world, Vec3d cameraPos, float tickDelta)
    {
        if (!FabricLoader.getInstance().isModLoaded("iris") || IrisShadersState.shadersDisabled())
        {
            return;
        }
        LightRegistry.setUploadCap(IrliteConfig.maxShaderLights());
        LightBuffer.setVlGlobalIntensity(IrliteConfig.vlIntensity());
        LightBuffer.setVlFlags((IrliteConfig.vlShadowsLive() ? 1 : 0) | (IrliteConfig.vlNoiseLive() ? 2 : 0));
        VlGlobalsBuffer.set(
            IrliteConfig.vlIntensity(),
            IrliteConfig.vlMaxDist(),
            IrliteConfig.vlTipBoost(),
            IrliteConfig.vlTipRadius(),
            IrliteConfig.vlNoiseAmount(),
            IrliteConfig.vlNoiseScale(),
            IrliteConfig.vlNoiseSpeed(),
            IrliteConfig.vlNoiseMorph(),
            IrliteConfig.vlSteps(),
            IrliteConfig.vlShadowStride(),
            IrliteConfig.vlNoiseStride(),
            (IrliteConfig.vlShadowsLive() ? 1 : 0) | (IrliteConfig.vlNoiseLive() ? 2 : 0)
                | (IrliteConfig.vlBlueNoise() ? 4 : 0) | (IrliteConfig.vlDitherTemporal() ? 8 : 0)
                | (IrliteConfig.vlClusterCull() ? 16 : 0) | (IrliteConfig.vlShadowHiz() ? 32 : 0)
                | (VL_BILATERAL ? 64 : 0)
        );
        VlGlobalsBuffer.setOutline(
            IrliteConfig.outline(),
            IrliteConfig.outlineTarget(),
            IrliteConfig.outlineStrength(),
            IrliteConfig.outlineFresnelPower(),
            IrliteConfig.outlineBack(),
            IrliteConfig.outlineFront(),
            IrliteConfig.outlineFrontStrength(),
            IrliteConfig.outlineGlow(),
            IrliteConfig.outlineGlowStrength(),
            IrliteConfig.outlinePixelSize()
        );
        VlGlobalsBuffer.setShadow(IrliteConfig.shadowsLive(), IrliteConfig.shadowSoftness());
        VlGlobalsBuffer.setSurface(
            IrliteConfig.diffuse(),
            IrliteConfig.intensity(),
            IrliteConfig.specular(),
            IrliteConfig.specularIntensity(),
            IrliteConfig.toon(),
            IrliteConfig.toonBands(),
            IrliteConfig.toonSmooth()
        );
        VlProfiler.overrideVlGlobals();

        if (world == null || cameraPos == null)
        {
            return;
        }

        TraversalScratch scratch = SCRATCH.get();
        scanBlockEntities(world, cameraPos, tickDelta, scratch);
        scanFilmReplays(cameraPos, tickDelta, scratch);
    }

    private static void scanBlockEntities(ClientWorld world, Vec3d cameraPos, float tickDelta, TraversalScratch scratch)
    {
        List<BlockEntityTickInvoker> tickers;
        try
        {
            tickers = ((WorldBlockEntityTickersAccessor) (Object) world).irlite$getBlockEntityTickers();
        }
        catch (Throwable t)
        {
            return;
        }
        if (tickers == null)
        {
            return;
        }

        for (int i = 0, n = tickers.size(); i < n; i++)
        {
            BlockEntityTickInvoker invoker = tickers.get(i);
            if (invoker == null)
            {
                continue;
            }

            BlockPos pos = invoker.getPos();
            if (pos == null)
            {
                continue;
            }

            double dx = pos.getX() + 0.5 - cameraPos.x;
            double dy = pos.getY() + 0.5 - cameraPos.y;
            double dz = pos.getZ() + 0.5 - cameraPos.z;
            if (dx * dx + dy * dy + dz * dz > MAX_DIST_SQ)
            {
                continue;
            }

            BlockEntity be;
            try { be = world.getBlockEntity(pos); }
            catch (Throwable t) { continue; }
            if (!(be instanceof ModelBlockEntity mbe))
            {
                continue;
            }

            ModelProperties props;
            try { props = mbe.getProperties(); }
            catch (Throwable t) { continue; }
            if (props == null || !props.isEnabled())
            {
                continue;
            }

            Form rootForm = props.getForm();
            if (rootForm == null)
            {
                continue;
            }

            int mark = scratch.mark();
            try
            {
                ScratchFrame frame = scratch.push();
                Matrix4f root = frame.local.identity();
                root.translate(0.5F, 0F, 0.5F);
                Transform propsT = props.getTransform();
                if (propsT != null)
                {
                    propsT.setupMatrix(frame.transform.identity());
                    root.mul(frame.transform);
                }

                walk(rootForm, root, pos.getX(), pos.getY(), pos.getZ(), tickDelta, scratch);
            }
            finally
            {
                scratch.rewind(mark);
            }
        }
    }

    private static void walk(Form form, Matrix4f parent, double baseX, double baseY, double baseZ, float transition,
                             TraversalScratch scratch)
    {
        if (form == null)
        {
            return;
        }

        form.applyStates(transition);
        int mark = scratch.mark();
        try
        {
            if (!form.visible.get())
            {
                return;
            }

            ScratchFrame frame = scratch.push();
            Matrix4f local = frame.local.set(parent);
            Transform t = form.transform.get();
            if (t != null)
            {
                t.setupMatrix(frame.transform.identity());
                local.mul(frame.transform);
            }

            if (form instanceof PointLightForm point)
            {
                emitPoint(point, local, baseX, baseY, baseZ, frame.origin);
            }
            else if (form instanceof SpotlightForm spot)
            {
                emitSpot(spot, local, baseX, baseY, baseZ, frame.origin, frame.forward);
            }

            if (form.parts == null)
            {
                return;
            }
            List<BodyPart> parts = form.parts.getAllTyped();
            if (parts == null)
            {
                return;
            }

            for (int i = 0, n = parts.size(); i < n; i++)
            {
                BodyPart part = parts.get(i);
                if (part == null)
                {
                    continue;
                }

                String bone = part.bone.get();
                if (bone != null && !bone.isEmpty())
                {
                    continue;
                }

                Form child = part.getForm();
                if (child == null)
                {
                    continue;
                }

                Matrix4f childM = frame.child.set(local);
                Transform pt = part.transform.get();
                if (pt != null)
                {
                    pt.setupMatrix(frame.transform.identity());
                    childM.mul(frame.transform);
                }

                walk(child, childM, baseX, baseY, baseZ, transition, scratch);
            }
        }
        finally
        {
            try
            {
                form.unapplyStates();
            }
            finally
            {
                scratch.rewind(mark);
            }
        }
    }

    private static void scanFilmReplays(Vec3d cameraPos, float tickDelta, TraversalScratch scratch)
    {
        FilmEditorController editor = getActiveEditorController();
        if (editor == null || editor.film == null || editor.film.replays == null)
        {
            return;
        }

        List<Replay> replays = editor.film.replays.getList();
        if (replays == null || replays.isEmpty())
        {
            return;
        }

        java.util.Map<String, IEntity> entities = editor.getEntities();
        for (int replayId = 0; replayId < replays.size(); replayId++)
        {
            Replay replay = replays.get(replayId);
            if (replay == null || replay.actor.get())
            {
                continue;
            }

            IEntity ent = entities.get(replay.getId());
            if (ent == null)
            {
                continue;
            }

            Form rootForm = ent.getForm();
            if (rootForm == null)
            {
                continue;
            }

            double wx = MathHelper.lerp(tickDelta, ent.getPrevX(), ent.getX());
            double wy = MathHelper.lerp(tickDelta, ent.getPrevY(), ent.getY());
            double wz = MathHelper.lerp(tickDelta, ent.getPrevZ(), ent.getZ());

            double dx = wx - cameraPos.x;
            double dy = wy - cameraPos.y;
            double dz = wz - cameraPos.z;
            if (dx * dx + dy * dy + dz * dz > MAX_DIST_SQ)
            {
                continue;
            }

            float bodyYaw = MathHelper.lerp(tickDelta, ent.getPrevBodyYaw(), ent.getBodyYaw());
            int mark = scratch.mark();
            try
            {
                Matrix4f root = scratch.push().local.identity();
                root.rotateY((float) Math.toRadians(-bodyYaw));
                walk(rootForm, root, wx, wy, wz, tickDelta, scratch);
            }
            finally
            {
                scratch.rewind(mark);
            }
        }
    }

    public static FilmEditorController getActiveEditorController()
    {
        try
        {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc == null || !(mc.currentScreen instanceof mchorse.bbs_mod.ui.framework.UIScreen))
            {
                return null;
            }

            UIDashboard dashboard = BBSModClient.getDashboardIfCreated();
            if (dashboard == null || !(dashboard.getPanels().panel instanceof UIFilmPanel filmPanel))
            {
                return null;
            }

            UIFilmController uiCtrl = filmPanel.getController();
            return uiCtrl == null ? null : uiCtrl.editorController;
        }
        catch (Throwable t)
        {
            return null;
        }
    }

    private static void emitPoint(PointLightForm form, Matrix4f matrix, double baseX, double baseY, double baseZ,
                                  Vector4f origin)
    {
        matrix.transform(origin.set(0F, 0F, 0F, 1F));

        Color c = form.color.get();
        LightRegistry.registerPoint(baseX + origin.x, baseY + origin.y, baseZ + origin.z, c.r, c.g, c.b, form.intensity.get(), form.radius.get(), form.entitiesOnly.get(), form.blocksOnly.get(), form.anisotropy.get(), form.vlDensity.get(), form.beamStrength.get(), form.bulbSize.get(), form.shadows.get(), System.identityHashCode(form));
        LightEffectsRegistration.apply(form);
    }

    private static void emitSpot(SpotlightForm form, Matrix4f matrix, double baseX, double baseY, double baseZ,
                                 Vector4f origin, Vector4f forward)
    {
        matrix.transform(origin.set(0F, 0F, 0F, 1F));

        matrix.transform(forward.set(0F, 0F, 1F, 0F));
        LightMath.normalizeDir(forward.x, forward.y, forward.z, 0F, 0F, 1F, forward);
        float dx = forward.x, dy = forward.y, dz = forward.z;

        LightMath.Cone cone = LightMath.cone(form.radius.get(), form.innerRadius.get());
        float cosOuter = cone.cosOuter();
        float cosInner = cone.cosInner();

        int cookieLayer = CookieArray.resolve(form.cookie.get());
        float cookieRot = (float) Math.toRadians(form.cookieRotation.get());
        float cookieFlags = form.cookieInvert.get() ? 1F : 0F;

        Color c = form.color.get();
        LightRegistry.registerSpot(baseX + origin.x, baseY + origin.y, baseZ + origin.z, dx, dy, dz, c.r, c.g, c.b, form.intensity.get(), form.range.get(), cosOuter, cosInner, form.entitiesOnly.get(), form.blocksOnly.get(), form.anisotropy.get(), form.vlDensity.get(), form.beamStrength.get(), form.bulbSize.get(), form.shadows.get(), (float) cookieLayer, cookieRot, form.cookieScale.get(), cookieFlags, System.identityHashCode(form));
        LightEffectsRegistration.apply(form);
    }
}

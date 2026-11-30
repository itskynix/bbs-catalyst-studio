package org.qualet.irl.light.shadow;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.client.renderer.MorphRenderer;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Films;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.selectors.ISelectorOwnerProvider;
import mchorse.bbs_mod.selectors.SelectorOwner;
import mchorse.bbs_mod.settings.values.core.ValueTransform;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.controller.FilmEditorController;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.BlockEntityTickInvoker;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import qualet.irlite.IrliteConfig;
import qualet.irlite.client.light.LightCollector;
import qualet.irlite.client.light.BbsModelSilhouette;
import qualet.irlite.client.light.BbsMobSilhouette;
import qualet.irlite.client.light.BbsSilhouetteBridge;
import qualet.irlite.forms.PointLightForm;
import qualet.irlite.forms.SpotlightForm;
import mchorse.bbs_mod.mixin.client.bbs.FilmsAccessor;
import mchorse.bbs_mod.mixin.client.WorldBlockEntityTickersAccessor;

import java.util.List;

public final class IRLiteBbsCasterSource implements ShadowCasterSource
{
    private final BbsModelSilhouette silhouettes = new BbsModelSilhouette();
    private final BbsMobSilhouette mobSilhouettes = new BbsMobSilhouette();

    @Override
    public CasterRevision revision(Object caster, int type, float tickDelta)
    {
        if (type != CasterType.MODEL_BLOCK || !(caster instanceof ModelBlockEntity block)) return CasterRevision.UNKNOWN;
        try
        {
            return block.getProperties() != null && block.getProperties().getForm() instanceof mchorse.bbs_mod.forms.forms.MobForm
                ? mobSilhouettes.sample(block, tickDelta) : silhouettes.sample(block, tickDelta);
        }
        catch (RuntimeException | LinkageError failure)
        {
            BbsSilhouetteBridge.reportFailure(failure);
            return CasterRevision.UNKNOWN;
        }
    }
    private static final double COLLECT_DIST = LightCollector.MAX_DIST;
    private static final double COLLECT_DIST_SQ = COLLECT_DIST * COLLECT_DIST;
    private static final int FULL_LIGHT = LightmapTextureManager.pack(15, 15);

    private static final long FNV_OFFSET = 1469598103934665603L;
    private static final long FNV_PRIME = 1099511628211L;

    private static final float OVERLAP_MARGIN = 0.5f;

    @Override
    public void collect(ClientWorld world, Vec3d camPos, float tickDelta, OccluderSink sink)
    {
        silhouettes.beginFrame();
        double camX = camPos.x, camY = camPos.y, camZ = camPos.z;

        for (Entity entity : world.getEntities())
        {
            if (!(entity instanceof LivingEntity) && !(entity instanceof ItemEntity))
            {
                continue;
            }

            double ex = MathHelper.lerp(tickDelta, entity.lastRenderX, entity.getX());
            double ey = MathHelper.lerp(tickDelta, entity.lastRenderY, entity.getY());
            double ez = MathHelper.lerp(tickDelta, entity.lastRenderZ, entity.getZ());
            double dx = ex - camX, dy = ey - camY, dz = ez - camZ;
            if (dx * dx + dy * dy + dz * dz > COLLECT_DIST_SQ)
            {
                continue;
            }

            Form morphForm = entityMorphForm(entity);
            Transform morphFt = morphForm == null ? null : foldFormChain(morphForm);
            if (morphForm == null || foldIsIdentity(morphFt))
            {
                sink.emitFromBox(entity, CasterType.ENTITY, false, ex, ey, ez, entity.getBoundingBox(), 1f, 0L);
            }
            else
            {
                Box box = entity.getBoundingBox();
                float bhx = (float) (box.maxX - box.minX) * 0.5f;
                float bhy = (float) (box.maxY - box.minY) * 0.5f;
                float bhz = (float) (box.maxZ - box.minZ) * 0.5f;
                expandInnerBox(morphFt, bhx * foldScale[0], bhy * foldScale[1], bhz * foldScale[2]);
                float hh = (float) (Math.sqrt((double) innerExt[0] * innerExt[0] + (double) innerExt[2] * innerExt[2])
                    + Math.sqrt(innerCenter[0] * innerCenter[0] + innerCenter[2] * innerCenter[2]));
                float rad = (float) Math.sqrt((double) hh * hh + (double) innerExt[1] * innerExt[1]) + OVERLAP_MARGIN;
                sink.emit(entity, CasterType.ENTITY, false,
                    (float) ex, (float) (ey + innerCenter[1]), (float) ez, rad, 0L);
            }
        }

        collectModelBlocks(world, camX, camY, camZ, sink);

        collectFilmReplays(camX, camY, camZ, tickDelta, sink);
    }

    private static void collectModelBlocks(ClientWorld world, double camX, double camY, double camZ, OccluderSink sink)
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

        int collected = 0;
        for (int idx = 0, n = tickers.size(); idx < n; idx++)
        {
            BlockEntityTickInvoker invoker = tickers.get(idx);
            if (invoker == null)
            {
                continue;
            }
            BlockPos pos = invoker.getPos();
            if (pos == null)
            {
                continue;
            }

            double dx = pos.getX() + 0.5 - camX;
            double dy = pos.getY() + 0.5 - camY;
            double dz = pos.getZ() + 0.5 - camZ;
            if (dx * dx + dy * dy + dz * dz > COLLECT_DIST_SQ)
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
            Form form = props.getForm();
            if (!hasShadowGeometry(form))
            {
                continue;
            }
            Transform t = props.getTransform();
            emitModelBlock(sink, mbe, form, t);
            collected++;
        }
        if (BbsModelSilhouette.DEBUG && collected != lastModelBlocks)
        {
            System.out.println("[irlite] caster-collect: model blocks " + collected + " (was " + lastModelBlocks + ")");
            lastModelBlocks = collected;
        }
    }

    private static int lastModelBlocks = -1;

    private static void collectFilmReplays(double camX, double camY, double camZ, float tickDelta, OccluderSink sink)
    {
        Films films;
        try { films = BBSModClient.getFilms(); }
        catch (Throwable t) { return; }
        if (films == null)
        {
            return;
        }

        List<BaseFilmController> ctrls;
        try { ctrls = ((FilmsAccessor) (Object) films).irlite$getControllers(); }
        catch (Throwable t) { ctrls = null; }

        FilmEditorController editor = getActiveEditorController();
        int worldN = ctrls == null ? 0 : ctrls.size();
        int total = worldN + (editor != null ? 1 : 0);

        for (int ci = 0; ci < total; ci++)
        {
            BaseFilmController ctrl = ci < worldN ? ctrls.get(ci) : editor;
            if (ctrl == null || ctrl.film == null || ctrl.film.replays == null)
            {
                continue;
            }

            List<Replay> replays;
            try { replays = ctrl.film.replays.getList(); }
            catch (Throwable t) { continue; }
            if (replays == null || replays.isEmpty())
            {
                continue;
            }

            java.util.Map<String, IEntity> entities = ctrl.getEntities();
            for (int rid = 0; rid < replays.size(); rid++)
            {
                Replay replay = replays.get(rid);
                if (replay == null || replay.actor.get())
                {
                    continue;
                }
                IEntity ent = entities.get(replay.getId());
                if (ent == null)
                {
                    continue;
                }
                Form form = ent.getForm();
                if (!hasShadowGeometry(form))
                {
                    continue;
                }

                double wx = MathHelper.lerp(tickDelta, ent.getPrevX(), ent.getX());
                double wy = MathHelper.lerp(tickDelta, ent.getPrevY(), ent.getY());
                double wz = MathHelper.lerp(tickDelta, ent.getPrevZ(), ent.getZ());

                double dx = wx - camX, dy = wy - camY, dz = wz - camZ;
                if (dx * dx + dy * dy + dz * dz > COLLECT_DIST_SQ)
                {
                    continue;
                }

                float hbW = Math.max(0.1f, form.hitboxWidth.get());
                float hbH = Math.max(0.1f, form.hitboxHeight.get());
                Transform ft = foldFormChain(form);
                if (foldIsIdentity(ft))
                {
                    Box box = new Box(-hbW * 0.5, 0, -hbW * 0.5, hbW * 0.5, hbH, hbW * 0.5);
                    sink.emitFromBox(ent, CasterType.REPLAY, false, wx, wy, wz, box, 1f, 0L);
                }
                else
                {
                    expandInnerBox(ft, hbW * 0.5f * foldScale[0], hbH * 0.5f * foldScale[1], hbW * 0.5f * foldScale[2]);
                    float hh = (float) (Math.sqrt((double) innerExt[0] * innerExt[0] + (double) innerExt[2] * innerExt[2])
                        + Math.sqrt(innerCenter[0] * innerCenter[0] + innerCenter[2] * innerCenter[2]));
                    float rad = (float) Math.sqrt((double) hh * hh + (double) innerExt[1] * innerExt[1]) + OVERLAP_MARGIN;
                    sink.emit(ent, CasterType.REPLAY, false,
                        (float) wx, (float) (wy + innerCenter[1]), (float) wz, rad, 0L);
                }
            }
        }
    }

    private static boolean hasShadowGeometry(Form form)
    {
        if (form == null)
        {
            return false;
        }
        if (!(form instanceof PointLightForm) && !(form instanceof SpotlightForm))
        {
            return true;
        }

        List<BodyPart> parts = form.parts.getAllTyped();
        if (parts == null)
        {
            return false;
        }
        for (int i = 0, n = parts.size(); i < n; i++)
        {
            BodyPart part = parts.get(i);
            if (part != null && hasShadowGeometry(part.getForm()))
            {
                return true;
            }
        }
        return false;
    }

    private static FilmEditorController getActiveEditorController()
    {
        try
        {
            if (MinecraftClient.getInstance().currentScreen == null)
            {
                return null;
            }

            UIDashboard dashboard = BBSModClient.getDashboardIfCreated();
            if (dashboard == null)
            {
                return null;
            }
            if (!(dashboard.getPanels().panel instanceof UIFilmPanel filmPanel))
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

    private static void emitModelBlock(OccluderSink sink, ModelBlockEntity mbe, Form form, Transform t)
    {
        float hbW = Math.max(0.1f, form.hitboxWidth.get());
        float hbH = Math.max(0.1f, form.hitboxHeight.get());

        Transform ft = foldFormChain(form);
        expandInnerBox(ft, hbW * 0.5f * foldScale[0], hbH * 0.5f * foldScale[1], hbW * 0.5f * foldScale[2]);
        float fex = innerExt[0], fey = innerExt[1], fez = innerExt[2];
        double ficx = innerCenter[0], ficy = innerCenter[1], ficz = innerCenter[2];

        float sx = t == null ? 1f : Math.max(0.001f, Math.abs(t.scale.x));
        float sy = t == null ? 1f : Math.max(0.001f, Math.abs(t.scale.y));
        float sz = t == null ? 1f : Math.max(0.001f, Math.abs(t.scale.z));
        float hx = fex * sx;
        float hy = fey * sy;
        float hz = fez * sz;
        double scx = (t == null ? 1.0 : t.scale.x) * ficx;
        double scy = (t == null ? 1.0 : t.scale.y) * ficy;
        double scz = (t == null ? 1.0 : t.scale.z) * ficz;

        BlockPos pos = mbe.getPos();
        double tx = t == null ? 0 : t.translate.x;
        double ty = t == null ? 0 : t.translate.y;
        double tz = t == null ? 0 : t.translate.z;
        double pivotX = pos.getX() + 0.5 + tx;
        double pivotY = pos.getY() + ty;
        double pivotZ = pos.getZ() + 0.5 + tz;

        float ehx, ehy, ehz;
        double offX, offY, offZ;
        if (t == null)
        {
            ehx = hx; ehy = hy; ehz = hz;
            offX = scx; offY = scy; offZ = scz;
        }
        else
        {
            Matrix3f rot = t.createRotationMatrix();
            ehx = Math.abs(rot.m00) * hx + Math.abs(rot.m10) * hy + Math.abs(rot.m20) * hz;
            ehy = Math.abs(rot.m01) * hx + Math.abs(rot.m11) * hy + Math.abs(rot.m21) * hz;
            ehz = Math.abs(rot.m02) * hx + Math.abs(rot.m12) * hy + Math.abs(rot.m22) * hz;
            offX = rot.m00 * scx + rot.m10 * scy + rot.m20 * scz;
            offY = rot.m01 * scx + rot.m11 * scy + rot.m21 * scz;
            offZ = rot.m02 * scx + rot.m12 * scy + rot.m22 * scz;
        }

        double cx = pivotX + offX;
        double cy = pivotY + offY;
        double cz = pivotZ + offZ;
        float poseReach = IrliteConfig.shadowPoseReach();
        if (!(poseReach >= 0f))
        {
            poseReach = 1.0f;
        }
        float slack = Math.max(OVERLAP_MARGIN, poseReach * ehy);
        float radius = (float) Math.sqrt((double) ehx * ehx + (double) ehy * ehy + (double) ehz * ehz) + slack;

        boolean isStatic = false;
        long staticHash = isStatic
            ? modelBlockHash((float) cx, (float) cy, (float) cz, t, System.identityHashCode(form))
            : 0L;

        sink.emit(mbe, CasterType.MODEL_BLOCK, isStatic, (float) cx, (float) cy, (float) cz, radius, staticHash);
    }

    private static final float[] foldScale = new float[3];
    private static final float[] foldTranslate = new float[3];
    private static float foldSignY = 1f;

    private static final float[] innerExt = new float[3];
    private static final double[] innerCenter = new double[3];

    private static Transform foldFormChain(Form form)
    {
        foldScale[0] = foldScale[1] = foldScale[2] = 1f;
        foldTranslate[0] = foldTranslate[1] = foldTranslate[2] = 0f;
        foldSignY = 1f;
        try
        {
            Transform ft = form.transform.get();
            Transform ov = form.transformOverlay.get();
            float sx = ft == null ? 1f : ft.scale.x;
            float sy = ft == null ? 1f : ft.scale.y;
            float sz = ft == null ? 1f : ft.scale.z;
            float tx = ft == null ? 0f : ft.translate.x;
            float ty = ft == null ? 0f : ft.translate.y;
            float tz = ft == null ? 0f : ft.translate.z;
            if (ov != null)
            {
                sx += ov.scale.x - 1f;
                sy += ov.scale.y - 1f;
                sz += ov.scale.z - 1f;
                tx += ov.translate.x;
                ty += ov.translate.y;
                tz += ov.translate.z;
            }
            List<ValueTransform> extra = form.additionalTransforms;
            if (extra != null)
            {
                for (int i = 0, n = extra.size(); i < n; i++)
                {
                    ValueTransform vt = extra.get(i);
                    Transform at = vt == null ? null : vt.get();
                    if (at != null)
                    {
                        sx += at.scale.x - 1f;
                        sy += at.scale.y - 1f;
                        sz += at.scale.z - 1f;
                        tx += at.translate.x;
                        ty += at.translate.y;
                        tz += at.translate.z;
                    }
                }
            }

            float cfgX = 1f, cfgY = 1f, cfgZ = 1f;
            if (form instanceof ModelForm mf)
            {
                try
                {
                    ModelInstance model = BBSModClient.getModels().models.get(mf.model.get());
                    Vector3f s = model == null ? null : modelConfigScale(model);
                    if (s != null)
                    {
                        cfgX = s.x; cfgY = s.y; cfgZ = s.z;
                    }
                }
                catch (Throwable ignored)
                {
                }
            }

            foldSignY = sy * cfgY < 0f ? -1f : 1f;
            foldScale[0] = Math.max(1f, Math.abs(sx * cfgX));
            foldScale[1] = Math.max(1f, Math.abs(sy * cfgY));
            foldScale[2] = Math.max(1f, Math.abs(sz * cfgZ));
            foldTranslate[0] = tx;
            foldTranslate[1] = ty;
            foldTranslate[2] = tz;
            return ft;
        }
        catch (Throwable t)
        {
            foldScale[0] = foldScale[1] = foldScale[2] = 1f;
            foldTranslate[0] = foldTranslate[1] = foldTranslate[2] = 0f;
            foldSignY = 1f;
            return null;
        }
    }

    private static Vector3f modelConfigScale(ModelInstance model)
    {
        try
        {
            return BbsSilhouetteBridge.scale(model);
        }
        catch (Throwable t)
        {
            return null;
        }
    }

    private static void expandInnerBox(Transform ft, float ihx, float ihy, float ihz)
    {
        float sy = ihy * foldSignY;
        if (ft == null)
        {
            innerExt[0] = ihx; innerExt[1] = ihy; innerExt[2] = ihz;
            innerCenter[0] = foldTranslate[0];
            innerCenter[1] = foldTranslate[1] + sy;
            innerCenter[2] = foldTranslate[2];
            return;
        }
        Matrix3f rf = ft.createRotationMatrix();
        innerExt[0] = Math.abs(rf.m00) * ihx + Math.abs(rf.m10) * ihy + Math.abs(rf.m20) * ihz;
        innerExt[1] = Math.abs(rf.m01) * ihx + Math.abs(rf.m11) * ihy + Math.abs(rf.m21) * ihz;
        innerExt[2] = Math.abs(rf.m02) * ihx + Math.abs(rf.m12) * ihy + Math.abs(rf.m22) * ihz;
        innerCenter[0] = foldTranslate[0] + rf.m10 * sy;
        innerCenter[1] = foldTranslate[1] + rf.m11 * sy;
        innerCenter[2] = foldTranslate[2] + rf.m12 * sy;
    }

    private static boolean foldIsIdentity(Transform ft)
    {
        if (foldScale[0] != 1f || foldScale[1] != 1f || foldScale[2] != 1f
            || foldSignY != 1f
            || foldTranslate[0] != 0f || foldTranslate[1] != 0f || foldTranslate[2] != 0f)
        {
            return false;
        }
        return ft == null || (ft.rotate.x == 0f && ft.rotate.y == 0f && ft.rotate.z == 0f);
    }

    private static Form entityMorphForm(Entity entity)
    {
        try
        {
            if (entity instanceof AbstractClientPlayerEntity player)
            {
                Morph morph = Morph.getMorph(player);
                return morph == null ? null : morph.getForm();
            }
            if (entity instanceof ISelectorOwnerProvider provider)
            {
                SelectorOwner owner = provider.getOwner();
                return owner == null ? null : owner.getForm();
            }
            return null;
        }
        catch (Throwable t)
        {
            return null;
        }
    }

    private static long modelBlockHash(float wx, float wy, float wz, Transform t, int formIdentity)
    {
        long h = FNV_OFFSET;
        h = (h ^ (formIdentity & 0xffffffffL)) * FNV_PRIME;
        h = mix(h, wx); h = mix(h, wy); h = mix(h, wz);
        if (t != null)
        {
            h = mix(h, t.scale.x); h = mix(h, t.scale.y); h = mix(h, t.scale.z);
            h = mix(h, t.rotate.x); h = mix(h, t.rotate.y); h = mix(h, t.rotate.z);
        }
        return h;
    }

    private static long mix(long h, float v)
    {
        return (h ^ (Float.floatToRawIntBits(v) & 0xffffffffL)) * FNV_PRIME;
    }

    @Override
    public void emitOccluder(Object caster, int type, float tickDelta, OccluderBatch batch)
    {
        ImmediateOccluderBatch b = (ImmediateOccluderBatch) batch;
        Camera cam = MinecraftClient.getInstance().gameRenderer.getCamera();
        switch (type)
        {
            case CasterType.MODEL_BLOCK ->
                drawModelBlock((ModelBlockEntity) caster, b.matrices(), b.immediate(), cam, tickDelta);
            case CasterType.REPLAY ->
                drawReplay((IEntity) caster, b.matrices(), cam, tickDelta);
            default ->
                drawEntity((Entity) caster, b.matrices(), b.immediate(), tickDelta);
        }
    }

    private static void drawEntity(Entity entity, MatrixStack matrices, VertexConsumerProvider.Immediate immediate, float tickDelta)
    {
        double ox = ShadowRenderer.currentOriginX();
        double oy = ShadowRenderer.currentOriginY();
        double oz = ShadowRenderer.currentOriginZ();
        double cx = MathHelper.lerp(tickDelta, entity.lastRenderX, entity.getX()) - ox;
        double cy = MathHelper.lerp(tickDelta, entity.lastRenderY, entity.getY()) - oy;
        double cz = MathHelper.lerp(tickDelta, entity.lastRenderZ, entity.getZ()) - oz;
        float yaw = entity.getYaw(tickDelta);

        boolean rendered = false;
        if (entity instanceof AbstractClientPlayerEntity player)
        {
            matrices.push();
            matrices.translate(cx, cy, cz);
            rendered = MorphRenderer.renderPlayer(player, yaw, tickDelta, matrices, immediate, FULL_LIGHT);
            matrices.pop();
        }
        if (!rendered && entity instanceof LivingEntity living)
        {
            int overlay = LivingEntityRenderer.getOverlay(living, 0f);
            matrices.push();
            matrices.translate(cx, cy, cz);
            rendered = MorphRenderer.renderLivingEntity(living, yaw, tickDelta, matrices, immediate, FULL_LIGHT, overlay);
            matrices.pop();
        }
        if (!rendered)
        {
            EntityRenderDispatcher dispatcher = MinecraftClient.getInstance().getEntityRenderDispatcher();
            if (dispatcher != null)
            {
                dispatcher.render(entity, cx, cy, cz, yaw, tickDelta, matrices, immediate, FULL_LIGHT);
            }
        }
    }

    private static void drawModelBlock(ModelBlockEntity mbe, MatrixStack matrices, VertexConsumerProvider.Immediate immediate, Camera camera, float tickDelta)
    {
        if (mbe.getProperties() == null)
        {
            return;
        }
        Form form = mbe.getProperties().getForm();
        if (form == null)
        {
            return;
        }
        Transform t = mbe.getProperties().getTransform();

        double ox = ShadowRenderer.currentOriginX();
        double oy = ShadowRenderer.currentOriginY();
        double oz = ShadowRenderer.currentOriginZ();
        double feetX = mbe.getPos().getX() + 0.5 - ox;
        double feetY = mbe.getPos().getY() - oy;
        double feetZ = mbe.getPos().getZ() + 0.5 - oz;

        matrices.push();
        matrices.translate(feetX, feetY, feetZ);
        if (t != null)
        {
            MatrixStackUtils.applyTransform(matrices, t);
        }
        FormRenderer<?> renderer = FormUtilsClient.getRenderer(form);
        if (renderer != null)
        {
            renderer.render(new FormRenderingContext()
                .set(FormRenderType.MODEL_BLOCK, mbe.getEntity(), matrices, FULL_LIGHT, OverlayTexture.DEFAULT_UV, tickDelta)
                .camera(camera));
        }
        matrices.pop();
    }

    private static void drawReplay(IEntity stub, MatrixStack matrices, Camera camera, float tickDelta)
    {
        Form form = stub.getForm();
        if (form == null)
        {
            return;
        }

        double ox = ShadowRenderer.currentOriginX();
        double oy = ShadowRenderer.currentOriginY();
        double oz = ShadowRenderer.currentOriginZ();
        double fx = MathHelper.lerp(tickDelta, stub.getPrevX(), stub.getX()) - ox;
        double fy = MathHelper.lerp(tickDelta, stub.getPrevY(), stub.getY()) - oy;
        double fz = MathHelper.lerp(tickDelta, stub.getPrevZ(), stub.getZ()) - oz;
        float bodyYaw = MathHelper.lerp(tickDelta, stub.getPrevBodyYaw(), stub.getBodyYaw());

        matrices.push();
        matrices.translate(fx, fy, fz);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
        FormRenderer<?> renderer = FormUtilsClient.getRenderer(form);
        if (renderer != null)
        {
            renderer.render(new FormRenderingContext()
                .set(FormRenderType.ENTITY, stub, matrices, FULL_LIGHT, OverlayTexture.DEFAULT_UV, tickDelta)
                .camera(camera));
        }
        matrices.pop();
    }
}

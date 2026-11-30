package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.api.client.events.FilmEvents;
import mchorse.bbs_mod.api.client.events.FormRenderEvents;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public class LodEngine
{
    private static final Map<BaseFilmController, State> states = new WeakHashMap<>();

    private static final double MOVE_THRESHOLD_SQ = 0.01D;

    private static final float ROTATION_THRESHOLD = 0.5F;

    private static final int RERANK_FRAMES = 10;

    public static void register()
    {
        FormRenderEvents.BEFORE.register(LodEngine::before);
        FilmEvents.RENDER_AFTER.register(LodEngine::onRenderAfter);
        FilmEvents.SHUTDOWN.register(LodEngine::onShutdown);
    }

    private static void before(Form form, FormRenderingContext context)
    {
        if (context.ui || BBSSettings.replayLod == null || !BBSSettings.replayLod.get() || !form.visible.get())
        {
            return;
        }

        if (BBSModClient.getVideoRecorder() != null && BBSModClient.getVideoRecorder().isRecording())
        {
            return;
        }

        for (State state : states.values())
        {
            if (state.budgetValid && state.culled.contains(form))
            {
                form.visible.setRuntimeValue(Boolean.FALSE);
                state.touched.add(form);

                return;
            }
        }
    }

    private static void onRenderAfter(BaseFilmController controller, WorldRenderContext context)
    {
        State state = states.computeIfAbsent(controller, (c) -> new State());

        state.restore();

        boolean enabled = BBSSettings.replayLod != null && BBSSettings.replayLod.get();
        int limit = BBSSettings.replayLodLimit != null ? BBSSettings.replayLodLimit.get() : 100;

        if (BBSModClient.getVideoRecorder() != null && BBSModClient.getVideoRecorder().isRecording())
        {
            state.reset();

            return;
        }

        state.budgetValid = enabled && limit > 0;

        if (!state.budgetValid)
        {
            state.reset();

            return;
        }

        Camera camera = context.camera();

        if (camera == null)
        {
            return;
        }

        Vec3d camPos = camera.getPos();
        float yaw = camera.getYaw();
        float pitch = camera.getPitch();
        double focus = BBSSettings.replayLodFocus != null ? BBSSettings.replayLodFocus.get() : 0D;
        int entityCount = controller.getEntities().size();

        double dx = camPos.x - state.lastCamX;
        double dy = camPos.y - state.lastCamY;
        double dz = camPos.z - state.lastCamZ;
        double distSq = dx * dx + dy * dy + dz * dz;

        float dYaw = Math.abs(yaw - state.lastYaw);
        float dPitch = Math.abs(pitch - state.lastPitch);

        boolean settingsChanged = enabled != state.lastEnabled || limit != state.lastLimit || focus != state.lastFocus || entityCount != state.lastEntityCount;
        boolean camMoved = distSq >= MOVE_THRESHOLD_SQ;
        boolean camRotated = dYaw >= ROTATION_THRESHOLD || dPitch >= ROTATION_THRESHOLD;

        state.framesSinceRank++;

        if (!settingsChanged && !camMoved && !camRotated && !state.candidates.isEmpty() && state.framesSinceRank < RERANK_FRAMES)
        {
            return;
        }

        state.framesSinceRank = 0;

        state.lastCamX = camPos.x;
        state.lastCamY = camPos.y;
        state.lastCamZ = camPos.z;
        state.lastYaw = yaw;
        state.lastPitch = pitch;
        state.lastFocus = focus;
        state.lastLimit = limit;
        state.lastEnabled = enabled;
        state.lastEntityCount = entityCount;

        float yawRad = (float) Math.toRadians(yaw);
        float pitchRad = (float) Math.toRadians(pitch);
        double cosPitch = Math.cos(pitchRad);
        double lookX = -Math.sin(yawRad) * cosPitch;
        double lookY = -Math.sin(pitchRad);
        double lookZ = Math.cos(yawRad) * cosPitch;

        int count = 0;

        for (IEntity entity : controller.getEntities().values())
        {
            Form form = entity.getForm();

            if (form == null || form.anchor.get().hasTarget() || carriesSound(form))
            {
                continue;
            }

            double fx = entity.getX() - camPos.x;
            double fy = entity.getY() - camPos.y;
            double fz = entity.getZ() - camPos.z;
            double dist = Math.sqrt(fx * fx + fy * fy + fz * fz);
            double invDist = dist > 0.0001D ? 1.0D / dist : 0.0D;
            double dot = (fx * lookX + fy * lookY + fz * lookZ) * invDist;

            double err = focus > 0D ? Math.abs(dist - focus) : dist;
            double score;

            if (dot < 0.1D)
            {
                score = err + 1000.0D * (0.1D - dot);
            }
            else
            {
                score = err + (1.0D - dot) * 0.5D;
            }

            if (count < state.candidates.size())
            {
                state.candidates.get(count).set(form, score);
            }
            else
            {
                state.candidates.add(new Candidate(form, score));
            }

            count++;
        }

        while (state.candidates.size() > count)
        {
            state.candidates.remove(state.candidates.size() - 1);
        }

        state.candidates.sort(null);

        state.culled.clear();
        int effectiveLimit = Math.min(limit, count);

        for (int i = effectiveLimit; i < count; i++)
        {
            state.culled.add(state.candidates.get(i).form);
        }
    }

    private static boolean carriesSound(Form form)
    {
        if (form instanceof mchorse.bbs_mod.forms.forms.AudioForm)
        {
            return true;
        }

        for (mchorse.bbs_mod.forms.forms.BodyPart part : form.parts.getAllTyped())
        {
            if (part.getForm() != null && carriesSound(part.getForm()))
            {
                return true;
            }
        }

        return false;
    }

    private static void onShutdown(BaseFilmController controller)
    {
        State state = states.remove(controller);

        if (state != null)
        {
            state.reset();
        }
    }

    private static class State
    {
        final Set<Form> touched = Collections.newSetFromMap(new IdentityHashMap<>());

        final Set<Form> culled = Collections.newSetFromMap(new IdentityHashMap<>());

        final List<Candidate> candidates = new ArrayList<>();

        double lastCamX = Double.NaN;
        double lastCamY = Double.NaN;
        double lastCamZ = Double.NaN;
        float lastYaw = Float.NaN;
        float lastPitch = Float.NaN;
        double lastFocus = -1D;
        int lastLimit = -1;
        boolean lastEnabled = false;
        int lastEntityCount = -1;
        int framesSinceRank;
        boolean budgetValid = false;

        void restore()
        {
            for (Form form : this.touched)
            {
                form.visible.setRuntimeValue(null);
            }

            for (Form form : this.culled)
            {
                form.visible.setRuntimeValue(null);
            }

            this.touched.clear();
        }

        void reset()
        {
            this.restore();

            this.lastCamX = Double.NaN;
            this.lastCamY = Double.NaN;
            this.lastCamZ = Double.NaN;
            this.lastYaw = Float.NaN;
            this.lastPitch = Float.NaN;
            this.lastFocus = -1D;
            this.lastLimit = -1;
            this.lastEntityCount = -1;
            this.lastEnabled = false;
            this.budgetValid = false;
            this.culled.clear();
            this.candidates.clear();
        }
    }

    private static class Candidate implements Comparable<Candidate>
    {
        public Form form;
        public double score;

        public Candidate(Form form, double score)
        {
            this.form = form;
            this.score = score;
        }

        public void set(Form form, double score)
        {
            this.form = form;
            this.score = score;
        }

        @Override
        public int compareTo(Candidate other)
        {
            return Double.compare(this.score, other.score);
        }
    }
}

package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.data.migration.FormStableIds;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.camera.data.Point;
import org.joml.Vector3d;
import mchorse.bbs_mod.camera.values.ValuePoint;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.core.ValueForm;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.categories.CategoryPath;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.entity.LivingEntity;

import java.util.List;

public class Replay extends ValueGroup
{
    public final ValueForm form = new ValueForm("form");
    public final ReplayKeyframes keyframes = new ReplayKeyframes("keyframes");
    public final FormProperties properties = new FormProperties("properties");
    public final Clips actions = new Clips("actions", BBSMod.getFactoryActionClips());
    public final ReplayPov pov = new ReplayPov("pov");

    public final ValueBoolean enabled = new ValueBoolean("enabled", true);
    public final ValueString category = new ValueString("category", "");
    public final ValueString label = new ValueString("label", "");
    public final ValueString nameTag = new ValueString("name_tag", "");
    public final ValueBoolean shadow = new ValueBoolean("shadow", true);
    public final ValueFloat shadowSize = new ValueFloat("shadow_size", 0.5F);
    public final ValueBoolean shadowFollow = new ValueBoolean("shadow_follow", false);
    public final ValuePoint shadowOffset = new ValuePoint("shadow_offset", new Point(0, 0, 0));
    public final ValueBoolean rainShelter = new ValueBoolean("rain_shelter", false);
    public final ValueInt looping = new ValueInt("looping", 0);

    public final ValueBoolean actor = new ValueBoolean("actor", false);
    public final ValueBoolean actorPickup = new ValueBoolean("actor_pickup", true);

    public final ValueBoolean saccadicMovement = new ValueBoolean("saccadic_movement", false);
    public final ValueBoolean fp = new ValueBoolean("fp", false);
    public final ValueBoolean relative = new ValueBoolean("relative", false);
    public final ValuePoint relativeOffset = new ValuePoint("relativeOffset", new Point(0, 0, 0));

    public final ValueInt lookAtMode = new ValueInt("look_at_mode", 0);
    public final ValueString lookAtTarget = new ValueString("look_at_target", "");
    public final ValueInt lookAtStyle = new ValueInt("look_at_style", 0);
    public final ValueInt lookAtSmooth = new ValueInt("look_at_smooth", 12, 2, 40);
    public final ValueBoolean lookAtBody = new ValueBoolean("look_at_body", true);

    public final ValueString aiFollowTarget = new ValueString("ai_follow_target", "");

    public final ValueFloat aiFollowDistance = new ValueFloat("ai_follow_distance", 1.2F, 0F, 16F);
    public final ValuePoint lookAtPoint = new ValuePoint("look_at_point", new Point(0, 0, 0));

    public final ReplayCrowdGlance crowdGlance = new ReplayCrowdGlance("crowd_glance");

    public final ValueBoolean axesPreview = new ValueBoolean("axes_preview", false);
    public final ValueString axesPreviewBone = new ValueString("axes_preview_bone", "");

    public Replay(String id)
    {
        super(id);

        this.add(this.form);
        this.add(this.keyframes);
        this.add(this.properties);
        this.add(this.actions);
        this.add(this.pov);

        this.add(this.enabled);
        this.add(this.category);
        this.add(this.label);
        this.add(this.nameTag);
        this.add(this.shadow);
        this.add(this.shadowSize);
        this.add(this.shadowFollow);
        this.add(this.shadowOffset);
        this.add(this.rainShelter);
        this.add(this.looping);

        this.add(this.actor);
        this.add(this.actorPickup);
        this.add(this.saccadicMovement);
        this.add(this.fp);
        this.add(this.relative);
        this.add(this.relativeOffset);

        this.add(this.lookAtMode);
        this.add(this.lookAtTarget);
        this.add(this.lookAtStyle);
        this.add(this.lookAtSmooth);
        this.add(this.lookAtBody);
        this.add(this.aiFollowTarget);
        this.add(this.aiFollowDistance);
        this.add(this.lookAtPoint);
        this.add(this.crowdGlance);

        this.add(this.axesPreview);
        this.add(this.axesPreviewBone);
    }

    public Vector3d getRelativeOrigin()
    {
        Point offset = this.relativeOffset.get();

        return new Vector3d(
            this.keyframes.x.interpolate(0F) + offset.x,
            this.keyframes.y.interpolate(0F) + offset.y,
            this.keyframes.z.interpolate(0F) + offset.z
        );
    }


    public static String normalizeCategory(String raw)
    {
        return CategoryPath.normalize(raw);
    }

    @Override
    public void fromData(BaseType data)
    {
        if (data.isMap())
        {
            FormStableIds.ensureReplay(data.asMap());
        }

        super.fromData(data);

        Form root = this.form.get();

        this.properties.migrateLegacySlice(root);

        if (root != null && data.isMap())
        {
            mchorse.bbs_mod.data.types.MapType map = data.asMap();

            for (String id : Form.BEHAVIOUR_IDS)
            {
                mchorse.bbs_mod.settings.values.base.BaseValue value = root.get(id);

                if (map.has(id) && value != null)
                {
                    value.fromData(map.get(id));
                }
            }
        }
    }

    public String getName()
    {
        String label = this.label.get();

        if (!label.isEmpty())
        {
            return label;
        }

        Form form = this.form.get();

        if (form == null)
        {
            return "-";
        }

        return form.getDisplayName();
    }

    public void shift(float tick)
    {
        this.keyframes.shift(tick);
        this.properties.shift(tick);
        this.actions.shift(tick);
        this.pov.shift(tick);
    }

    public float getLastKeyframeTick()
    {
        float last = -1F;

        for (KeyframeChannel<?> channel : this.keyframes.getChannels())
        {
            last = Math.max(last, lastTick(channel));
        }

        for (KeyframeChannel<?> channel : this.properties.tracks.values())
        {
            last = Math.max(last, lastTick(channel));
        }

        for (KeyframeChannel<?> channel : this.pov.getChannels())
        {
            last = Math.max(last, lastTick(channel));
        }

        return last;
    }

    private static float lastTick(KeyframeChannel<?> channel)
    {
        List<?> keyframes = channel.getKeyframes();

        return keyframes.isEmpty() ? -1F : ((Keyframe<?>) keyframes.get(keyframes.size() - 1)).getTick();
    }

    public void applyActions(LivingEntity actor, SuperFakePlayer fakePlayer, Film film, int tick)
    {
        List<Clip> clips = this.actions.getClips(tick);

        for (Clip clip : clips)
        {
            ((ActionClip) clip).apply(actor, fakePlayer, film, this, tick);
        }
    }

    public void applyClientActions(int tick, IEntity entity, Film film)
    {
        tick = this.getTick(tick);

        List<Clip> clips = this.actions.getClips(tick);

        for (Clip clip : clips)
        {
            if (clip instanceof ActionClip actionClip && actionClip.isClient())
            {
                actionClip.applyClient(entity, film, this, tick);
            }
        }
    }

    public int getTick(int tick)
    {
        return this.looping.get() > 0 ? tick % this.looping.get() : tick;
    }

    public float getTime(float time)
    {
        int loop = this.looping.get();

        if (loop <= 0)
        {
            return time;
        }

        int whole = (int) Math.floor(time);

        return whole % loop + (time - whole);
    }
}

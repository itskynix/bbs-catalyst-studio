package mchorse.bbs_mod.film.replays.tracks.behaviours;

import mchorse.bbs_mod.cubic.ik.IKControl;
import mchorse.bbs_mod.cubic.ik.IKControls;
import mchorse.bbs_mod.cubic.physics.PhysicsControl;
import mchorse.bbs_mod.cubic.physics.PhysicsControls;
import mchorse.bbs_mod.cubic.physics.WindControl;
import mchorse.bbs_mod.film.replays.tracks.TrackBehaviour;
import mchorse.bbs_mod.film.replays.tracks.TrackContext;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.film.replays.tracks.TrackKind;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.FormBone;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.Map;

public class ControlsTrack implements TrackBehaviour
{
    private final TrackKind kind;

    public ControlsTrack(TrackKind kind)
    {
        this.kind = kind;
    }

    @Override
    public IKeyframeFactory factory(TrackId track)
    {
        return switch (this.kind)
        {
            case IK_CONTROLS -> KeyframeFactories.IK;
            case PHYSICS_CONTROLS -> KeyframeFactories.PHYSICS;
            default -> KeyframeFactories.WIND;
        };
    }

    @Override
    public void apply(TrackContext context, TrackId track, KeyframeChannel channel, float tick, float blend)
    {
        if (!context.solvers())
        {
            return;
        }

        if (!(FormUtils.getForm(context.root(), track.formPath()) instanceof ModelForm modelForm))
        {
            return;
        }

        KeyframeSegment<?> segment = channel.find(tick);

        this.drop(modelForm);

        if (segment == null)
        {
            return;
        }

        Object value = segment.createInterpolated();

        if (value instanceof IKControls controls)
        {
            for (Map.Entry<String, IKControl> entry : controls.controls.entrySet())
            {
                modelForm.bones.getOrCreate(entry.getKey()).ik.setRuntimeValue(entry.getValue());
            }
        }
        else if (value instanceof PhysicsControls controls)
        {
            for (Map.Entry<String, PhysicsControl> entry : controls.controls.entrySet())
            {
                modelForm.bones.getOrCreate(entry.getKey()).physics.setRuntimeValue(entry.getValue());
            }
        }
        else if (value instanceof WindControl control)
        {
            modelForm.wind.setRuntimeValue(control);
        }
    }

    @Override
    public void reset(Form root, TrackId track)
    {
        if (FormUtils.getForm(root, track.formPath()) instanceof ModelForm modelForm)
        {
            this.drop(modelForm);
        }
    }

    private void drop(ModelForm form)
    {
        if (this.kind == TrackKind.WIND_CONTROLS)
        {
            form.wind.setRuntimeValue(null);

            return;
        }

        for (BaseValue value : form.bones.getAll())
        {
            if (value instanceof FormBone bone)
            {
                if (this.kind == TrackKind.IK_CONTROLS)
                {
                    bone.ik.setRuntimeValue(null);
                }
                else
                {
                    bone.physics.setRuntimeValue(null);
                }
            }
        }
    }
}

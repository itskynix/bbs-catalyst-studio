package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformSpace;
import mchorse.bbs_mod.film.FilmMatrices;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.utils.IWorldTransformProvider;
import mchorse.bbs_mod.utils.Pair;
import org.joml.Matrix4f;

public class FilmBoneWorldProvider implements IWorldTransformProvider
{
    private final UIFilmPanel panel;

    public FilmBoneWorldProvider(UIFilmPanel panel)
    {
        this.panel = panel;
    }

    @Override
    public boolean getWorldMatrix(Matrix4f out)
    {
        UIKeyframeEditor keyframeEditor = this.panel.replayEditor.keyframeEditor;
        Pair<String, TransformSpace> bone = keyframeEditor == null ? null : keyframeEditor.getBone();

        return bone != null && this.getWorldMatrix(bone.a, out);
    }

    private boolean getWorldMatrix(String bone, Matrix4f out)
    {
        UIReplaysEditor replayEditor = this.panel.replayEditor;
        Replay replay = replayEditor.getReplay();
        IEntity entity = this.panel.getController().getCurrentEntity();

        if (bone == null || replay == null || entity == null)
        {
            return false;
        }

        float transition = this.panel.getRunner().isRunning() && replayEditor.getContext() != null
            ? replayEditor.getContext().getTransition()
            : 0F;
        float tick = this.panel.getSceneWarp().sourceTime(this.panel.getCursor() + transition);
        Form form = entity.getForm();

        if (form != null)
        {
            replay.properties.applyProperties(form, tick);
        }

        Matrix4f matrix = FilmMatrices.getBoneCompositeMatrix(
            this.panel.getController().getEntities(), entity, replay, 0D, 0D, 0D, transition, bone, true
        );

        if (matrix == null)
        {
            return false;
        }

        out.set(matrix);

        return true;
    }
}

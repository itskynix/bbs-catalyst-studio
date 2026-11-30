package mchorse.bbs_mod.physics.client.collision;

import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.physics.collision.CollisionMode;
import mchorse.bbs_mod.physics.collision.CollisionSlot;
import mchorse.bbs_mod.physics.collision.FormCollision;
import mchorse.bbs_mod.physics.collision.FormCollisions;
import mchorse.bbs_mod.physics.forms.FormTreeWalk;
import mchorse.bbs_mod.physics.forms.PhysicsForms;
import mchorse.bbs_mod.physics.structure.StructureDestruction;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public final class CollisionCollector
{
    public record Piece(String path, String label, List<CollisionShapes.SubShape> shapes)
    {}

    private CollisionCollector()
    {}

    public static List<Piece> collectActor(Form root, MatrixCache matrices)
    {
        return collect(root, "", matrices, true, false);
    }

    public static List<Piece> collectBody(Form body, String path, MatrixCache matrices)
    {
        return collect(body, path, matrices, true, true);
    }

    public static List<Piece> collectBodyOrBounds(Form body, String path, MatrixCache matrices)
    {
        List<Piece> pieces = collectBody(body, path, matrices);

        if (!pieces.isEmpty())
        {
            return pieces;
        }

        if (body instanceof ModelForm modelForm)
        {
            ModelInstance instance = ModelFormRenderer.getModel(modelForm);
            IModel model = instance == null ? null : instance.model;

            if (model != null)
            {
                for (String bone : model.getAllGroupKeys())
                {
                    String bonePath = StringUtils.combinePaths(path, bone);

                    add(pieces, bonePath, bone, CollisionShapes.ofBone(model, bone, CollisionSlot.AUTO, frameScale(matrices, bonePath), null));
                }
            }

            return pieces;
        }

        CollisionSlot self = new CollisionSlot(CollisionMode.SHAPES, FormBounds.of(body));

        add(pieces, path, body.getDisplayName(), CollisionShapes.ofSelf(self, frameScale(matrices, path)));

        return pieces;
    }

    public static List<Piece> collectAll(Form root, MatrixCache matrices)
    {
        return collect(root, "", matrices, false, false);
    }

    private static List<Piece> collect(Form root, String path, MatrixCache matrices, boolean stopAtBodies, boolean enterRoot)
    {
        List<Piece> pieces = new ArrayList<>();

        FormTreeWalk.walk(root, path, (form, formPath, anchor) ->
        {
            if (stopAtBodies && !(enterRoot && form == root)
                && (PhysicsForms.isBody(form) || StructureDestruction.isEnabled(form)))
            {
                return false;
            }

            collectForm(form, formPath, matrices, pieces);

            return true;
        });

        return pieces;
    }

    private static void collectForm(Form form, String path, MatrixCache matrices, List<Piece> pieces)
    {
        if (StructureDestruction.isEnabled(form)) return;

        FormCollision collision = FormCollisions.get(form);

        if (collision.isEmpty())
        {
            return;
        }

        CollisionSlot self = collision.get(FormCollision.SELF);

        if (self.mode() == CollisionMode.SHAPES)
        {
            add(pieces, path, form.getDisplayName(), CollisionShapes.ofSelf(self, frameScale(matrices, path)));
        }

        if (!(form instanceof ModelForm modelForm))
        {
            return;
        }

        ModelInstance instance = ModelFormRenderer.getModel(modelForm);
        IModel model = instance == null ? null : instance.model;

        if (model == null)
        {
            return;
        }

        Collection<String> known = model.getAllGroupKeys();

        TextureAlpha alpha = null;
        boolean alphaResolved = false;

        for (Map.Entry<String, CollisionSlot> entry : collision.slots().entrySet())
        {
            String bone = entry.getKey();

            if (bone.equals(FormCollision.SELF) || !known.contains(bone))
            {
                continue;
            }

            if (entry.getValue().mode() == CollisionMode.PIXELS && !alphaResolved)
            {
                Link texture = modelForm.texture.get();

                alpha = TextureAlpha.of(texture == null ? instance.getTexture() : texture);
                alphaResolved = true;
            }

            String bonePath = StringUtils.combinePaths(path, bone);

            add(pieces, bonePath, bone, CollisionShapes.ofBone(model, bone, entry.getValue(), frameScale(matrices, bonePath), alpha));
        }
    }

    private static void add(List<Piece> pieces, String path, String label, List<CollisionShapes.SubShape> shapes)
    {
        if (!shapes.isEmpty())
        {
            pieces.add(new Piece(path, label, shapes));
        }
    }

    private static Vector3f frameScale(MatrixCache matrices, String path)
    {
        MatrixCacheEntry entry = matrices == null ? null : matrices.get(path);
        Matrix4f matrix = entry == null ? null : entry.matrix();

        if (matrix == null)
        {
            return new Vector3f(1F);
        }

        Vector3f scale = matrix.getScale(new Vector3f());

        if (scale.x < 1.0e-4F || scale.y < 1.0e-4F || scale.z < 1.0e-4F)
        {
            return new Vector3f(1F);
        }

        return scale;
    }
}

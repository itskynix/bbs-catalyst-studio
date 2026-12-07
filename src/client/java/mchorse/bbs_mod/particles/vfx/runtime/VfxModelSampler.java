package mchorse.bbs_mod.particles.vfx.runtime;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.ParticleForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.particles.vfx.data.VfxEmitter;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public final class VfxModelSampler
{
    private static final List<ModelGroup> TEMP_GROUPS = new ArrayList<>();
    private static final Matrix4f TEMP_MAT = new Matrix4f();
    private static final Vector3f TEMP_VEC = new Vector3f();

    private VfxModelSampler()
    {}

    public static ModelInstance findParentModel(ParticleForm form)
    {
        if (form == null)
        {
            return null;
        }

        Form parent = form.getParentForm();

        while (parent != null)
        {
            if (parent instanceof ModelForm modelForm)
            {
                return ModelFormRenderer.getModel(modelForm);
            }

            parent = parent.getParentForm();
        }

        return null;
    }

    public static void sample(ModelInstance model, String boneFilter, VfxEmitter.ModelSampleMode mode, VfxRandom rng, float[] outPos)
    {
        if (model == null || !(model.model instanceof Model cubicModel))
        {
            sampleFallbackHumanoid(mode, rng, outPos);

            return;
        }

        TEMP_GROUPS.clear();

        if (boneFilter != null && !boneFilter.isEmpty())
        {
            ModelGroup direct = cubicModel.getGroup(boneFilter);

            if (direct != null && !direct.cubes.isEmpty())
            {
                TEMP_GROUPS.add(direct);
            }
        }

        if (TEMP_GROUPS.isEmpty())
        {
            for (ModelGroup g : cubicModel.getAllGroups())
            {
                if (g.visible && !g.cubes.isEmpty())
                {
                    TEMP_GROUPS.add(g);
                }
            }
        }

        if (TEMP_GROUPS.isEmpty())
        {
            sampleFallbackHumanoid(mode, rng, outPos);

            return;
        }

        ModelGroup group = TEMP_GROUPS.get((int) (rng.nextFloat() * TEMP_GROUPS.size()));
        ModelCube cube = group.cubes.get((int) (rng.nextFloat() * group.cubes.size()));

        float ox = cube.origin.x / 16.0F;
        float oy = cube.origin.y / 16.0F;
        float oz = cube.origin.z / 16.0F;
        float sx = cube.size.x / 16.0F;
        float sy = cube.size.y / 16.0F;
        float sz = cube.size.z / 16.0F;

        float lx = rng.nextFloat();
        float ly = rng.nextFloat();
        float lz = rng.nextFloat();

        if (mode == VfxEmitter.ModelSampleMode.FULL_SURFACE)
        {
            int face = (int) (rng.nextFloat() * 6F);

            switch (face)
            {
                case 0 -> lx = 0F;
                case 1 -> lx = 1F;
                case 2 -> ly = 0F;
                case 3 -> ly = 1F;
                case 4 -> lz = 0F;
                default -> lz = 1F;
            }
        }
        else if (mode == VfxEmitter.ModelSampleMode.EDGES)
        {
            int axis = (int) (rng.nextFloat() * 3F);

            if (axis == 0)
            {
                ly = rng.nextFloat() < 0.5F ? 0F : 1F;
                lz = rng.nextFloat() < 0.5F ? 0F : 1F;
            }
            else if (axis == 1)
            {
                lx = rng.nextFloat() < 0.5F ? 0F : 1F;
                lz = rng.nextFloat() < 0.5F ? 0F : 1F;
            }
            else
            {
                lx = rng.nextFloat() < 0.5F ? 0F : 1F;
                ly = rng.nextFloat() < 0.5F ? 0F : 1F;
            }
        }

        TEMP_VEC.set(ox + lx * sx, oy + ly * sy, oz + lz * sz);

        TEMP_MAT.identity();
        accumulateGroupMatrix(group, TEMP_MAT);
        TEMP_MAT.transformPosition(TEMP_VEC);

        outPos[0] = TEMP_VEC.x;
        outPos[1] = TEMP_VEC.y;
        outPos[2] = TEMP_VEC.z;
    }

    private static void accumulateGroupMatrix(ModelGroup group, Matrix4f mat)
    {
        if (group.parent != null)
        {
            accumulateGroupMatrix(group.parent, mat);
        }

        float px = group.initial.translate.x / 16.0F;
        float py = group.initial.translate.y / 16.0F;
        float pz = group.initial.translate.z / 16.0F;

        mat.translate(px, py, pz);
        mat.translate(group.current.translate.x / 16.0F, group.current.translate.y / 16.0F, group.current.translate.z / 16.0F);
        mat.rotateZYX(group.current.rotate.z, group.current.rotate.y, group.current.rotate.x);
        mat.scale(group.current.scale.x, group.current.scale.y, group.current.scale.z);
    }

    private static void sampleFallbackHumanoid(VfxEmitter.ModelSampleMode mode, VfxRandom rng, float[] outPos)
    {
        float lx = rng.nextFloat();
        float ly = rng.nextFloat();
        float lz = rng.nextFloat();

        if (mode == VfxEmitter.ModelSampleMode.FULL_SURFACE)
        {
            int face = (int) (rng.nextFloat() * 6F);

            switch (face)
            {
                case 0 -> lx = 0F;
                case 1 -> lx = 1F;
                case 2 -> ly = 0F;
                case 3 -> ly = 1F;
                case 4 -> lz = 0F;
                default -> lz = 1F;
            }
        }
        else if (mode == VfxEmitter.ModelSampleMode.EDGES)
        {
            int axis = (int) (rng.nextFloat() * 3F);

            if (axis == 0)
            {
                ly = rng.nextFloat() < 0.5F ? 0F : 1F;
                lz = rng.nextFloat() < 0.5F ? 0F : 1F;
            }
            else if (axis == 1)
            {
                lx = rng.nextFloat() < 0.5F ? 0F : 1F;
                lz = rng.nextFloat() < 0.5F ? 0F : 1F;
            }
            else
            {
                lx = rng.nextFloat() < 0.5F ? 0F : 1F;
                ly = rng.nextFloat() < 0.5F ? 0F : 1F;
            }
        }

        outPos[0] = -0.3F + lx * 0.6F;
        outPos[1] = ly * 1.8F;
        outPos[2] = -0.2F + lz * 0.4F;
    }
}

package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.blocks.collision.CollisionVoxelizer;
import mchorse.bbs_mod.blocks.collision.ModelCollision;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.blocks.entities.ModelBody;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.bobj.BOBJArmature;
import mchorse.bbs_mod.bobj.BOBJLoader;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelMesh;
import mchorse.bbs_mod.cubic.data.model.ModelQuad;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.cubic.render.CubicCubeRenderer;
import mchorse.bbs_mod.cubic.render.CubicRenderer;
import mchorse.bbs_mod.cubic.render.ICubicRenderer;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.structure.StructureManager;
import mchorse.bbs_mod.forms.structure.StructureRenderData;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.world.EmptyBlockView;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.List;
import java.util.Map;

/**
 * Reads the geometry of a model block's form and bakes it into the block's collision boxes.
 */
public class ModelCollisionBaker
{
    private static final float AXIS_EPSILON = 1.0e-4F;

    private final CollisionVoxelizer voxelizer;

    private ModelCollisionBaker(CollisionVoxelizer voxelizer)
    {
        this.voxelizer = voxelizer;
    }

    public static void collect(Form form, World world, CollisionVoxelizer voxelizer)
    {
        new ModelCollisionBaker(voxelizer).form(form, new StubEntity(world), new MatrixStack());
    }

    public static Outcome bake(ModelBlockEntity entity)
    {
        ModelProperties properties = entity.getProperties();
        ModelBody body = properties.getBody();
        ModelCollision collision = body.getCollision();
        Form form = properties.getForm();

        if (body.getHitboxMode() != ModelBody.HitboxMode.MODEL)
        {
            collision.clear();

            return Outcome.UNCHANGED;
        }

        int source = fingerprint(form, properties);

        if (!collision.isEmpty() && collision.getSource() == source)
        {
            return Outcome.UNCHANGED;
        }

        CollisionVoxelizer.Result result = null;

        try
        {
            if (form != null)
            {
                ModelCollisionBaker baker = new ModelCollisionBaker(new CollisionVoxelizer());
                MatrixStack stack = new MatrixStack();

                stack.translate(0.5F, 0F, 0.5F);
                MatrixStackUtils.applyTransform(stack, properties.getTransform());
                baker.form(form, new StubEntity(entity.getWorld()), stack);

                result = baker.voxelizer.bake();
            }
        }
        catch (Exception e)
        {
            BBSMod.LOGGER.error("Failed to bake model collision at " + entity.getPos(), e);
        }

        if (result == null)
        {
            collision.clear();

            return Outcome.FAILED;
        }

        collision.set(result, source);

        return Outcome.BAKED;
    }

    private static int fingerprint(Form form, ModelProperties properties)
    {
        String data = form == null ? "" : String.valueOf(FormUtils.toData(form));

        return 31 * data.hashCode() + properties.getTransform().toData().toString().hashCode();
    }

    /* Boxes staying axis aligned can be filled exactly, rotated ones are voxelized by their faces */
    private static boolean isAxisAligned(Matrix4f matrix)
    {
        Vector3f column = new Vector3f();

        for (int i = 0; i < 3; i++)
        {
            matrix.getColumn(i, column).absolute();

            float limit = column.length() * AXIS_EPSILON;
            int axes = (column.x > limit ? 1 : 0) + (column.y > limit ? 1 : 0) + (column.z > limit ? 1 : 0);

            if (axes > 1)
            {
                return false;
            }
        }

        return true;
    }

    private void form(Form form, IEntity entity, MatrixStack stack)
    {
        FormRenderer<?> renderer = FormUtilsClient.getRenderer(form);

        if (renderer == null || !form.visible.get())
        {
            return;
        }

        stack.push();
        renderer.applyTransforms(stack, false, 0F);

        MatrixCache bones = null;

        if (form instanceof ModelForm && renderer instanceof ModelFormRenderer modelRenderer)
        {
            ModelInstance model = modelRenderer.getModel();

            if (model != null && model.model != null)
            {
                modelRenderer.poseForBake(entity, model);
                stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
                this.model(model, stack);

                bones = new MatrixCache();
                model.captureMatrices(bones);
            }
        }
        else if (form instanceof StructureForm structure)
        {
            this.structure(structure, stack);
        }
        else if (form instanceof BlockForm block)
        {
            stack.push();
            stack.translate(-0.5F, 0F, -0.5F);
            this.block(block.blockState.get(), 0, 0, 0, stack.peek().getPositionMatrix());
            stack.pop();
        }

        for (BodyPart part : form.parts.getAllTyped())
        {
            if (part.getForm() == null)
            {
                continue;
            }

            stack.push();

            if (bones != null)
            {
                Matrix4f matrix = part.filterBoneMatrix(bones.get(part.bone.get()).matrix());

                if (matrix != null)
                {
                    MatrixStackUtils.multiply(stack, matrix);
                }
                else
                {
                    stack.multiply(RotationAxis.POSITIVE_Y.rotation(MathUtils.PI));
                }
            }

            MatrixStackUtils.applyTransform(stack, part.transform.get());
            this.form(part.getForm(), part.getRenderEntity(entity), stack);
            stack.pop();
        }

        stack.pop();
    }

    private void model(ModelInstance instance, MatrixStack stack)
    {
        if (instance.model instanceof Model model)
        {
            CubicRenderer.processRenderModel(new Collector(), null, stack, model);
        }
        else if (instance.model instanceof BOBJModel model)
        {
            this.armature(model, stack.peek().getPositionMatrix());
        }
    }

    private void armature(BOBJModel model, Matrix4f matrix)
    {
        BOBJArmature armature = model.getArmature();

        armature.setupMatrices();

        for (BOBJLoader.CompiledData mesh : model.getMeshes())
        {
            Vector3f[] triangle = {new Vector3f(), new Vector3f(), new Vector3f()};

            for (int i = 0, c = mesh.posData.length / 3; i < c; i++)
            {
                matrix.transformPosition(this.skin(mesh, armature, i), triangle[i % 3]);

                if (i % 3 == 2)
                {
                    this.voxelizer.triangle(triangle[0], triangle[1], triangle[2]);
                }
            }
        }
    }

    private Vector3f skin(BOBJLoader.CompiledData mesh, BOBJArmature armature, int i)
    {
        Vector4f result = new Vector4f(0F, 0F, 0F, 0F);
        Vector4f sum = new Vector4f();
        float x = mesh.posData[i * 3];
        float y = mesh.posData[i * 3 + 1];
        float z = mesh.posData[i * 3 + 2];

        for (int w = 0; w < 4; w++)
        {
            float weight = mesh.weightData[i * 4 + w];

            if (weight > 0F)
            {
                armature.matrices[mesh.boneIndexData[i * 4 + w]].transform(sum.set(x, y, z, 1F));
                result.add(sum.mul(weight));
            }
        }

        return result.w == 0F ? new Vector3f(x, y, z) : new Vector3f(result.x, result.y, result.z).div(result.w);
    }

    private void structure(StructureForm form, MatrixStack stack)
    {
        StructureRenderData data = StructureManager.get(form.structure.get());

        if (data == null)
        {
            return;
        }

        Vector3f origin = form.origin.get();

        stack.push();
        stack.translate(-data.size.getX() / 2F - origin.x, -origin.y, -data.size.getZ() / 2F - origin.z);

        Matrix4f matrix = stack.peek().getPositionMatrix();

        for (Map.Entry<BlockPos, BlockState> entry : data.getBlocks().entrySet())
        {
            BlockPos pos = entry.getKey();

            this.block(entry.getValue(), pos.getX(), pos.getY(), pos.getZ(), matrix);
        }

        stack.pop();
    }

    private void block(BlockState state, int x, int y, int z, Matrix4f matrix)
    {
        if (state == null)
        {
            return;
        }

        for (Box box : state.getCollisionShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).getBoundingBoxes())
        {
            this.box(box.offset(x, y, z), matrix);
        }
    }

    private void box(Box box, Matrix4f matrix)
    {
        Vector3f[] corners = new Vector3f[8];

        for (int i = 0; i < 8; i++)
        {
            corners[i] = matrix.transformPosition(new Vector3f(
                (float) ((i & 1) == 0 ? box.minX : box.maxX),
                (float) ((i & 2) == 0 ? box.minY : box.maxY),
                (float) ((i & 4) == 0 ? box.minZ : box.maxZ)
            ));
        }

        if (isAxisAligned(matrix))
        {
            this.voxelizer.solid(corners[0], corners[7]);

            return;
        }

        int[][] faces = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};

        for (int[] face : faces)
        {
            this.voxelizer.triangle(corners[face[0]], corners[face[1]], corners[face[2]]);
            this.voxelizer.triangle(corners[face[0]], corners[face[2]], corners[face[3]]);
        }
    }

    public static enum Outcome
    {
        UNCHANGED, BAKED, FAILED;
    }

    private class Collector implements ICubicRenderer
    {
        @Override
        public boolean renderGroup(BufferBuilder builder, MatrixStack stack, ModelGroup group, Model model)
        {
            for (ModelCube cube : group.cubes)
            {
                stack.push();
                CubicCubeRenderer.moveToPivot(stack, cube.pivot);
                CubicCubeRenderer.rotate(stack, cube.rotate);
                CubicCubeRenderer.moveBackFromPivot(stack, cube.pivot);

                for (ModelQuad quad : cube.quads)
                {
                    this.quad(quad, stack.peek().getPositionMatrix());
                }

                stack.pop();
            }

            for (ModelMesh mesh : group.meshes)
            {
                stack.push();
                CubicCubeRenderer.moveToPivot(stack, mesh.origin);
                CubicCubeRenderer.rotate(stack, mesh.rotate);
                CubicCubeRenderer.moveBackFromPivot(stack, mesh.origin);
                this.mesh(mesh.baseData.vertices, stack.peek().getPositionMatrix());
                stack.pop();
            }

            return false;
        }

        private void quad(ModelQuad quad, Matrix4f matrix)
        {
            for (int i = 2; i < quad.vertices.size(); i++)
            {
                ModelCollisionBaker.this.voxelizer.triangle(
                    matrix.transformPosition(new Vector3f(quad.vertices.get(0).vertex)),
                    matrix.transformPosition(new Vector3f(quad.vertices.get(i - 1).vertex)),
                    matrix.transformPosition(new Vector3f(quad.vertices.get(i).vertex))
                );
            }
        }

        private void mesh(List<Vector3f> vertices, Matrix4f matrix)
        {
            for (int i = 0; i + 2 < vertices.size(); i += 3)
            {
                ModelCollisionBaker.this.voxelizer.triangle(
                    matrix.transformPosition(new Vector3f(vertices.get(i))),
                    matrix.transformPosition(new Vector3f(vertices.get(i + 1))),
                    matrix.transformPosition(new Vector3f(vertices.get(i + 2)))
                );
            }
        }
    }
}

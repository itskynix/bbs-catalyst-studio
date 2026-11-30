package mchorse.bbs_mod.cubic.weld;

import mchorse.bbs_mod.cubic.data.model.CubeFace;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelQuad;
import mchorse.bbs_mod.cubic.data.model.ModelVertex;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public class WeldBinding
{
    private static final float EPS_SQ = 1.0e-6F;

    public final ModelGroup sourceGroup;
    public final ModelGroup targetGroup;
    public final List<Layer> layers;

    private WeldBinding(ModelGroup sourceGroup, ModelGroup targetGroup, List<Layer> layers)
    {
        this.sourceGroup = sourceGroup;
        this.targetGroup = targetGroup;
        this.layers = layers;
    }

    public enum Issue
    {
        SOURCE_BONE,
        TARGET_BONE,

        SAME_BONE,

        SOURCE_FACE,
        TARGET_FACE,

        SOURCE_CUBES,
        TARGET_CUBES
    }

    public static Issue diagnose(Model model, ModelWeld weld)
    {
        if (model.getGroup(weld.sourceBone) == null) return Issue.SOURCE_BONE;
        if (model.getGroup(weld.targetBone) == null) return Issue.TARGET_BONE;
        if (model.getGroup(weld.sourceBone) == model.getGroup(weld.targetBone)) return Issue.SAME_BONE;
        if (CubeFace.fromName(weld.sourceFace) == null) return Issue.SOURCE_FACE;
        if (CubeFace.fromName(weld.targetFace) == null) return Issue.TARGET_FACE;

        if (facedCubes(model.getGroup(weld.sourceBone), CubeFace.fromName(weld.sourceFace)).isEmpty()) return Issue.SOURCE_CUBES;
        if (facedCubes(model.getGroup(weld.targetBone), CubeFace.fromName(weld.targetFace)).isEmpty()) return Issue.TARGET_CUBES;

        return null;
    }

    public static WeldBinding resolve(Model model, ModelWeld weld)
    {
        if (diagnose(model, weld) != null)
        {
            return null;
        }

        CubeFace sourceFace = CubeFace.fromName(weld.sourceFace);
        CubeFace targetFace = CubeFace.fromName(weld.targetFace);
        ModelGroup sourceGroup = model.getGroup(weld.sourceBone);
        ModelGroup targetGroup = model.getGroup(weld.targetBone);

        List<ModelCube> sourceCubes = facedCubes(sourceGroup, sourceFace);
        List<ModelCube> targetCubes = facedCubes(targetGroup, targetFace);
        List<Layer> layers = new ArrayList<>();

        Matrix4f sourceGroupRest = restWorldMatrix(sourceGroup);
        Matrix4f targetGroupRest = restWorldMatrix(targetGroup);
        Vector3f[][] sourceRestWorld = restFaceCorners(sourceGroupRest, sourceCubes, sourceFace);
        Vector3f[][] targetRestWorld = restFaceCorners(targetGroupRest, targetCubes, targetFace);

        float targetShare = isAncestor(sourceGroup, targetGroup) ? 1F - weld.parentShare : weld.parentShare;

        for (int[] pair : pairByRestFit(sourceRestWorld, targetRestWorld))
        {
            layers.add(new Layer(
                sourceCubes.get(pair[0]), sourceFace, sourceGroupRest, sourceRestWorld[pair[0]],
                targetCubes.get(pair[1]), targetFace, targetGroupRest, targetRestWorld[pair[1]],
                weld, targetShare
            ));
        }

        return layers.isEmpty() ? null : new WeldBinding(sourceGroup, targetGroup, layers);
    }

    public static boolean hasActiveSeam(List<WeldBinding> welds, ModelGroup group)
    {
        for (WeldBinding weld : welds)
        {
            if (weld.sourceGroup != group && weld.targetGroup != group)
            {
                continue;
            }

            for (Layer layer : weld.layers)
            {
                if (layer.seamReady && !layer.identity)
                {
                    return true;
                }
            }
        }

        return false;
    }

    private static List<ModelCube> facedCubes(ModelGroup group, CubeFace face)
    {
        List<ModelCube> cubes = new ArrayList<>();

        for (ModelCube cube : group.cubes)
        {
            if (faceQuad(cube, face) != null)
            {
                cubes.add(cube);
            }
        }

        return cubes;
    }

    private static Vector3f[][] restFaceCorners(Matrix4f groupRest, List<ModelCube> cubes, CubeFace face)
    {
        Vector3f[][] corners = new Vector3f[cubes.size()][];

        for (int i = 0; i < cubes.size(); i++)
        {
            corners[i] = transformCorners(restCubeMatrix(groupRest, cubes.get(i)), faceCorners(cubes.get(i), face));
        }

        return corners;
    }

    private static List<int[]> pairByRestFit(Vector3f[][] sources, Vector3f[][] targets)
    {
        float[][] fit = new float[sources.length][targets.length];
        List<int[]> candidates = new ArrayList<>();

        for (int s = 0; s < sources.length; s++)
        {
            for (int t = 0; t < targets.length; t++)
            {
                fit[s][t] = matchDistance(sources[s], targets[t], matchCorners(sources[s], targets[t]));
                candidates.add(new int[] {s, t});
            }
        }

        candidates.sort((a, b) ->
        {
            int byFit = Float.compare(fit[a[0]][a[1]], fit[b[0]][b[1]]);

            if (byFit != 0) return byFit;
            if (a[0] != b[0]) return Integer.compare(a[0], b[0]);

            return Integer.compare(a[1], b[1]);
        });

        boolean[] sourceUsed = new boolean[sources.length];
        boolean[] targetUsed = new boolean[targets.length];
        List<int[]> pairs = new ArrayList<>();

        for (int[] pair : candidates)
        {
            if (!sourceUsed[pair[0]] && !targetUsed[pair[1]])
            {
                sourceUsed[pair[0]] = true;
                targetUsed[pair[1]] = true;
                pairs.add(pair);
            }
        }

        return pairs;
    }

    private static boolean isAncestor(ModelGroup ancestor, ModelGroup group)
    {
        for (ModelGroup parent = group.parent; parent != null; parent = parent.parent)
        {
            if (parent == ancestor)
            {
                return true;
            }
        }

        return false;
    }

    private static Matrix4f restWorldMatrix(ModelGroup group)
    {
        Matrix4f matrix = group.parent != null ? restWorldMatrix(group.parent) : new Matrix4f();
        Vector3f pivot = group.initial.translate;
        Vector3f rotate = group.initial.rotate;
        Vector3f scale = group.initial.scale;

        matrix.translate(pivot.x / 16F, pivot.y / 16F, pivot.z / 16F);

        if (group.initial.rotationMode == Transform.RotationMode.QUATERNION)
        {
            matrix.rotate(group.initial.quat);
        }
        else if (rotate.x != 0F || rotate.y != 0F || rotate.z != 0F)
        {
            matrix.rotate(Matrices.toLocalRotationZYXDegrees(rotate));
        }

        matrix.scale(scale.x, scale.y, scale.z);
        matrix.translate(-pivot.x / 16F, -pivot.y / 16F, -pivot.z / 16F);

        return matrix;
    }

    private static Matrix4f restCubeMatrix(Matrix4f groupMatrix, ModelCube cube)
    {
        Matrix4f matrix = new Matrix4f(groupMatrix);
        Vector3f pivot = cube.pivot;
        Vector3f rotate = cube.rotate;

        matrix.translate(pivot.x / 16F, pivot.y / 16F, pivot.z / 16F);

        if (rotate.x != 0F || rotate.y != 0F || rotate.z != 0F)
        {
            matrix.rotateZ(MathUtils.toRad(rotate.z)).rotateY(MathUtils.toRad(rotate.y)).rotateX(MathUtils.toRad(rotate.x));
        }

        matrix.translate(-pivot.x / 16F, -pivot.y / 16F, -pivot.z / 16F);

        return matrix;
    }

    private static final int[][] PERMUTATIONS = permutations();

    private static int[][] permutations()
    {
        int[][] result = new int[24][];
        int n = 0;

        for (int a = 0; a < 4; a++)
        {
            for (int b = 0; b < 4; b++)
            {
                for (int c = 0; c < 4; c++)
                {
                    for (int d = 0; d < 4; d++)
                    {
                        if (a != b && a != c && a != d && b != c && b != d && c != d)
                        {
                            result[n++] = new int[] {a, b, c, d};
                        }
                    }
                }
            }
        }

        return result;
    }

    private static int[] matchCorners(Vector3f[] sourceRest, Vector3f[] targetRest)
    {
        int[] best = PERMUTATIONS[0];
        float bestScore = Float.MAX_VALUE;

        for (int[] permutation : PERMUTATIONS)
        {
            float score = matchDistance(sourceRest, targetRest, permutation);

            if (score < bestScore)
            {
                bestScore = score;
                best = permutation;
            }
        }

        return best.clone();
    }

    private static float matchDistance(Vector3f[] sourceRest, Vector3f[] targetRest, int[] sourceToTarget)
    {
        float score = 0F;

        for (int r = 0; r < sourceToTarget.length; r++)
        {
            score += sourceRest[r].distanceSquared(targetRest[sourceToTarget[r]]);
        }

        return score;
    }

    private static Vector3f average(Vector3f[] points)
    {
        Vector3f sum = new Vector3f();

        for (Vector3f point : points)
        {
            sum.add(point);
        }

        return sum.mul(1F / points.length);
    }

    private static Vector3f[] transformCorners(Matrix4f matrix, Vector3f[] corners)
    {
        Vector3f[] world = new Vector3f[corners.length];

        for (int i = 0; i < corners.length; i++)
        {
            world[i] = matrix.transformPosition(corners[i], new Vector3f());
        }

        return world;
    }

    private static Vector3f[] faceCorners(ModelCube cube, CubeFace face)
    {
        ModelQuad quad = faceQuad(cube, face);
        Vector3f[] corners = new Vector3f[4];

        for (int i = 0; i < 4; i++)
        {
            corners[i] = new Vector3f(quad.vertices.get(i).vertex);
        }

        return corners;
    }

    private static float axisExtent(ModelCube cube, Vector3f normal)
    {
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;

        for (ModelQuad quad : cube.quads)
        {
            for (ModelVertex vertex : quad.vertices)
            {
                float projection = vertex.vertex.dot(normal);

                min = Math.min(min, projection);
                max = Math.max(max, projection);
            }
        }

        return max - min;
    }

    private static ModelQuad faceQuad(ModelCube cube, CubeFace face)
    {
        for (ModelQuad quad : cube.quads)
        {
            if (quad.vertices.size() == 4 && quad.normal.distanceSquared(face.normal) < EPS_SQ)
            {
                return quad;
            }
        }

        return null;
    }

    public static class Layer
    {
        private static final float IDENTITY_EPS_SQ = 1.0e-6F;

        public final ModelCube sourceCube;
        public final ModelCube targetCube;

        public final Vector3f[] sourceCorners;
        public final Vector3f[] targetCorners;

        public final Vector3f targetFaceNormal;
        public final Vector3f sourceFaceNormal;

        public final float targetWeldPlane;
        public final float sourceWeldPlane;

        public final float targetAxisExtent;
        public final float sourceAxisExtent;

        public final float maxBend;

        public final float falloff;

        public final float targetShare;

        public final boolean twist;

        public final boolean smooth;

        private final float restTwist;

        public final Vector3f[] capturedSourceWorld = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
        public final Vector3f[] capturedTargetWorld = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};

        public final Vector3f capturedTargetNormalWorld = new Vector3f();

        public final Vector3f capturedTargetBoneAxis = new Vector3f();
        public final Vector3f capturedSourceBoneAxis = new Vector3f();

        public final int[] sourceToTarget;

        public final Vector3f[] seam = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};

        public boolean sourceCaptured;
        public boolean targetCaptured;
        public boolean seamReady;

        public boolean identity;

        private Layer(ModelCube sourceCube, CubeFace sourceFace, Matrix4f sourceGroupRest, Vector3f[] sourceRestWorld, ModelCube targetCube, CubeFace targetFace, Matrix4f targetGroupRest, Vector3f[] targetRestWorld, ModelWeld weld, float targetShare)
        {
            this.sourceCube = sourceCube;
            this.targetCube = targetCube;
            this.sourceCorners = faceCorners(sourceCube, sourceFace);
            this.targetCorners = faceCorners(targetCube, targetFace);
            this.sourceToTarget = matchCorners(sourceRestWorld, targetRestWorld);
            this.targetFaceNormal = new Vector3f(targetFace.normal);
            this.sourceFaceNormal = new Vector3f(sourceFace.normal);
            this.targetWeldPlane = this.targetCorners[0].dot(this.targetFaceNormal);
            this.sourceWeldPlane = this.sourceCorners[0].dot(this.sourceFaceNormal);
            this.targetAxisExtent = axisExtent(targetCube, this.targetFaceNormal);
            this.sourceAxisExtent = axisExtent(sourceCube, this.sourceFaceNormal);
            this.maxBend = (float) Math.toRadians(weld.maxAngle);
            this.falloff = weld.seamFalloff;
            this.targetShare = targetShare;
            this.twist = weld.twist;
            this.smooth = weld.smooth;

            Vector3f restSourceAxis = sourceGroupRest.transformDirection(new Vector3f(this.sourceFaceNormal)).normalize();
            Vector3f restTargetAxis = targetGroupRest.transformDirection(new Vector3f(this.targetFaceNormal)).normalize();

            this.restTwist = this.twistBetween(sourceRestWorld, targetRestWorld, restSourceAxis, restTargetAxis);
        }

        public void resetCapture()
        {
            this.sourceCaptured = false;
            this.targetCaptured = false;
            this.seamReady = false;
        }

        public void computeSeam()
        {
            if (!this.sourceCaptured || !this.targetCaptured)
            {
                return;
            }

            Vector3f normal = new Vector3f(this.capturedTargetNormalWorld);
            Vector3f center = average(this.capturedTargetWorld);
            Vector3f across = this.foldAxis(normal, center);

            if (across == null)
            {
                for (int k = 0; k < this.seam.length; k++)
                {
                    this.seam[k].set(this.capturedTargetWorld[k]);
                }
            }
            else
            {
                float tilt = Math.min(this.effectiveBend() * this.targetShare, TILT_CAP);
                float tanShear = (float) Math.tan(tilt);

                for (int k = 0; k < this.seam.length; k++)
                {
                    Vector3f target = this.capturedTargetWorld[k];
                    float position = (target.x - center.x) * across.x + (target.y - center.y) * across.y + (target.z - center.z) * across.z;

                    this.seam[k].set(normal).mul(position * tanShear).add(target);
                }
            }

            this.applyTwist();

            this.identity = this.seamMatchesRigid();
            this.seamReady = true;
        }

        private void applyTwist()
        {
            if (!this.twist)
            {
                return;
            }

            float bend = this.bendAngle();

            float fade = MathUtils.clamp((TWIST_FADE_END - bend) / (TWIST_FADE_END - TWIST_FADE_START), 0F, 1F);

            if (fade <= 0F)
            {
                return;
            }

            float angle = wrapAngle(this.twistBetween(this.capturedSourceWorld, this.capturedTargetWorld, this.capturedSourceBoneAxis, this.capturedTargetBoneAxis) - this.restTwist);
            float seamTwist = angle * this.targetShare * fade;

            if (Math.abs(seamTwist) < 1.0e-4F)
            {
                return;
            }

            Vector3f center = average(this.seam);
            Quaternionf rotation = new Quaternionf().rotationAxis(seamTwist, this.capturedTargetBoneAxis);
            Vector3f offset = new Vector3f();

            for (Vector3f corner : this.seam)
            {
                rotation.transform(offset.set(corner).sub(center));
                corner.set(offset).add(center);
            }
        }

        private float twistBetween(Vector3f[] sourceWorld, Vector3f[] targetWorld, Vector3f sourceAxis, Vector3f targetAxis)
        {
            Vector3f uT = new Vector3f(targetWorld[this.sourceToTarget[0]]).sub(average(targetWorld));
            Vector3f uS = new Vector3f(sourceWorld[0]).sub(average(sourceWorld));

            new Quaternionf().rotationTo(sourceAxis, new Vector3f(targetAxis).negate()).transform(uS);

            uT.sub(new Vector3f(targetAxis).mul(uT.dot(targetAxis)));
            uS.sub(new Vector3f(targetAxis).mul(uS.dot(targetAxis)));

            if (uT.lengthSquared() < EPS_SQ || uS.lengthSquared() < EPS_SQ)
            {
                return 0F;
            }

            float sin = new Vector3f(uT).cross(uS).dot(targetAxis);
            float cos = uT.dot(uS);

            return (float) Math.atan2(sin, cos);
        }

        private static float wrapAngle(float angle)
        {
            float twoPi = (float) (Math.PI * 2);

            angle %= twoPi;

            if (angle > Math.PI) angle -= twoPi;
            if (angle < -Math.PI) angle += twoPi;

            return angle;
        }

        private boolean seamMatchesRigid()
        {
            for (int k = 0; k < this.seam.length; k++)
            {
                if (this.seam[k].distanceSquared(this.capturedTargetWorld[k]) > IDENTITY_EPS_SQ)
                {
                    return false;
                }
            }

            for (int r = 0; r < this.sourceToTarget.length; r++)
            {
                if (this.capturedSourceWorld[r].distanceSquared(this.seam[this.sourceToTarget[r]]) > IDENTITY_EPS_SQ)
                {
                    return false;
                }
            }

            return true;
        }

        private Vector3f foldAxis(Vector3f normal, Vector3f center)
        {
            Vector3f axis = new Vector3f();

            for (int k = 0; k < this.capturedTargetWorld.length; k++)
            {
                Vector3f target = this.capturedTargetWorld[k];
                int r = this.sourceForTarget(k);
                Vector3f source = r == -1 ? target : this.capturedSourceWorld[r];
                float slide = (source.x - target.x) * normal.x + (source.y - target.y) * normal.y + (source.z - target.z) * normal.z;

                axis.add((target.x - center.x) * slide, (target.y - center.y) * slide, (target.z - center.z) * slide);
            }

            axis.sub(new Vector3f(normal).mul(axis.dot(normal)));

            return axis.lengthSquared() < EPS_SQ ? null : axis.normalize();
        }

        private static final float HARD_CAP = (float) Math.toRadians(172);

        private static final float TILT_CAP = (float) Math.toRadians(86);

        private static final float TWIST_FADE_START = (float) Math.toRadians(135);
        private static final float TWIST_FADE_END = (float) Math.toRadians(165);

        private float effectiveBend()
        {
            float bend = this.bendAngle();
            float max = Math.min(this.maxBend, HARD_CAP);

            if (bend <= max)
            {
                return bend;
            }

            float range = Math.min(max * 0.25F, HARD_CAP - max);

            return range <= 1.0e-3F ? max : max + range * (float) Math.tanh((bend - max) / range);
        }

        private float bendAngle()
        {
            float dot = this.capturedTargetBoneAxis.dot(this.capturedSourceBoneAxis);

            return (float) Math.PI - (float) Math.acos(Math.max(-1F, Math.min(1F, dot)));
        }

        private int sourceForTarget(int k)
        {
            for (int r = 0; r < this.sourceToTarget.length; r++)
            {
                if (this.sourceToTarget[r] == k)
                {
                    return r;
                }
            }

            return -1;
        }

        private static final int[] TARGET_ORDER = {0, 1, 2, 3};

        public Vector3f seamAtTarget(Vector3f local, Vector3f dest)
        {
            return this.seamAt(this.targetCorners, TARGET_ORDER, local, dest);
        }

        public Vector3f seamAtSource(Vector3f local, Vector3f dest)
        {
            return this.seamAt(this.sourceCorners, this.sourceToTarget, local, dest);
        }

        private Vector3f seamAt(Vector3f[] corners, int[] order, Vector3f local, Vector3f dest)
        {
            Vector3f c0 = corners[0];
            Vector3f c1 = corners[1];
            Vector3f c3 = corners[3];
            float e1x = c1.x - c0.x;
            float e1y = c1.y - c0.y;
            float e1z = c1.z - c0.z;
            float e2x = c3.x - c0.x;
            float e2y = c3.y - c0.y;
            float e2z = c3.z - c0.z;
            float dx = local.x - c0.x;
            float dy = local.y - c0.y;
            float dz = local.z - c0.z;
            float l1 = e1x * e1x + e1y * e1y + e1z * e1z;
            float l2 = e2x * e2x + e2y * e2y + e2z * e2z;

            float s = l1 > EPS_SQ ? (dx * e1x + dy * e1y + dz * e1z) / l1 : 0.5F;
            float t = l2 > EPS_SQ ? (dx * e2x + dy * e2y + dz * e2z) / l2 : 0.5F;

            s = Math.max(0F, Math.min(1F, s));
            t = Math.max(0F, Math.min(1F, t));

            Vector3f s0 = this.seam[order[0]];
            Vector3f s1 = this.seam[order[1]];
            Vector3f s2 = this.seam[order[2]];
            Vector3f s3 = this.seam[order[3]];
            float w0 = (1F - s) * (1F - t);
            float w1 = s * (1F - t);
            float w2 = s * t;
            float w3 = (1F - s) * t;

            return dest.set(
                s0.x * w0 + s1.x * w1 + s2.x * w2 + s3.x * w3,
                s0.y * w0 + s1.y * w1 + s2.y * w2 + s3.y * w3,
                s0.z * w0 + s1.z * w1 + s2.z * w2 + s3.z * w3
            );
        }
    }
}

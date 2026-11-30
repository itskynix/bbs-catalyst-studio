package mchorse.bbs_mod.cubic.ik.solver;

import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public final class IKTreeSolver
{
    private static final float EPS = 1.0e-6f;

    private static final float MAX_STEP = 0.35F;

    private static final float STALL_STEP = 1.0e-6f;

    private static final float MIN_PROGRESS = 1.0e-3f;

    private static final int MIN_ITERATIONS = 8;

    private static final float ORIENT_FINISH = 0.05F;

    private static final float POLE_BIAS = 0.25F;

    private static final float POLE_BIAS_SETTLE = 0.05F;

    private static final float DAMPING_PER_EFFECTOR = 0.5F;

    private static final float SINGULARITY_THRESHOLD = 4F;

    private static final float SINGULARITY_BOOST = 3F;

    private static final float ROOT_MOMENTUM = 0.3F;

    private static final float ROOT_TRAVEL = 0.6F;

    public record Params(int maxIterations, float tolerance, float dampingRatio)
    {
        public static final Params DEFAULT = new Params(64, 1.0e-4f, 0.1F);
    }

    public record Pole(int rootJoint, Vector3f polePoint, float poleAngle, Vector3f materialUp)
    {
    }

    public record Result(boolean reached, float error, int iterations, float alignDeg, boolean broke, boolean stalled, float poleTwistDeg)
    {
    }

    private IKTreeSolver()
    {
    }

    public static Result solve(IKTree tree, Pole[] poles, Params params)
    {
        tree.forward();

        boolean single = tree.effectors.length == 1;

        float alignDeg = 0F;

        if (single)
        {
            alignDeg = alignToGoal(tree, 0);
        }

        if (poles != null)
        {
            for (Pole pole : poles)
            {
                if (pole != null && pole.polePoint() != null)
                {
                    applyPole(tree, pole);
                }
            }
        }

        boolean broke = false;

        if (single)
        {
            broke = breakExtension(tree, 0, firstPole(poles));
        }

        float damping = params.dampingRatio() * largestReach(tree);
        float lambdaSq = damping * damping;
        float shiftLambdaSq = lambdaSq * (1F + DAMPING_PER_EFFECTOR * Math.max(0, tree.effectors.length - 1));

        for (IKJoint joint : tree.joints)
        {
            if (joint.translatable)
            {
                joint.translationLimit = ROOT_TRAVEL * largestReach(tree);
                joint.translationMomentum.zero();
            }
        }
        int columns = countColumns(tree);
        int iterations = 0;

        PoleBias[] biases = buildBiases(tree, poles);

        boolean hasOrient = false;

        for (IKTree.Effector effector : tree.effectors)
        {
            hasOrient |= effector.orientGoal != null;
        }

        if ((hasOrient || biases != null) && columns > 0)
        {
            int budget = params.maxIterations() / 2;

            while (iterations < budget && (worstError(tree) > params.tolerance() || worstOrientation(tree) > 0.01F || worstBiasExcess(tree, biases) > 0F))
            {
                iterations++;

                if (!step(tree, lambdaSq, 1F, biases, false))
                {
                    break;
                }
            }
        }

        float previousError = worstError(tree);

        while (iterations < params.maxIterations() && worstError(tree) > params.tolerance() && columns > 0)
        {
            iterations++;

            if (!step(tree, lambdaSq, ORIENT_FINISH, biases, false))
            {
                break;
            }

            float error = worstError(tree);

            if (iterations >= MIN_ITERATIONS && previousError - error < previousError * MIN_PROGRESS)
            {
                break;
            }

            previousError = error;
        }

        if (tree.hasTranslation() && worstError(tree) > params.tolerance())
        {
            int phase = 0;

            previousError = worstError(tree);

            while (phase < params.maxIterations() && worstError(tree) > params.tolerance())
            {
                iterations++;
                phase++;

                float[] before = shiftSnapshot(tree);
                boolean moved = step(tree, shiftLambdaSq, ORIENT_FINISH, biases, true);

                recordMomentum(tree, before);

                if (!moved)
                {
                    break;
                }

                float error = worstError(tree);

                if (phase >= MIN_ITERATIONS && previousError - error < previousError * MIN_PROGRESS)
                {
                    break;
                }

                previousError = error;
            }
        }

        float poleTwistDeg = 0F;

        if (single && poles != null)
        {
            for (Pole pole : poles)
            {
                if (pole != null && pole.polePoint() != null)
                {
                    poleTwistDeg = Math.max(poleTwistDeg, Math.abs(applyPole(tree, pole)));
                }
            }
        }

        if (single)
        {
            relieveTipTwist(tree, 0);
        }

        float worst = worstError(tree);
        boolean reached = worst <= params.tolerance();

        return new Result(reached, worst, iterations, alignDeg, broke, !reached && iterations >= params.maxIterations(), poleTwistDeg);
    }

    private static void relieveTipTwist(IKTree tree, int e)
    {
        IKTree.Effector effector = tree.effectors[e];

        if (effector.orientGoal == null)
        {
            return;
        }

        IKJoint last = tree.joints[effector.joint];

        for (int c = 0; c < 3; c++)
        {
            if (movableWeight(last, c) <= 0F)
            {
                return;
            }
        }

        Vector3f axis = new Vector3f(effector.position).sub(last.position);

        if (axis.lengthSquared() < EPS * EPS)
        {
            return;
        }

        axis.normalize();

        Quaternionf missing = new Quaternionf(effector.orientGoal).mul(new Quaternionf(last.worldRotation).conjugate());
        Quaternionf twist = Matrices.twistAbout(missing, axis);

        if (Math.abs(twist.w) > 1F - 1.0e-7f)
        {
            return;
        }

        tree.rotateJointWorld(effector.joint, twist);
    }

    public static Vector3f softGoal(Vector3f rootPosition, float reach, Vector3f target, float softness)
    {
        Vector3f goal = new Vector3f(target);
        float distance = rootPosition.distance(target);

        if (distance < EPS || reach < EPS)
        {
            return goal;
        }

        Vector3f direction = new Vector3f(target).sub(rootPosition).div(distance);

        if (softness > EPS)
        {
            float soft = Math.min(softness, 1F) * reach;
            float hardRange = reach - soft;

            if (distance > hardRange)
            {
                float effective = reach - soft * (float) Math.exp(-(distance - hardRange) / soft);

                goal.set(rootPosition).fma(Math.min(effective, reach), direction);
            }
        }
        else if (distance > reach)
        {
            goal.set(rootPosition).fma(reach, direction);
        }

        return goal;
    }

    public static float alignToGoal(IKTree tree, int e)
    {
        int rootIndex = tree.rootOf(e);
        IKJoint root = tree.joints[rootIndex];

        if (!fullyMovable(root))
        {
            return 0F;
        }

        IKTree.Effector effector = tree.effectors[e];
        Vector3f effectorDir = new Vector3f(effector.position).sub(root.position);
        Vector3f goalDir = new Vector3f(effector.goal).sub(root.position);

        if (effectorDir.lengthSquared() < EPS * EPS || goalDir.lengthSquared() < EPS * EPS)
        {
            return 0F;
        }

        effectorDir.normalize();
        goalDir.normalize();

        float angle = effectorDir.angle(goalDir);
        float excess = angle - (float) (Math.PI / 2.0);

        if (excess <= 0F)
        {
            return 0F;
        }

        Vector3f axis = new Vector3f(effectorDir).cross(goalDir);

        if (axis.lengthSquared() < EPS * EPS)
        {
            axis = stablePerpendicular(effectorDir);
        }
        else
        {
            axis.normalize();
        }

        tree.rotateJointWorld(rootIndex, new Quaternionf().rotationAxis(excess, axis.x, axis.y, axis.z));

        return (float) Math.toDegrees(excess);
    }

    public static float applyPole(IKTree tree, Pole pole)
    {
        int e = effectorUnder(tree, pole.rootJoint());

        if (e < 0 || pole.materialUp() == null)
        {
            return 0F;
        }

        IKJoint root = tree.joints[pole.rootJoint()];

        if (!fullyMovable(root))
        {
            return 0F;
        }
        Vector3f goal = tree.effectors[e].goal;
        Vector3f axis = new Vector3f(goal).sub(root.position);

        if (axis.lengthSquared() < EPS * EPS)
        {
            return 0F;
        }

        axis.normalize();

        Vector3f up = perpendicular(root.worldRotation.transform(new Vector3f(pole.materialUp())), axis);
        Vector3f poleDir = perpendicular(new Vector3f(pole.polePoint()).sub(root.position), axis);

        if (up == null || poleDir == null)
        {
            return 0F;
        }

        float twist = (float) Math.atan2(new Vector3f(up).cross(poleDir).dot(axis), up.dot(poleDir)) + pole.poleAngle();

        if (Math.abs(twist) < EPS)
        {
            return 0F;
        }

        tree.rotateJointWorld(pole.rootJoint(), new Quaternionf().rotationAxis(twist, axis.x, axis.y, axis.z));

        return (float) Math.toDegrees(twist);
    }

    public static boolean breakExtension(IKTree tree, int e, Pole pole)
    {
        IKTree.Effector effector = tree.effectors[e];
        int rootIndex = tree.rootOf(e);
        Vector3f root = tree.joints[rootIndex].position;
        float reach = tree.reach(e);
        float goalDistance = root.distance(effector.goal);

        if (reach < EPS)
        {
            return false;
        }

        boolean straight = root.distance(effector.position) >= reach * 0.999F;

        int elbowIndex = childTowards(tree, rootIndex, effector.joint);

        if (elbowIndex < 0)
        {
            return false;
        }

        Vector3f goalDir = new Vector3f(effector.goal).sub(root);

        if (goalDir.lengthSquared() < EPS * EPS)
        {
            return false;
        }

        goalDir.normalize();

        Vector3f side = pole == null || pole.polePoint() == null ? null : perpendicular(new Vector3f(pole.polePoint()).sub(root), goalDir);

        if (side != null && fullyMovable(tree.joints[rootIndex]) && fullyMovable(tree.joints[elbowIndex]))
        {
            boolean wrongSide = false;

            if (!straight)
            {
                Vector3f elbowPerp = perpendicular(new Vector3f(tree.joints[elbowIndex].position).sub(root), goalDir);

                wrongSide = elbowPerp != null && elbowPerp.dot(side) < 0F;
            }

            if (straight || wrongSide)
            {
                return analyticPrePose(tree, e, rootIndex, elbowIndex, goalDir, goalDistance, side, pole.materialUp());
            }

            return false;
        }

        if (!straight)
        {
            return false;
        }

        if (goalDistance >= reach * 0.999F)
        {
            return false;
        }

        Vector3f desiredTip;

        if (side != null)
        {
            desiredTip = new Vector3f(side).negate();
        }
        else
        {
            Vector3f chainDir = new Vector3f(effector.position).sub(root).normalize();

            desiredTip = perpendicular(new Vector3f(effector.goal).sub(effector.position), chainDir);

            if (desiredTip == null)
            {
                desiredTip = stablePerpendicular(goalDir).negate();
            }
        }

        IKJoint elbow = tree.joints[elbowIndex];
        Vector3f lever = new Vector3f(effector.position).sub(elbow.position);

        if (lever.lengthSquared() < EPS * EPS)
        {
            return false;
        }

        if (fullyMovable(elbow))
        {
            Vector3f bendAxis = new Vector3f(lever).cross(desiredTip);

            if (bendAxis.lengthSquared() < EPS * EPS)
            {
                return false;
            }

            bendAxis.normalize();
            tree.rotateJointWorld(elbowIndex, new Quaternionf().rotationAxis(0.02F, bendAxis.x, bendAxis.y, bendAxis.z));

            return true;
        }

        Vector3f axis = new Vector3f();
        Vector3f effect = new Vector3f();
        int best = -1;
        float bestScore = 0F;

        for (int c = 0; c < 3; c++)
        {
            if (movableWeight(elbow, c) <= 0F)
            {
                continue;
            }

            float score = tree.channelAxis(elbowIndex, c, axis).cross(lever, effect).dot(desiredTip);

            if (Math.abs(score) > Math.abs(bestScore))
            {
                best = c;
                bestScore = score;
            }
        }

        if (best < 0 || Math.abs(bestScore) < EPS)
        {
            return false;
        }

        IKJoint.set(elbow.angles, best, IKJoint.get(elbow.angles, best) + Math.signum(bestScore) * 0.02F);
        elbow.clampLimits();
        tree.forward();

        return true;
    }

    private static boolean analyticPrePose(IKTree tree, int e, int rootIndex, int elbowIndex, Vector3f goalDir, float goalDistance, Vector3f side, Vector3f materialUp)
    {
        IKTree.Effector effector = tree.effectors[e];
        Vector3f root = new Vector3f(tree.joints[rootIndex].position);
        Vector3f elbowOffset = new Vector3f(tree.joints[elbowIndex].position).sub(root);
        float a = elbowOffset.length();
        float b = tree.joints[elbowIndex].position.distance(effector.position);

        if (a < EPS || b < EPS || goalDistance < EPS)
        {
            return false;
        }

        float cosBeta = Math.min(1F, Math.max(-0.5F, (goalDistance * goalDistance + a * a - b * b) / (2F * goalDistance * a)));
        float sinBeta = (float) Math.sqrt(Math.max(0F, 1F - cosBeta * cosBeta));
        Vector3f elbowTarget = new Vector3f(goalDir).mul(cosBeta).fma(sinBeta, side);

        tree.rotateJointWorld(rootIndex, new Quaternionf().rotationTo(elbowOffset.div(a), elbowTarget));

        if (materialUp != null)
        {
            Vector3f up = perpendicular(tree.joints[rootIndex].worldRotation.transform(new Vector3f(materialUp)), elbowTarget);
            Vector3f sidePerp = perpendicular(new Vector3f(side), elbowTarget);

            if (up != null && sidePerp != null)
            {
                float roll = (float) Math.atan2(new Vector3f(up).cross(sidePerp).dot(elbowTarget), up.dot(sidePerp));

                if (Math.abs(roll) >= EPS)
                {
                    tree.rotateJointWorld(rootIndex, new Quaternionf().rotationAxis(roll, elbowTarget.x, elbowTarget.y, elbowTarget.z));
                }
            }
        }

        Vector3f normal = new Vector3f(goalDir).cross(side).normalize();
        int foldable = 0;

        for (int j = elbowIndex; j >= 0; j = j == tree.effectors[e].joint ? -1 : childTowards(tree, j, tree.effectors[e].joint))
        {
            if (fullyMovable(tree.joints[j]))
            {
                foldable++;
            }
        }

        int remaining = foldable;

        for (int j = elbowIndex; j >= 0 && remaining > 0; j = j == tree.effectors[e].joint ? -1 : childTowards(tree, j, tree.effectors[e].joint))
        {
            if (!fullyMovable(tree.joints[j]))
            {
                continue;
            }

            Vector3f pivot = tree.joints[j].position;
            Vector3f tipDir = new Vector3f(effector.position).sub(pivot);
            Vector3f tipTarget = new Vector3f(effector.goal).sub(pivot);

            if (tipDir.lengthSquared() > EPS * EPS && tipTarget.lengthSquared() > EPS * EPS)
            {
                float fold = (float) Math.atan2(new Vector3f(tipDir).cross(tipTarget).dot(normal), tipDir.dot(tipTarget)) / remaining;

                if (Math.abs(fold) >= EPS)
                {
                    tree.rotateJointWorld(j, new Quaternionf().rotationAxis(fold, normal.x, normal.y, normal.z));
                }
            }

            remaining--;
        }

        return true;
    }

    private record PoleBias(int joint, Vector3f target, float weight, float settle, boolean[] moved)
    {
    }

    private static PoleBias[] buildBiases(IKTree tree, Pole[] poles)
    {
        if (poles == null)
        {
            return null;
        }

        List<PoleBias> biases = null;

        for (Pole pole : poles)
        {
            if (pole == null || pole.polePoint() == null)
            {
                continue;
            }

            int e = effectorUnder(tree, pole.rootJoint());

            if (e < 0)
            {
                continue;
            }

            IKTree.Effector effector = tree.effectors[e];
            int rootIndex = pole.rootJoint();
            int elbowIndex = childTowards(tree, rootIndex, effector.joint);

            if (elbowIndex < 0)
            {
                continue;
            }

            if (fullyMovable(tree.joints[rootIndex]) && fullyMovable(tree.joints[elbowIndex]))
            {
                continue;
            }

            Vector3f root = tree.joints[rootIndex].position;
            Vector3f goalDir = new Vector3f(effector.goal).sub(root);
            float goalDistance = goalDir.length();

            if (goalDistance < EPS)
            {
                continue;
            }

            goalDir.div(goalDistance);

            Vector3f side = perpendicular(new Vector3f(pole.polePoint()).sub(root), goalDir);

            if (side == null)
            {
                continue;
            }

            int count = 0;

            for (int j = effector.joint; j != rootIndex; j = tree.parentIndex[j])
            {
                count++;
            }

            int[] path = new int[count];
            int fill = count;

            for (int j = effector.joint; j != rootIndex; j = tree.parentIndex[j])
            {
                path[--fill] = j;
            }

            float totalArc = effector.startPosition.distance(tree.joints[effector.joint].startPosition);

            for (int k = 0; k < count; k++)
            {
                int above = k == 0 ? rootIndex : path[k - 1];

                totalArc += tree.joints[path[k]].startPosition.distance(tree.joints[above].startPosition);
            }

            float arc = 0F;

            for (int k = 0; k < count; k++)
            {
                int above = k == 0 ? rootIndex : path[k - 1];

                arc += tree.joints[path[k]].startPosition.distance(tree.joints[above].startPosition);

                float a = arc;
                float b = totalArc - arc;

                if (a < EPS || b < EPS)
                {
                    continue;
                }

                float cosBeta = Math.min(1F, Math.max(-0.5F, (goalDistance * goalDistance + a * a - b * b) / (2F * goalDistance * a)));
                float sinBeta = (float) Math.sqrt(Math.max(0F, 1F - cosBeta * cosBeta));
                Vector3f target = new Vector3f(root).fma(a * cosBeta, goalDir).fma(a * sinBeta, side);

                boolean[] moved = new boolean[tree.joints.length];

                for (int j = tree.parentIndex[path[k]]; j >= 0; j = tree.parentIndex[j])
                {
                    moved[j] = true;

                    if (j == rootIndex)
                    {
                        break;
                    }
                }

                if (biases == null)
                {
                    biases = new ArrayList<>();
                }

                biases.add(new PoleBias(path[k], target, POLE_BIAS * effector.weight, POLE_BIAS_SETTLE * a, moved));
            }
        }

        return biases == null ? null : biases.toArray(new PoleBias[0]);
    }

    private static float worstBiasExcess(IKTree tree, PoleBias[] biases)
    {
        if (biases == null)
        {
            return 0F;
        }

        float worst = 0F;

        for (PoleBias bias : biases)
        {
            worst = Math.max(worst, tree.joints[bias.joint()].position.distance(bias.target()) - bias.settle());
        }

        return worst;
    }

    private static boolean fullyMovable(IKJoint joint)
    {
        for (int c = 0; c < 3; c++)
        {
            if (joint.locked[c] || joint.limited[c] || joint.weight(c) <= 0F)
            {
                return false;
            }
        }

        return true;
    }

    private static Pole firstPole(Pole[] poles)
    {
        return poles == null || poles.length == 0 ? null : poles[0];
    }

    private static int effectorUnder(IKTree tree, int joint)
    {
        for (int e = 0; e < tree.effectors.length; e++)
        {
            if (tree.moves(e, joint))
            {
                return e;
            }
        }

        return -1;
    }

    private static int childTowards(IKTree tree, int from, int descendant)
    {
        int j = descendant;
        int previous = -1;

        while (j >= 0 && j != from)
        {
            previous = j;
            j = tree.parentIndex[j];
        }

        return j == from ? previous : -1;
    }

    private static float largestReach(IKTree tree)
    {
        float largest = 0F;

        for (int e = 0; e < tree.effectors.length; e++)
        {
            largest = Math.max(largest, tree.reach(e));
        }

        return largest;
    }

    private static float worstOrientation(IKTree tree)
    {
        float worst = 0F;
        Vector3f rotation = new Vector3f();

        for (IKTree.Effector effector : tree.effectors)
        {
            if (effector.orientGoal != null)
            {
                worst = Math.max(worst, orientationError(tree, effector, rotation).length());
            }
        }

        return worst;
    }

    private static float worstError(IKTree tree)
    {
        float worst = 0F;

        for (IKTree.Effector effector : tree.effectors)
        {
            worst = Math.max(worst, effector.position.distance(effector.goal));
        }

        return worst;
    }

    private static float combinedError(IKTree tree, float orientScale, PoleBias[] biases)
    {
        float sum = 0F;
        Vector3f rotation = new Vector3f();

        for (IKTree.Effector effector : tree.effectors)
        {
            float distance = effector.position.distance(effector.goal) * effector.weight;

            sum += distance * distance;

            if (orientScale > 0F && effector.orientGoal != null)
            {
                orientationError(tree, effector, rotation);

                float turn = rotation.length() * effector.weight * effector.orientWeight * orientScale;

                sum += turn * turn;
            }
        }

        if (biases != null)
        {
            for (PoleBias bias : biases)
            {
                float pull = tree.joints[bias.joint()].position.distance(bias.target()) * bias.weight() * orientScale;

                sum += pull * pull;
            }
        }

        return (float) Math.sqrt(sum);
    }

    private static Vector3f orientationError(IKTree tree, IKTree.Effector effector, Vector3f dest)
    {
        Quaternionf delta = new Quaternionf(effector.orientGoal).mul(new Quaternionf(tree.joints[effector.joint].worldRotation).conjugate());

        if (delta.w < 0F)
        {
            delta.set(-delta.x, -delta.y, -delta.z, -delta.w);
        }

        float sine = (float) Math.sqrt(Math.max(0F, 1F - delta.w * delta.w));

        if (sine < 1.0e-6f)
        {
            return dest.set(delta.x * 2F, delta.y * 2F, delta.z * 2F);
        }

        float angle = 2F * (float) Math.acos(Math.min(1F, delta.w));

        return dest.set(delta.x, delta.y, delta.z).mul(angle / sine);
    }

    private static int countColumns(IKTree tree)
    {
        int columns = 0;

        for (IKJoint joint : tree.joints)
        {
            for (int c = 0; c < 3; c++)
            {
                if (movableWeight(joint, c) > 0F)
                {
                    columns++;
                }
            }
        }

        return columns;
    }

    private static float movableWeight(IKJoint joint, int axis)
    {
        if (joint.locked[axis] || (joint.limited[axis] && joint.limitMin[axis] >= joint.limitMax[axis]))
        {
            return 0F;
        }

        return joint.weight(axis);
    }

    private static boolean step(IKTree tree, float lambdaSq, float orientScale, PoleBias[] biases, boolean translate)
    {
        IKJoint[] joints = tree.joints;
        int n = joints.length;
        int k = tree.effectors.length;
        float errorBefore = combinedError(tree, orientScale, biases);

        int[] rowOffset = new int[k];
        int rows = 0;

        for (int e = 0; e < k; e++)
        {
            rowOffset[e] = rows;
            rows += orientScale > 0F && tree.effectors[e].orientGoal != null ? 6 : 3;
        }

        int[] biasOffset = null;

        if (biases != null)
        {
            biasOffset = new int[biases.length];

            for (int p = 0; p < biases.length; p++)
            {
                biasOffset[p] = rows;
                rows += 3;
            }
        }

        float[] b = new float[rows];
        Vector3f rotation = new Vector3f();

        for (int e = 0; e < k; e++)
        {
            IKTree.Effector effector = tree.effectors[e];
            int at = rowOffset[e];

            b[at] = effector.weight * (effector.goal.x - effector.position.x);
            b[at + 1] = effector.weight * (effector.goal.y - effector.position.y);
            b[at + 2] = effector.weight * (effector.goal.z - effector.position.z);

            if (orientScale > 0F && effector.orientGoal != null)
            {
                orientationError(tree, effector, rotation).mul(effector.weight * effector.orientWeight * orientScale);

                b[at + 3] = rotation.x;
                b[at + 4] = rotation.y;
                b[at + 5] = rotation.z;
            }
        }

        if (biases != null)
        {
            for (int p = 0; p < biases.length; p++)
            {
                PoleBias bias = biases[p];
                Vector3f pivot = tree.joints[bias.joint()].position;
                float pull = bias.weight() * orientScale;
                int at = biasOffset[p];

                b[at] = pull * (bias.target().x - pivot.x);
                b[at + 1] = pull * (bias.target().y - pivot.y);
                b[at + 2] = pull * (bias.target().z - pivot.z);
            }
        }

        int vars = n * 6;
        float[] columns = new float[vars * rows];
        boolean[] frozen = new boolean[vars];
        Vector3f axis = new Vector3f();
        Vector3f lever = new Vector3f();

        for (int i = 0; i < n; i++)
        {
            IKJoint joint = joints[i];

            for (int c = 0; c < 3; c++)
            {
                float w = movableWeight(joint, c);

                if (w <= 0F)
                {
                    frozen[i * 3 + c] = true;
                    continue;
                }

                tree.channelAxis(i, c, axis);

                int at = (i * 3 + c) * rows;

                for (int e = 0; e < k; e++)
                {
                    if (!tree.moves(e, i))
                    {
                        continue;
                    }

                    IKTree.Effector effector = tree.effectors[e];
                    int offset = at + rowOffset[e];

                    lever.set(effector.position).sub(joint.position);
                    axis.cross(lever, lever).mul(w * effector.weight);

                    columns[offset] = lever.x;
                    columns[offset + 1] = lever.y;
                    columns[offset + 2] = lever.z;

                    if (orientScale > 0F && effector.orientGoal != null)
                    {
                        float scale = w * effector.weight * effector.orientWeight * orientScale;

                        columns[offset + 3] = axis.x * scale;
                        columns[offset + 4] = axis.y * scale;
                        columns[offset + 5] = axis.z * scale;
                    }
                }

                if (biases != null)
                {
                    for (int p = 0; p < biases.length; p++)
                    {
                        PoleBias bias = biases[p];

                        if (!bias.moved()[i])
                        {
                            continue;
                        }

                        int offset = at + biasOffset[p];

                        lever.set(tree.joints[bias.joint()].position).sub(joint.position);
                        axis.cross(lever, lever).mul(w * bias.weight() * orientScale);

                        columns[offset] = lever.x;
                        columns[offset + 1] = lever.y;
                        columns[offset + 2] = lever.z;
                    }
                }
            }
        }

        for (int i = 0; i < n; i++)
        {
            IKJoint joint = joints[i];

            for (int c = 0; c < 3; c++)
            {
                int v = (n + i) * 3 + c;

                if (!translate || !joint.translatable || !joint.translationSolvable)
                {
                    frozen[v] = true;
                    continue;
                }

                float w = joint.translationWeight;
                int at = v * rows;

                for (int e = 0; e < k; e++)
                {
                    if (tree.moves(e, i))
                    {
                        columns[at + rowOffset[e] + c] = w * tree.effectors[e].weight;
                    }
                }

                if (biases != null)
                {
                    for (int p = 0; p < biases.length; p++)
                    {
                        if (hangsUnder(tree, biases[p].joint(), i))
                        {
                            columns[at + biasOffset[p] + c] = w * biases[p].weight() * orientScale;
                        }
                    }
                }
            }
        }

        float[] saved = new float[vars];

        for (int i = 0; i < n; i++)
        {
            for (int c = 0; c < 3; c++)
            {
                saved[i * 3 + c] = IKJoint.get(joints[i].angles, c);
                saved[(n + i) * 3 + c] = IKJoint.get(joints[i].translation, c);
            }
        }

        float[] deltas = solveDeltas(tree, columns, frozen, b, lambdaSq);

        if (deltas == null)
        {
            return false;
        }

        float largest = applyDeltas(tree, deltas, 1F);

        tree.forward();

        if (combinedError(tree, orientScale, biases) <= errorBefore)
        {
            return largest > STALL_STEP;
        }

        boolean cut = false;

        for (int i = 0; i < n; i++)
        {
            for (int c = 0; c < 3; c++)
            {
                int at = i * 3 + c;

                if (!frozen[at] && deltas[at] != 0F && Math.abs(IKJoint.get(joints[i].angles, c) - (saved[at] + deltas[at])) > 1.0e-7f)
                {
                    frozen[at] = true;
                    cut = true;
                }
            }
        }

        restoreVariables(tree, saved);

        if (cut)
        {
            deltas = solveDeltas(tree, columns, frozen, b, lambdaSq);

            if (deltas != null)
            {
                largest = applyDeltas(tree, deltas, 1F);
                tree.forward();

                if (combinedError(tree, orientScale, biases) <= errorBefore)
                {
                    return largest > STALL_STEP;
                }

                restoreVariables(tree, saved);
            }
        }

        if (deltas != null)
        {
            float scale = 0.5F;

            for (int attempt = 0; attempt < 6; attempt++)
            {
                largest = applyDeltas(tree, deltas, scale);
                tree.forward();

                if (combinedError(tree, orientScale, biases) <= errorBefore)
                {
                    return largest > STALL_STEP;
                }

                restoreVariables(tree, saved);
                scale *= 0.5F;
            }
        }

        tree.forward();

        return false;
    }

    private static float[] solveDeltas(IKTree tree, float[] columns, boolean[] frozen, float[] b, float lambdaSq)
    {
        IKJoint[] joints = tree.joints;
        int n = joints.length;
        int rows = b.length;
        int vars = frozen.length;

        float[] a = new float[rows * rows];

        for (int r = 0; r < rows; r++)
        {
            a[r * rows + r] = lambdaSq;
        }

        for (int at = 0; at < vars; at++)
        {
            if (frozen[at])
            {
                continue;
            }

            int base = at * rows;

            for (int r = 0; r < rows; r++)
            {
                float cr = columns[base + r];

                if (cr == 0F)
                {
                    continue;
                }

                for (int s = r; s < rows; s++)
                {
                    a[r * rows + s] += cr * columns[base + s];
                }
            }
        }

        float[] y;

        if (tree.hasTranslation() && lambdaSq > 0F)
        {
            float[] pivot = new float[1];

            y = solveCholesky(a.clone(), b, rows, pivot);

            float strength = Math.max(0F, pivot[0] * pivot[0] - lambdaSq);
            float thin = SINGULARITY_THRESHOLD * lambdaSq;

            if (y != null && strength < thin)
            {
                float extra = lambdaSq * SINGULARITY_BOOST * (1F - strength / thin);

                for (int r = 0; r < rows; r++)
                {
                    a[r * rows + r] += extra;
                }

                y = solveCholesky(a, b, rows, null);
            }
        }
        else
        {
            y = solveCholesky(a, b, rows, null);
        }

        if (y == null)
        {
            return null;
        }

        float[] deltas = new float[vars];
        float largest = 0F;
        float largestShift = 0F;

        for (int at = 0; at < vars; at++)
        {
            if (frozen[at])
            {
                continue;
            }

            boolean shift = at >= n * 3;
            IKJoint joint = joints[(shift ? at - n * 3 : at) / 3];
            float w = shift ? joint.translationWeight : movableWeight(joint, at % 3);
            float delta = 0F;
            int base = at * rows;

            for (int r = 0; r < rows; r++)
            {
                delta += columns[base + r] * y[r];
            }

            deltas[at] = w * delta;

            if (shift)
            {
                largestShift = Math.max(largestShift, Math.abs(deltas[at]));
            }
            else
            {
                largest = Math.max(largest, Math.abs(deltas[at]));
            }
        }

        largestShift = 0F;

        for (int i = 0; i < n; i++)
        {
            for (int c = 0; c < 3; c++)
            {
                int v = (n + i) * 3 + c;

                if (frozen[v])
                {
                    continue;
                }

                deltas[v] = (1F - ROOT_MOMENTUM) * deltas[v] + ROOT_MOMENTUM * IKJoint.get(joints[i].translationMomentum, c);
                largestShift = Math.max(largestShift, Math.abs(deltas[v]));
            }
        }

        float scale = 1F;

        if (largest > MAX_STEP)
        {
            scale = MAX_STEP / largest;
        }

        if (largestShift > 0F)
        {
            float shiftCap = MAX_STEP * Math.max(largestReach(tree), EPS);

            if (largestShift * scale > shiftCap)
            {
                scale = shiftCap / largestShift;
            }
        }

        if (scale < 1F)
        {
            for (int at = 0; at < vars; at++)
            {
                deltas[at] *= scale;
            }
        }

        return deltas;
    }

    private static float[] shiftSnapshot(IKTree tree)
    {
        float[] out = new float[tree.joints.length * 3];

        for (int i = 0; i < tree.joints.length; i++)
        {
            for (int c = 0; c < 3; c++)
            {
                out[i * 3 + c] = IKJoint.get(tree.joints[i].translation, c);
            }
        }

        return out;
    }

    private static void recordMomentum(IKTree tree, float[] before)
    {
        for (int i = 0; i < tree.joints.length; i++)
        {
            IKJoint joint = tree.joints[i];

            if (!joint.translatable)
            {
                continue;
            }

            for (int c = 0; c < 3; c++)
            {
                IKJoint.set(joint.translationMomentum, c, IKJoint.get(joint.translation, c) - before[i * 3 + c]);
            }
        }
    }

    private static boolean hangsUnder(IKTree tree, int joint, int ancestor)
    {
        for (int j = joint; j >= 0; j = tree.parentIndex[j])
        {
            if (j == ancestor)
            {
                return true;
            }
        }

        return false;
    }

    private static float[] solveCholesky(float[] a, float[] b, int size, float[] minPivot)
    {
        float weakest = Float.MAX_VALUE;

        for (int i = 0; i < size; i++)
        {
            for (int j = 0; j <= i; j++)
            {
                float sum = a[Math.min(i, j) * size + Math.max(i, j)];

                for (int m = 0; m < j; m++)
                {
                    sum -= a[i * size + m] * a[j * size + m];
                }

                if (i == j)
                {
                    if (sum <= 0F)
                    {
                        return null;
                    }

                    a[i * size + i] = (float) Math.sqrt(sum);
                    weakest = Math.min(weakest, a[i * size + i]);
                }
                else
                {
                    a[i * size + j] = sum / a[j * size + j];
                }
            }
        }

        if (minPivot != null)
        {
            minPivot[0] = weakest;
        }

        float[] y = new float[size];

        for (int i = 0; i < size; i++)
        {
            float sum = b[i];

            for (int m = 0; m < i; m++)
            {
                sum -= a[i * size + m] * y[m];
            }

            y[i] = sum / a[i * size + i];
        }

        for (int i = size - 1; i >= 0; i--)
        {
            float sum = y[i];

            for (int m = i + 1; m < size; m++)
            {
                sum -= a[m * size + i] * y[m];
            }

            y[i] = sum / a[i * size + i];
        }

        return y;
    }

    private static float applyDeltas(IKTree tree, float[] deltas, float scale)
    {
        float largest = 0F;
        int n = tree.joints.length;

        for (int i = 0; i < n; i++)
        {
            IKJoint joint = tree.joints[i];

            for (int c = 0; c < 3; c++)
            {
                float delta = deltas[i * 3 + c] * scale;

                if (delta != 0F)
                {
                    largest = Math.max(largest, Math.abs(delta));
                    IKJoint.set(joint.angles, c, IKJoint.get(joint.angles, c) + delta);
                }

                float shift = deltas[(n + i) * 3 + c] * scale;

                if (shift != 0F)
                {
                    largest = Math.max(largest, Math.abs(shift));
                    IKJoint.set(joint.translation, c, IKJoint.get(joint.translation, c) + shift);
                }
            }

            joint.clampLimits();
        }

        return largest;
    }

    private static void restoreVariables(IKTree tree, float[] saved)
    {
        int n = tree.joints.length;

        for (int i = 0; i < n; i++)
        {
            IKJoint joint = tree.joints[i];

            for (int c = 0; c < 3; c++)
            {
                IKJoint.set(joint.angles, c, saved[i * 3 + c]);
                IKJoint.set(joint.translation, c, saved[(n + i) * 3 + c]);
            }
        }
    }

    private static Vector3f perpendicular(Vector3f v, Vector3f axis)
    {
        v.fma(-v.dot(axis), axis);

        return v.lengthSquared() < EPS * EPS ? null : v.normalize();
    }

    private static Vector3f stablePerpendicular(Vector3f dir)
    {
        Vector3f perp = new Vector3f(dir).cross(0F, 0F, 1F);

        if (perp.lengthSquared() < EPS * EPS)
        {
            perp.set(dir).cross(0F, 1F, 0F);
        }

        return perp.normalize();
    }
}

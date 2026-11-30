package mchorse.bbs_mod.cubic.ik;

import mchorse.bbs_mod.bobj.BOBJBone;
import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.RigBone;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.ik.solver.IKJoint;
import mchorse.bbs_mod.cubic.ik.solver.IKTree;
import mchorse.bbs_mod.cubic.ik.solver.IKTreeSolver;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.cubic.render.CubicRenderer.PivotFrame;
import mchorse.bbs_mod.cubic.render.ModelPivotFrames;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class ModelIKApplier
{
    private static final boolean LOG_IK = false;

    private static final int LOG_FRAMES = 200;

    private static final float LOG_JUMP_DEG = 5F;

    private static final float LOG_DISPROPORTION = 5F;

    private static final String LOG_FILE = "ik-log.txt";

    private static final StringBuilder LOG = new StringBuilder();

    private static int logFrame;

    private static int logWrites;

    private static int logSolves;

    private static int logRepeats;

    private static final Map<String, float[]> LOG_ORIENTS = new HashMap<>();
    private static final Map<String, Vector3f> LOG_GOALS = new HashMap<>();

    private static boolean logging;

    static void setLogging(boolean active)
    {
        if (!LOG_IK || active == logging)
        {
            return;
        }

        logging = active;

        if (active)
        {
            logFrame = 0;
            logWrites = 0;
            logSolves = 0;
            logRepeats = 0;
            LOG.setLength(0);
            LOG_ORIENTS.clear();
            LOG_GOALS.clear();

            return;
        }

        LOG.append("--- gesture end: ").append(logSolves).append(" solves, ")
            .append(logFrame).append(" dumped, ").append(logRepeats)
            .append(" repeated-input solves moved ---").append('\n');
        flushLog();
    }

    private static final float EPS = 1.0e-6f;

    private ModelIKApplier()
    {
    }

    private record ResolvedChain(ModelIKCache.CompiledChain chain, List<String> workIds, Vector3f target, Quaternionf tipTarget, boolean pole, Vector3f polePoint, float poleAngle, float softness, float weight, float groundDelta)
    {
    }

    public static void apply(IModel model, List<ModelIKCache.CompiledChain> chains, Map<String, JointDoF> jointDoF, Map<String, Vector3f> controllerTargets, Map<String, Vector3f> poleTargets, Map<String, Float> targetWeights, Map<String, Float> poleWeights, Map<String, IKControl> controls, GroundDetector.Context ground)
    {
        if (model == null || chains == null || chains.isEmpty())
        {
            return;
        }

        List<ModelIKCache.CompiledChain> ordered = new ArrayList<>(chains);
        ordered.sort(Comparator.comparingInt((ModelIKCache.CompiledChain chain) -> rootDepth(model, chain)));

        for (List<ModelIKCache.CompiledChain> group : groupOverlapping(ordered))
        {
            Set<String> wanted = new HashSet<>();

            for (ModelIKCache.CompiledChain chain : group)
            {
                wanted.add(chain.target());
                wanted.addAll(chain.chainRootToEffector());

                if (chain.poleTarget() != null && !chain.poleTarget().isEmpty())
                {
                    wanted.add(chain.poleTarget());
                }
            }

            Map<String, PivotFrame> frames = new HashMap<>(wanted.size() * 2);

            ModelPivotFrames.collect(model, wanted, frames, null);

            if (group.size() == 1 && group.get(0).classic() && !group.get(0).rootTranslation())
            {
                ModelIKCache.CompiledChain chain = group.get(0);
                ResolvedChain r = resolveChain(model, chain, frames, controllerTargets, poleTargets, targetWeights, poleWeights, controls, ground);

                if (r == null)
                {
                    continue;
                }

                if (ClassicLimbSolver.apply(model, r.workIds(), frames, r.target(), r.tipTarget(), r.polePoint(), r.poleAngle(), r.softness(), r.weight(), chain.stretch(), chain.squash()))
                {
                    continue;
                }
            }

            applyGroup(model, group, frames, jointDoF, controllerTargets, poleTargets, targetWeights, poleWeights, controls, ground);
        }

        if (LOG_IK && logging && LOG.length() > 0)
        {
            flushLog();
        }
    }

    private static List<List<ModelIKCache.CompiledChain>> groupOverlapping(List<ModelIKCache.CompiledChain> ordered)
    {
        List<List<ModelIKCache.CompiledChain>> groups = new ArrayList<>();
        List<Set<String>> groupBones = new ArrayList<>();

        for (ModelIKCache.CompiledChain chain : ordered)
        {
            List<Integer> touching = new ArrayList<>();

            for (int g = 0; g < groups.size(); g++)
            {
                for (String bone : chain.chainRootToEffector())
                {
                    if (groupBones.get(g).contains(bone))
                    {
                        touching.add(g);
                        break;
                    }
                }
            }

            if (touching.isEmpty())
            {
                List<ModelIKCache.CompiledChain> group = new ArrayList<>();

                group.add(chain);
                groups.add(group);
                groupBones.add(new HashSet<>(chain.chainRootToEffector()));

                continue;
            }

            int first = touching.get(0);

            for (int t = touching.size() - 1; t >= 1; t--)
            {
                int g = touching.get(t);

                groups.get(first).addAll(groups.get(g));
                groupBones.get(first).addAll(groupBones.get(g));
                groups.remove(g);
                groupBones.remove(g);
            }

            groups.get(first).add(chain);
            groupBones.get(first).addAll(chain.chainRootToEffector());
        }

        return groups;
    }

    private static void flushLog()
    {
        if (logFrame > LOG_FRAMES)
        {
            return;
        }

        boolean last = logFrame == LOG_FRAMES;

        if (last)
        {
            LOG.append("--- log full at ").append(LOG_FRAMES).append(" frames, logging stops here ---\n");
        }

        try (java.io.FileWriter writer = new java.io.FileWriter(LOG_FILE, logWrites > 0))
        {
            writer.write(LOG.toString());
        }
        catch (java.io.IOException e)
        {
            e.printStackTrace();
        }

        LOG.setLength(0);
        logWrites++;
    }

    private static int rootDepth(IModel model, ModelIKCache.CompiledChain chain)
    {
        List<String> ids = chain.chainRootToEffector();
        String group = ids.isEmpty() ? chain.tip() : ids.get(0);

        return depthOf(model, group);
    }

    private static int depthOf(IModel model, String bone)
    {
        String group = bone;
        int depth = 0;

        while (group != null && !group.isEmpty() && depth < 256)
        {
            String parent = model.getParentGroupKey(group);

            if (parent == null || parent.equals(group))
            {
                break;
            }

            group = parent;
            depth++;
        }

        return depth;
    }

    private static ResolvedChain resolveChain(IModel model, ModelIKCache.CompiledChain chain, Map<String, PivotFrame> frames, Map<String, Vector3f> controllerTargets, Map<String, Vector3f> poleTargets, Map<String, Float> targetWeights, Map<String, Float> poleWeights, Map<String, IKControl> controls, GroundDetector.Context ground)
    {
        IKControl control = controls == null ? null : controls.get(chain.tip());

        if (control == null)
        {
            control = IKControl.DEFAULT;
        }

        if (!control.enabled)
        {
            return null;
        }

        boolean pole = control.pole;
        float softness = control.softness;
        float weight = control.weight;
        float poleAngle = (float) Math.toRadians(control.poleAngle);

        if (weight <= 0F)
        {
            return null;
        }

        PivotFrame targetFrame = frames.get(chain.target());

        if (targetFrame == null)
        {
            return null;
        }

        List<String> chainIds = chain.chainRootToEffector();

        boolean tipRotation = chain.tipRotation();
        String tailId = tipRotation ? autoTailId(model, chainIds) : null;
        List<String> workIds = tailId == null ? chainIds : chainIds.subList(0, chainIds.size() - 1);

        if (workIds.size() < 2)
        {
            return null;
        }

        PivotFrame fkReach = chain.fkFollow() ? frames.get(chainIds.get(chainIds.size() - 1)) : null;
        boolean follow = fkReach != null;

        Vector3f override = controllerTargets == null ? null : controllerTargets.get(chain.target());
        Vector3f target = follow ? new Vector3f(fkReach.position()).add(controllerShift(model, chain.target(), targetFrame)) : new Vector3f(targetFrame.position());

        if (override != null)
        {
            target.lerp(override, weightOf(targetWeights, chain.target()));
        }

        Quaternionf tipTarget = tipRotation && targetFrame.worldRotation() != null ? new Quaternionf(targetFrame.worldRotation()) : null;

        if (follow && tipRotation && fkReach.worldRotation() != null)
        {
            tipTarget = controllerTurn(model, chain.target(), targetFrame).mul(fkReach.worldRotation());
        }

        float groundDelta = chain.groundClamping() && ground != null && override == null ? groundTarget(ground, target, chain.tip()) : Float.NaN;

        if (tailId != null && tipTarget != null)
        {
            shiftTargetForTail(target, tipTarget, workIds.get(workIds.size() - 1), tailId, frames);
        }

        Vector3f polePoint = resolvePolePoint(pole, chain.poleTarget(), frames, poleTargets, poleWeights);

        return new ResolvedChain(chain, workIds, target, tipTarget, pole, polePoint, poleAngle, softness, weight, groundDelta);
    }

    private static float groundTarget(GroundDetector.Context ground, Vector3f target, String key)
    {
        Vector3f world = ground.base().transformPosition(new Vector3f(target));
        float floorY = ground.base().transformPosition(new Vector3f()).y;
        float measured = GroundDetector.findSmooth(ground.world(), world.x, world.z, floorY);

        if (Float.isNaN(measured))
        {
            return Float.NaN;
        }

        float hit = Math.max(ground.glide(key, measured), measured - GroundDetector.MAX_SINK);
        float step = hit - floorY;
        float desired = Math.max(world.y + step, hit + GroundDetector.FOOT_OFFSET);

        world.y += (desired - world.y) * ground.influence();
        target.set(ground.inverse().transformPosition(world));

        return step * ground.influence();
    }

    private static Vector3f dropPelvis(IModel model, List<String> nodes, IKTree tree, Map<String, Integer> nodeIndex, List<ResolvedChain> resolved, GroundDetector.Context ground)
    {
        if (ground == null)
        {
            return null;
        }

        float drop = 0F;
        int grounded = 0;
        Integer chainRoot = null;

        for (ResolvedChain r : resolved)
        {
            if (Float.isNaN(r.groundDelta()))
            {
                continue;
            }

            Integer start = nodeIndex.get(r.workIds().get(0));

            if (start == null || (chainRoot != null && !chainRoot.equals(start)))
            {
                return null;
            }

            chainRoot = start;
            grounded++;
            drop = Math.min(drop, r.groundDelta());
        }

        if (grounded < 2)
        {
            return null;
        }

        IKJoint pelvis = tree.joints[chainRoot];

        for (int c = 0; c < 3; c++)
        {
            pelvis.locked[c] = true;
        }

        if (drop > -1.0e-4f)
        {
            return null;
        }

        int root = chainRoot;

        while (tree.parentIndex[root] >= 0)
        {
            root = tree.parentIndex[root];
        }

        RigBone bone = model.getBone(nodes.get(root));

        if (bone == null || bone.usesWorldStretchOffset())
        {
            return null;
        }

        Vector3f modelDrop = ground.inverse().transformDirection(new Vector3f(0F, drop, 0F));

        return tree.seedRootOffset(root, modelDrop) ? modelDrop : null;
    }

    private static void orientKnees(IModel model, IKTree tree, List<ResolvedChain> resolved, Map<String, Integer> nodeIndex, Map<String, PivotFrame> frames)
    {
        for (int e = 0; e < resolved.size(); e++)
        {
            ResolvedChain r = resolved.get(e);
            List<String> ids = r.workIds();

            if (!r.chain().groundClamping() || ids.size() < 3)
            {
                continue;
            }

            Integer kneeIndex = nodeIndex.get(ids.get(ids.size() - 2));
            PivotFrame upper = frames.get(ids.get(ids.size() - 3));

            if (kneeIndex == null || upper == null || upper.parentRotation() == null)
            {
                continue;
            }

            IKJoint knee = tree.joints[kneeIndex];

            if (knee.locked[0] || knee.limited[0])
            {
                continue;
            }

            Vector3f bulge = restBulge(model, ids.subList(ids.size() - 3, ids.size()), upper.parentRotation());

            if (bulge == null)
            {
                continue;
            }

            Vector3f axis = knee.startWorldRotation.transform(new Vector3f(1F, 0F, 0F));
            Vector3f lever = new Vector3f(tree.effectors[e].startPosition).sub(knee.startPosition);
            Vector3f swing = axis.cross(lever, new Vector3f());
            float length = swing.length();

            if (length < EPS)
            {
                continue;
            }

            float along = swing.dot(bulge) / length;

            if (Math.abs(along) < 0.5F)
            {
                continue;
            }

            float slack = 0.02F;
            float open = 2.7F;

            knee.limited[0] = true;
            knee.limitMin[0] = along < 0F ? -slack : -open;
            knee.limitMax[0] = along < 0F ? open : slack;
        }
    }

    private static Vector3f restBulge(IModel model, List<String> triple, Quaternionf rootParentRotation)
    {
        RestChain rest = restChain(model, triple, rootParentRotation);

        if (rest == null || rest.elbow() == null)
        {
            return null;
        }

        Vector3f axis = new Vector3f(rest.effector()).sub(rest.root());

        if (axis.lengthSquared() < EPS * EPS)
        {
            return null;
        }

        Vector3f side = perpendicularTo(new Vector3f(rest.elbow()).sub(rest.root()), axis.normalize());

        return side == null ? null : rest.lift().transform(side);
    }

    private static Vector3f controllerShift(IModel model, String id, PivotFrame frame)
    {
        RigBone bone = model.getBone(id);

        if (bone == null || !bone.isRotationInDegrees() || frame.parentRotation() == null)
        {
            return new Vector3f();
        }

        Vector3f pose = bone.getBoneTransform().translate;
        Vector3f rest = bone.getRestTranslation();
        Vector3f local = new Vector3f(-(pose.x - rest.x), pose.y - rest.y, pose.z - rest.z).div(16F);

        return frame.parentRotation().transform(local);
    }

    private static Quaternionf controllerTurn(IModel model, String id, PivotFrame frame)
    {
        RigBone bone = model.getBone(id);

        if (bone == null || frame.parentRotation() == null)
        {
            return new Quaternionf();
        }

        Quaternionf local = bone.orientFromEuler(bone.getBoneTransform().rotate);
        Quaternionf parent = frame.parentRotation();

        return new Quaternionf(parent).mul(local).mul(new Quaternionf(parent).conjugate());
    }

    private static void applyGroup(IModel model, List<ModelIKCache.CompiledChain> group, Map<String, PivotFrame> frames, Map<String, JointDoF> jointDoF, Map<String, Vector3f> controllerTargets, Map<String, Vector3f> poleTargets, Map<String, Float> targetWeights, Map<String, Float> poleWeights, Map<String, IKControl> controls, GroundDetector.Context ground)
    {
        List<ResolvedChain> resolved = new ArrayList<>(group.size());

        for (ModelIKCache.CompiledChain chain : group)
        {
            ResolvedChain r = resolveChain(model, chain, frames, controllerTargets, poleTargets, targetWeights, poleWeights, controls, ground);

            if (r != null)
            {
                resolved.add(r);
            }
        }

        if (resolved.isEmpty())
        {
            return;
        }

        LinkedHashSet<String> nodeSet = new LinkedHashSet<>();

        for (ResolvedChain r : resolved)
        {
            nodeSet.addAll(r.workIds().subList(0, r.workIds().size() - 1));
        }

        List<String> nodes = new ArrayList<>(nodeSet);

        nodes.sort(Comparator.comparingInt((String bone) -> depthOf(model, bone)));

        IKTree tree = new IKTree(nodes.size(), resolved.size());
        Map<String, Integer> nodeIndex = new HashMap<>(nodes.size() * 2);

        for (int i = 0; i < nodes.size(); i++)
        {
            nodeIndex.put(nodes.get(i), i);
        }

        for (int i = 0; i < nodes.size(); i++)
        {
            PivotFrame frame = frames.get(nodes.get(i));

            if (frame == null)
            {
                return;
            }

            IKJoint joint = tree.joints[i];

            joint.startPosition.set(frame.position());
            joint.startWorldRotation.set(frame.worldRotation());
            tree.startParentRotation[i].set(frame.parentRotation());

            if (sourceAngles(model, nodes.get(i), joint.startAngles) == null)
            {
                return;
            }

            joint.angles.set(joint.startAngles);
            tree.parentIndex[i] = nearestAncestor(model, nodes.get(i), nodeIndex);

            JointDoF dof = jointDoF == null ? null : jointDoF.get(nodes.get(i));

            if (dof != null)
            {
                applyDoF(joint, dof);
            }
        }

        boolean[] chainTranslates = new boolean[resolved.size()];

        for (int e = 0; e < resolved.size(); e++)
        {
            ResolvedChain r = resolved.get(e);

            if (r.chain().rootTranslation())
            {
                chainTranslates[e] = allowRootTranslation(model, nodes, tree, nodeIndex.get(r.workIds().get(0)));
            }
        }

        Vector3f pelvisDrop = dropPelvis(model, nodes, tree, nodeIndex, resolved, ground);

        if (pelvisDrop != null)
        {
            for (ResolvedChain r : resolved)
            {
                if (Float.isNaN(r.groundDelta()) && r.chain().fkFollow())
                {
                    r.target().add(pelvisDrop);
                }
            }
        }

        IKTreeSolver.Pole[] poles = new IKTreeSolver.Pole[resolved.size()];

        for (int e = 0; e < resolved.size(); e++)
        {
            ResolvedChain r = resolved.get(e);
            List<String> workIds = r.workIds();
            PivotFrame effectorFrame = frames.get(workIds.get(workIds.size() - 1));
            Integer lastJoint = nodeIndex.get(workIds.get(workIds.size() - 2));
            Integer rootJoint = nodeIndex.get(workIds.get(0));

            if (effectorFrame == null || lastJoint == null || rootJoint == null)
            {
                return;
            }

            IKTree.Effector effector = tree.effector(e, lastJoint);

            effector.startPosition.set(effectorFrame.position());
            effector.weight = r.weight();

            Vector3f rootPosition = new Vector3f(tree.joints[rootJoint].startPosition).add(rootShift(tree, rootJoint));
            float reach = chainReach(tree, rootJoint, lastJoint, effector.startPosition);

            Vector3f goalSource = r.target();

            if (!Float.isNaN(r.groundDelta()))
            {
                goalSource = IKTreeSolver.softGoal(rootPosition, reach * GROUND_REACH_CAP, goalSource, 0F);
            }

            effector.goal.set(chainTranslates[e] && Float.isNaN(r.groundDelta()) ? goalSource : IKTreeSolver.softGoal(rootPosition, reach, goalSource, r.softness()));

            if (r.tipTarget() != null)
            {
                Quaternionf tipLocal = evaluatedRotation(model, workIds.get(workIds.size() - 1));

                if (tipLocal != null)
                {
                    effector.orientGoal = new Quaternionf(r.tipTarget()).mul(tipLocal.conjugate());
                    effector.orientWeight = reach / (float) Math.PI;
                }
            }

            Vector3f polePoint = r.polePoint();

            if (r.pole() && polePoint == null)
            {
                polePoint = restVirtualPole(model, workIds, tree.startParentRotation[rootJoint], rootPosition, reach);
            }

            Vector3f materialUp = polePoint == null ? null : poleMaterialUp(model, workIds, r.chain().poleTarget(), tree.startParentRotation[rootJoint], tree.joints[rootJoint].startWorldRotation);

            poles[e] = polePoint == null || materialUp == null ? null : new IKTreeSolver.Pole(rootJoint, polePoint, r.poleAngle(), materialUp);
        }

        orientKnees(model, tree, resolved, nodeIndex, frames);

        IKTreeSolver.Result result = IKTreeSolver.solve(tree, poles, IKTreeSolver.Params.DEFAULT);

        if (LOG_IK && logging)
        {
            logSolve(nodes, tree, poles, result);
        }

        writeTree(model, nodes, tree, resolved, frames);
    }

    private static boolean allowRootTranslation(IModel model, List<String> nodes, IKTree tree, Integer joint)
    {
        if (joint == null)
        {
            return false;
        }

        int root = joint;

        while (tree.parentIndex[root] >= 0)
        {
            root = tree.parentIndex[root];
        }

        RigBone bone = model.getBone(nodes.get(root));

        if (bone == null || bone.usesWorldStretchOffset())
        {
            return false;
        }

        return tree.joints[root].translatable || tree.allowTranslation(root, 1F);
    }

    private static void writeRootTranslation(IModel model, List<String> nodes, IKTree tree, float[] nodeWeight, Map<String, PivotFrame> frames)
    {
        for (int i = 0; i < nodes.size(); i++)
        {
            IKJoint joint = tree.joints[i];

            if (!joint.translatable || joint.translation.lengthSquared() < EPS * EPS)
            {
                continue;
            }

            RigBone bone = model.getBone(nodes.get(i));

            if (bone == null)
            {
                continue;
            }

            Vector3f local = new Quaternionf(tree.startParentRotation[i]).conjugate().transform(new Vector3f(joint.translation).mul(nodeWeight[i]));
            PivotFrame frame = frames.get(nodes.get(i));
            Vector3f scale = frame == null ? null : frame.scale();

            if (scale != null)
            {
                local.set(divide(local.x, scale.x), divide(local.y, scale.y), divide(local.z, scale.z));
            }

            Vector3f existing = bone.getOffset();

            bone.setOffset(existing == null ? local : local.add(existing));
        }
    }

    private static final float GROUND_REACH_CAP = 0.995F;

    private static Vector3f rootShift(IKTree tree, int joint)
    {
        int j = joint;

        while (tree.parentIndex[j] >= 0)
        {
            j = tree.parentIndex[j];
        }

        return tree.joints[j].translatable ? tree.joints[j].translation : new Vector3f();
    }

    private static float chainReach(IKTree tree, int rootJoint, int lastJoint, Vector3f effectorStart)
    {
        float total = effectorStart.distance(tree.joints[lastJoint].startPosition);
        int j = lastJoint;

        while (j != rootJoint && tree.parentIndex[j] >= 0)
        {
            int parent = tree.parentIndex[j];

            total += tree.joints[j].startPosition.distance(tree.joints[parent].startPosition);
            j = parent;
        }

        return total;
    }

    private static int nearestAncestor(IModel model, String bone, Map<String, Integer> nodeIndex)
    {
        String group = model.getParentGroupKey(bone);
        int depth = 0;

        while (group != null && !group.isEmpty() && depth < 256)
        {
            Integer index = nodeIndex.get(group);

            if (index != null)
            {
                return index;
            }

            String parent = model.getParentGroupKey(group);

            if (parent == null || parent.equals(group))
            {
                break;
            }

            group = parent;
            depth++;
        }

        return -1;
    }

    private static Vector3f sourceAngles(IModel model, String id, Vector3f dest)
    {
        RigBone bone = model.getBone(id);

        if (bone == null)
        {
            return null;
        }

        Vector3f channels = bone.getChannelRotation(dest);

        if (bone.getOrient() == null && bone.getBoneTransform().rotationMode != Transform.RotationMode.QUATERNION)
        {
            return channels;
        }

        return Matrices.toCompatibleEulerZYXRadians(bone.evaluatedRotation(), new Vector3f(channels), dest);
    }

    private static Quaternionf evaluatedRotation(IModel model, String id)
    {
        RigBone bone = model.getBone(id);

        return bone == null ? null : bone.evaluatedRotation();
    }

    private static boolean writeOrient(IModel model, String id, Quaternionf orient)
    {
        RigBone bone = model.getBone(id);

        if (bone == null)
        {
            return false;
        }

        bone.setOrient(orient);

        return true;
    }

    private static void applyDoF(IKJoint joint, JointDoF dof)
    {
        float toRad = (float) (Math.PI / 180.0);

        joint.locked[0] = dof.lockX;
        joint.locked[1] = dof.lockY;
        joint.locked[2] = dof.lockZ;

        joint.limited[0] = dof.limitX;
        joint.limited[1] = dof.limitY;
        joint.limited[2] = dof.limitZ;

        joint.limitMin[0] = dof.minX * toRad;
        joint.limitMin[1] = dof.minY * toRad;
        joint.limitMin[2] = dof.minZ * toRad;

        joint.limitMax[0] = dof.maxX * toRad;
        joint.limitMax[1] = dof.maxY * toRad;
        joint.limitMax[2] = dof.maxZ * toRad;

        joint.stiffness[0] = dof.stiffnessX;
        joint.stiffness[1] = dof.stiffnessY;
        joint.stiffness[2] = dof.stiffnessZ;
    }

    private record RestChain(Vector3f root, Vector3f elbow, Vector3f effector, Quaternionf lift)
    {
    }

    private static RestChain restChain(IModel model, List<String> workIds, Quaternionf rootParentRotation)
    {
        if (workIds.size() < 2)
        {
            return null;
        }

        boolean bent = workIds.size() >= 3;

        if (model instanceof Model cubic)
        {
            ModelGroup root = cubic.getGroup(workIds.get(0));
            ModelGroup elbow = bent ? cubic.getGroup(workIds.get(1)) : null;
            ModelGroup effector = cubic.getGroup(workIds.get(workIds.size() - 1));

            if (root == null || effector == null || (bent && elbow == null))
            {
                return null;
            }

            Quaternionf restParent = cubicRestParentRotation(cubic, workIds.get(0));

            return new RestChain(root.initial.translate, elbow == null ? null : elbow.initial.translate, effector.initial.translate, new Quaternionf(rootParentRotation).mul(restParent.conjugate()));
        }
        else if (model instanceof BOBJModel bobj)
        {
            Map<String, BOBJBone> bones = bobj.getArmature().bones;
            BOBJBone root = bones.get(workIds.get(0));
            BOBJBone elbow = bent ? bones.get(workIds.get(1)) : null;
            BOBJBone effector = bones.get(workIds.get(workIds.size() - 1));

            if (root == null || effector == null || (bent && elbow == null))
            {
                return null;
            }

            Quaternionf bindParent = root.boneMat.getUnnormalizedRotation(new Quaternionf());

            return new RestChain(root.boneMat.getTranslation(new Vector3f()), elbow == null ? null : elbow.boneMat.getTranslation(new Vector3f()), effector.boneMat.getTranslation(new Vector3f()), new Quaternionf(rootParentRotation).mul(bindParent.conjugate()));
        }

        return null;
    }

    private static Vector3f restVirtualPole(IModel model, List<String> workIds, Quaternionf rootParentRotation, Vector3f rootPosition, float reach)
    {
        RestChain rest = restChain(model, workIds, rootParentRotation);

        if (rest == null)
        {
            return null;
        }

        Vector3f axis = new Vector3f(rest.effector()).sub(rest.root());

        if (axis.lengthSquared() < EPS * EPS)
        {
            return null;
        }

        axis.normalize();

        if (rest.elbow() == null)
        {
            return null;
        }

        Vector3f side = perpendicularTo(new Vector3f(rest.elbow()).sub(rest.root()), axis);

        if (side == null)
        {
            return null;
        }

        rest.lift().transform(side);

        return new Vector3f(rootPosition).fma(reach, side);
    }

    private static Vector3f poleMaterialUp(IModel model, List<String> workIds, String poleTarget, Quaternionf rootParentRotation, Quaternionf rootStartWorldRotation)
    {
        RestChain rest = restChain(model, workIds, rootParentRotation);

        if (rest == null)
        {
            return null;
        }

        Vector3f axis = new Vector3f(rest.effector()).sub(rest.root());

        if (axis.lengthSquared() < EPS * EPS)
        {
            return null;
        }

        axis.normalize();

        Vector3f poleRest = restPosition(model, poleTarget);
        Vector3f side = poleRest == null ? null : perpendicularTo(new Vector3f(poleRest).sub(rest.root()), axis);

        if (side == null && rest.elbow() != null)
        {
            side = perpendicularTo(new Vector3f(rest.elbow()).sub(rest.root()), axis);
        }

        if (side == null)
        {
            side = new Vector3f(axis).cross(0F, 0F, 1F);

            if (side.lengthSquared() < EPS * EPS)
            {
                side.set(axis).cross(0F, 1F, 0F);
            }

            side.normalize();
        }

        rest.lift().transform(side);

        return new Quaternionf(rootStartWorldRotation).conjugate().transform(side);
    }

    private static Vector3f restPosition(IModel model, String id)
    {
        if (id == null || id.isEmpty())
        {
            return null;
        }

        RigBone bone = model.getBone(id);

        return bone == null ? null : bone.getRestTranslation();
    }

    private static Quaternionf cubicRestParentRotation(Model cubic, String rootId)
    {
        Quaternionf rest = new Quaternionf();
        String id = cubic.getParentGroupKey(rootId);
        int guard = 0;

        while (id != null && !id.isEmpty() && guard++ < 256)
        {
            ModelGroup bone = cubic.getGroup(id);

            if (bone == null)
            {
                break;
            }

            rest = Matrices.toLocalRotationZYXDegrees(bone.initial.rotate).mul(rest);

            String parent = cubic.getParentGroupKey(id);

            if (parent == null || parent.equals(id))
            {
                break;
            }

            id = parent;
        }

        return rest;
    }

    private static void writeTree(IModel model, List<String> nodes, IKTree tree, List<ResolvedChain> resolved, Map<String, PivotFrame> frames)
    {
        int n = nodes.size();
        float[] nodeWeight = new float[n];

        for (int e = 0; e < resolved.size(); e++)
        {
            float weight = resolved.get(e).weight();

            for (int i = 0; i < n; i++)
            {
                if (tree.moves(e, i))
                {
                    nodeWeight[i] = Math.max(nodeWeight[i], weight);
                }
            }
        }

        Quaternionf[] blendedWorld = new Quaternionf[n];
        Quaternionf[] blendedParentOf = new Quaternionf[n];

        for (int i = 0; i < n; i++)
        {
            Quaternionf evaluated = evaluatedRotation(model, nodes.get(i));

            if (evaluated == null)
            {
                return;
            }

            Quaternionf solvedLocal = Matrices.toLocalRotationZYXRadians(tree.joints[i].angles);
            Quaternionf applied = nodeWeight[i] >= 1F - EPS ? solvedLocal : evaluated.slerp(solvedLocal, nodeWeight[i]);

            if (!writeOrient(model, nodes.get(i), applied))
            {
                return;
            }

            int parent = tree.parentIndex[i];
            Quaternionf blendedParent;

            if (parent < 0)
            {
                blendedParent = new Quaternionf(tree.startParentRotation[i]);
            }
            else
            {
                Quaternionf delta = new Quaternionf(blendedWorld[parent]).mul(new Quaternionf(tree.joints[parent].startWorldRotation).conjugate());

                blendedParent = delta.mul(tree.startParentRotation[i]);
            }

            blendedParentOf[i] = new Quaternionf(blendedParent);
            blendedWorld[i] = blendedParent.mul(applied, new Quaternionf());
        }

        for (int e = 0; e < resolved.size(); e++)
        {
            ResolvedChain r = resolved.get(e);

            if (r.tipTarget() == null)
            {
                continue;
            }

            List<String> workIds = r.workIds();
            String tipId = workIds.get(workIds.size() - 1);
            PivotFrame tipFrame = frames.get(tipId);
            Integer lastJoint = null;

            for (int i = 0; i < n; i++)
            {
                if (nodes.get(i).equals(workIds.get(workIds.size() - 2)))
                {
                    lastJoint = i;
                    break;
                }
            }

            if (tipFrame == null || lastJoint == null)
            {
                continue;
            }

            Quaternionf lastDelta = new Quaternionf(blendedWorld[lastJoint]).mul(new Quaternionf(tree.joints[lastJoint].startWorldRotation).conjugate());
            Quaternionf tipParent = lastDelta.mul(new Quaternionf(tipFrame.parentRotation()));
            Quaternionf tipLocal = tipParent.conjugate().mul(r.tipTarget());
            Quaternionf evaluated = evaluatedRotation(model, tipId);

            if (evaluated == null)
            {
                continue;
            }

            writeOrient(model, tipId, r.weight() >= 1F - EPS ? tipLocal : evaluated.slerp(tipLocal, r.weight()));
        }

        for (ResolvedChain r : resolved)
        {
            if (r.chain().stretch() || r.chain().squash())
            {
                stretchToTarget(model, nodes, tree, r, frames, blendedParentOf, blendedWorld);
            }
        }

        writeRootTranslation(model, nodes, tree, nodeWeight, frames);
    }

    private static void stretchToTarget(IModel model, List<String> nodes, IKTree tree, ResolvedChain r, Map<String, PivotFrame> frames, Quaternionf[] blendedParentOf, Quaternionf[] blendedWorld)
    {
        List<String> workIds = r.workIds();
        int lastJoint = indexOf(nodes, workIds.get(workIds.size() - 2));
        int effectorIndex = -1;

        for (int e = 0; e < tree.effectors.length; e++)
        {
            if (tree.effectors[e].joint == lastJoint)
            {
                effectorIndex = e;
                break;
            }
        }

        if (effectorIndex < 0 || lastJoint < 0)
        {
            return;
        }

        Quaternionf tipParent = null;
        PivotFrame tipFrame = frames.get(workIds.get(workIds.size() - 1));

        if (tipFrame != null)
        {
            tipParent = new Quaternionf(blendedWorld[lastJoint])
                .mul(new Quaternionf(tree.joints[lastJoint].startWorldRotation).conjugate())
                .mul(tipFrame.parentRotation());
        }

        Vector3f gap = new Vector3f(r.target()).sub(tree.effectors[effectorIndex].position).mul(r.weight());

        if (gap.lengthSquared() < EPS * EPS)
        {
            return;
        }

        int reach = lastGeometryIndex(model, workIds);

        Vector3f[] solved = new Vector3f[workIds.size()];

        for (int i = 0; i < workIds.size(); i++)
        {
            int node = indexOf(nodes, workIds.get(i));

            solved[i] = node >= 0 ? tree.joints[node].position
                : i == workIds.size() - 1 ? tree.effectors[effectorIndex].position : null;

            if (solved[i] == null)
            {
                return;
            }
        }

        boolean shortfall = fellShort(gap, solved[0], tree.effectors[effectorIndex].position);

        if (!(shortfall ? r.chain().stretch() : r.chain().squash()))
        {
            return;
        }

        float total = 0F;

        for (int i = 0; i < reach; i++)
        {
            total += solved[i].distance(solved[i + 1]);
        }

        boolean rootOnly = reach == 0;

        if (!rootOnly && total < EPS)
        {
            return;
        }

        Vector3f cumulative = new Vector3f();

        for (int i = rootOnly ? 0 : 1; i <= reach && i < workIds.size(); i++)
        {
            Vector3f share = rootOnly
                ? new Vector3f(gap)
                : new Vector3f(gap).mul(solved[i - 1].distance(solved[i]) / total);

            String bone = workIds.get(i);
            int node = indexOf(nodes, bone);
            Quaternionf parentFrame = node >= 0 && blendedParentOf[node] != null ? blendedParentOf[node] : tipParent;

            cumulative.add(share);
            writeStretchOffset(model, bone, frames.get(bone), parentFrame, share, cumulative);
        }
    }

    private static boolean fellShort(Vector3f gap, Vector3f root, Vector3f tip)
    {
        Vector3f radial = new Vector3f(tip).sub(root);

        return radial.lengthSquared() < EPS * EPS || gap.dot(radial) >= 0F;
    }

    private static void writeStretchOffset(IModel model, String bone, PivotFrame frame, Quaternionf parentFrame, Vector3f share, Vector3f cumulative)
    {
        RigBone target = model.getBone(bone);

        if (target == null)
        {
            return;
        }

        if (target.usesWorldStretchOffset())
        {
            target.setOffset(new Vector3f(cumulative));

            return;
        }

        if (parentFrame == null)
        {
            return;
        }

        Vector3f local = new Quaternionf(parentFrame).conjugate().transform(new Vector3f(share));
        Vector3f scale = frame == null ? null : frame.scale();

        if (scale != null)
        {
            local.set(divide(local.x, scale.x), divide(local.y, scale.y), divide(local.z, scale.z));
        }

        target.setOffset(local);
    }

    private static float divide(float value, float by)
    {
        return Math.abs(by) < EPS ? value : value / by;
    }

    private static int indexOf(List<String> nodes, String bone)
    {
        for (int i = 0; i < nodes.size(); i++)
        {
            if (nodes.get(i).equals(bone))
            {
                return i;
            }
        }

        return -1;
    }

    private static int lastGeometryIndex(IModel model, List<String> chainIds)
    {
        if (model instanceof Model cubic)
        {
            for (int i = chainIds.size() - 1; i >= 0; i--)
            {
                ModelGroup bone = cubic.getGroup(chainIds.get(i));

                if (bone != null && (!bone.cubes.isEmpty() || !bone.meshes.isEmpty()))
                {
                    return i;
                }
            }
        }

        return chainIds.size() - 1;
    }

    private static void logSolve(List<String> nodes, IKTree tree, IKTreeSolver.Pole[] poles, IKTreeSolver.Result result)
    {
        String key = nodes.toString();
        float[] previous = LOG_ORIENTS.get(key);
        Vector3f previousGoal = LOG_GOALS.get(key);
        IKTree.Effector effector = tree.effectors[0];
        float reach = tree.reach(0);
        float goalMoved = previousGoal == null ? Float.MAX_VALUE : previousGoal.distance(effector.goal);
        float jump = 0F;

        float[] snapshot = new float[tree.joints.length * 4];

        for (int i = 0; i < tree.joints.length; i++)
        {
            Quaternionf world = tree.joints[i].worldRotation;

            snapshot[i * 4] = world.x;
            snapshot[i * 4 + 1] = world.y;
            snapshot[i * 4 + 2] = world.z;
            snapshot[i * 4 + 3] = world.w;

            if (previous != null && previous.length == snapshot.length)
            {
                float dot = Math.abs(world.x * previous[i * 4] + world.y * previous[i * 4 + 1]
                    + world.z * previous[i * 4 + 2] + world.w * previous[i * 4 + 3]);

                jump = Math.max(jump, 2F * (float) Math.acos(Math.min(1F, dot)));
            }
        }

        LOG_ORIENTS.put(key, snapshot);
        LOG_GOALS.put(key, new Vector3f(effector.goal));
        logSolves++;

        float jumpDeg = jump * 180F / (float) Math.PI;
        float expectedDeg = reach > EPS ? goalMoved / reach * 180F / (float) Math.PI : 0F;
        boolean repeat = goalMoved < EPS;
        boolean disproportionate = jumpDeg > LOG_JUMP_DEG && jumpDeg > expectedDeg * LOG_DISPROPORTION;
        boolean interesting = !result.reached() || (!repeat && disproportionate);

        if (repeat && jumpDeg > LOG_JUMP_DEG)
        {
            logRepeats++;
            interesting = logRepeats <= 3;
        }

        if (!interesting || logFrame >= LOG_FRAMES)
        {
            return;
        }

        logFrame++;

        LOG.append(!result.reached() ? "MISSED " : repeat ? "REPEAT " : "JUMP ")
            .append("solve #").append(logSolves)
            .append(" tree ").append(nodes)
            .append(" goal ").append(fmt(effector.goal))
            .append(" moved ").append(String.format("%.4f", goalMoved))
            .append(" (reach ").append(String.format("%.3f", reach)).append(")")
            .append(" worst angle jump ").append(String.format("%.2f", jumpDeg))
            .append(" deg (expected ").append(String.format("%.2f", expectedDeg)).append(")")
            .append(" err ").append(result.error())
            .append(" iters ").append(result.iterations()).append('\n');

        if (poles != null && poles.length > 0 && poles[0] != null && poles[0].polePoint() != null)
        {
            IKTreeSolver.Pole pole = poles[0];
            Vector3f root = tree.joints[pole.rootJoint()].position;
            Vector3f axis = new Vector3f(effector.goal).sub(root);
            Vector3f toPole = new Vector3f(pole.polePoint()).sub(root);

            Vector3f elbow = new Vector3f(tree.joints[Math.min(1, tree.joints.length - 1)].position).sub(root);

            LOG.append("  pole ").append(fmt(pole.polePoint()))
                .append(" angle-off-axis ").append(String.format("%.2f", angleBetween(toPole, axis)))
                .append(" deg, chain BEND ").append(String.format("%.2f", angleBetween(elbow, axis)))
                .append(" deg, pole twist applied ").append(String.format("%.2f", result.poleTwistDeg()))
                .append(" deg\n");
        }

        for (int i = 0; i < tree.joints.length; i++)
        {
            LOG.append("  ").append(nodes.get(i))
                .append(" in ").append(fmtDeg(tree.joints[i].startAngles))
                .append(" out ").append(fmtDeg(tree.joints[i].angles)).append('\n');
        }
    }

    private static float angleBetween(Vector3f a, Vector3f b)
    {
        float lengths = a.length() * b.length();

        if (lengths < EPS)
        {
            return 0F;
        }

        float cos = Math.max(-1F, Math.min(1F, a.dot(b) / lengths));

        return (float) Math.toDegrees(Math.acos(cos));
    }

    private static String fmt(Vector3f v)
    {
        return String.format("(%+.4f, %+.4f, %+.4f)", v.x, v.y, v.z);
    }

    private static String fmtDeg(Vector3f radians)
    {
        float toDeg = (float) (180.0 / Math.PI);

        return String.format("(%+.2f, %+.2f, %+.2f)", radians.x * toDeg, radians.y * toDeg, radians.z * toDeg);
    }

    static String autoTailId(IModel model, List<String> chainIds)
    {
        if (chainIds.size() < 4 || !(model instanceof Model cubic))
        {
            return null;
        }

        String lastId = chainIds.get(chainIds.size() - 1);
        ModelGroup last = cubic.getGroup(lastId);

        if (last == null || !last.cubes.isEmpty() || !last.meshes.isEmpty() || !last.children.isEmpty())
        {
            return null;
        }

        return lastId;
    }

    private static void shiftTargetForTail(Vector3f target, Quaternionf tipTarget, String effectorId, String tailId, Map<String, PivotFrame> frames)
    {
        PivotFrame eff = frames.get(effectorId);
        PivotFrame tail = frames.get(tailId);

        if (eff == null || tail == null || eff.worldRotation() == null)
        {
            return;
        }

        Vector3f offsetLocal = new Quaternionf(eff.worldRotation()).conjugate().transform(new Vector3f(tail.position()).sub(eff.position()));
        Vector3f shift = new Quaternionf(tipTarget).transform(offsetLocal);

        target.sub(shift);
    }

    private static Vector3f resolvePolePoint(boolean pole, String poleTarget, Map<String, PivotFrame> frames, Map<String, Vector3f> poleTargets, Map<String, Float> poleWeights)
    {
        if (!pole || poleTarget == null || poleTarget.isEmpty())
        {
            return null;
        }

        Vector3f override = poleTargets == null ? null : poleTargets.get(poleTarget);
        PivotFrame frame = frames.get(poleTarget);
        Vector3f config = frame == null ? null : new Vector3f(frame.position());

        if (override == null)
        {
            return config;
        }

        return config == null ? new Vector3f(override) : config.lerp(override, weightOf(poleWeights, poleTarget));
    }

    private static float weightOf(Map<String, Float> weights, String id)
    {
        return weights == null ? 1F : weights.getOrDefault(id, 1F);
    }

    private static Vector3f perpendicularTo(Vector3f v, Vector3f axis)
    {
        Vector3f out = new Vector3f(v);
        float dot = out.dot(axis);

        out.x -= axis.x * dot;
        out.y -= axis.y * dot;
        out.z -= axis.z * dot;

        return out.lengthSquared() < EPS * EPS ? null : out.normalize();
    }
}

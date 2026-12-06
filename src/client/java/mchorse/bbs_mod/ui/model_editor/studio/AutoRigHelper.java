package mchorse.bbs_mod.ui.model_editor.studio;

import mchorse.bbs_mod.cubic.animation.ProceduralBone;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.model.config.ModelConfig;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates standard starter skeletons (Humanoid, Quadruped, Free) and
 * auto-detects procedural/rig bone roles on existing custom models.
 */
public class AutoRigHelper
{
    public enum RigPreset
    {
        HUMANOID,
        QUADRUPED,
        FREE
    }

    public static void applyPreset(Model model, ModelConfig config, RigPreset preset)
    {
        if (model == null)
        {
            return;
        }

        model.topGroups.clear();
        model.textureWidth = 64;
        model.textureHeight = 64;

        if (preset == RigPreset.HUMANOID)
        {
            buildHumanoid(model);
        }
        else if (preset == RigPreset.QUADRUPED)
        {
            buildQuadruped(model);
        }
        else
        {
            buildFree(model);
        }

        model.initialize();

        if (config != null)
        {
            configurePreset(model, config, preset);
        }
    }

    private static void buildHumanoid(Model model)
    {
        ModelGroup anchor = group("anchor", 0F, 0F, 0F);
        ModelGroup body = group("body", 0F, 12F, 0F);
        ModelGroup head = group("head", 0F, 24F, 0F);
        ModelGroup rightArm = group("right_arm", -5F, 22F, 0F);
        ModelGroup leftArm = group("left_arm", 5F, 22F, 0F);
        ModelGroup rightLeg = group("right_leg", -2F, 12F, 0F);
        ModelGroup leftLeg = group("left_leg", 2F, 12F, 0F);

        body.cubes.add(boxCube("body", -4F, 12F, -2F, 8F, 12F, 4F, 16F, 16F, model));
        head.cubes.add(boxCube("head", -4F, 24F, -4F, 8F, 8F, 8F, 0F, 0F, model));
        rightArm.cubes.add(boxCube("right_arm", -8F, 12F, -2F, 4F, 12F, 4F, 40F, 16F, model));
        leftArm.cubes.add(boxCube("left_arm", 4F, 12F, -2F, 4F, 12F, 4F, 32F, 48F, model));
        rightLeg.cubes.add(boxCube("right_leg", -4F, 0F, -2F, 4F, 12F, 4F, 0F, 16F, model));
        leftLeg.cubes.add(boxCube("left_leg", 0F, 0F, -2F, 4F, 12F, 4F, 16F, 48F, model));

        body.children.add(head);
        body.children.add(rightArm);
        body.children.add(leftArm);

        anchor.children.add(body);
        anchor.children.add(rightLeg);
        anchor.children.add(leftLeg);

        model.topGroups.add(anchor);
    }

    private static void buildQuadruped(Model model)
    {
        ModelGroup anchor = group("anchor", 0F, 0F, 0F);
        ModelGroup body = group("body", 0F, 14F, 0F);
        ModelGroup head = group("head", 0F, 16F, -8F);
        ModelGroup tail = group("tail", 0F, 15F, 8F);
        ModelGroup frontRight = group("leg_front_right", -3F, 10F, -6F);
        ModelGroup frontLeft = group("leg_front_left", 3F, 10F, -6F);
        ModelGroup backRight = group("leg_back_right", -3F, 10F, 6F);
        ModelGroup backLeft = group("leg_back_left", 3F, 10F, 6F);

        body.cubes.add(boxCube("body", -5F, 10F, -8F, 10F, 8F, 16F, 0F, 0F, model));
        head.cubes.add(boxCube("head", -4F, 13F, -15F, 8F, 7F, 7F, 0F, 0F, model));
        tail.cubes.add(boxCube("tail", -1F, 13F, 8F, 2F, 2F, 7F, 0F, 0F, model));
        frontRight.cubes.add(boxCube("leg_front_right", -5F, 0F, -8F, 4F, 10F, 4F, 0F, 0F, model));
        frontLeft.cubes.add(boxCube("leg_front_left", 1F, 0F, -8F, 4F, 10F, 4F, 0F, 0F, model));
        backRight.cubes.add(boxCube("leg_back_right", -5F, 0F, 4F, 4F, 10F, 4F, 0F, 0F, model));
        backLeft.cubes.add(boxCube("leg_back_left", 1F, 0F, 4F, 4F, 10F, 4F, 0F, 0F, model));

        body.children.add(head);
        body.children.add(tail);

        anchor.children.add(body);
        anchor.children.add(frontRight);
        anchor.children.add(frontLeft);
        anchor.children.add(backRight);
        anchor.children.add(backLeft);

        model.topGroups.add(anchor);
        AutoUVPacker.packModel(model, 1);
    }

    private static void buildFree(Model model)
    {
        ModelGroup root = group("root", 0F, 0F, 0F);
        ModelGroup body = group("body", 0F, 8F, 0F);

        body.cubes.add(boxCube("body", -4F, 0F, -4F, 8F, 8F, 8F, 0F, 0F, model));
        root.children.add(body);
        model.topGroups.add(root);
    }

    private static ModelGroup group(String id, float px, float py, float pz)
    {
        ModelGroup group = new ModelGroup(id);

        group.initial.translate.set(px, py, pz);

        return group;
    }

    private static ModelCube boxCube(String name, float ox, float oy, float oz, float sx, float sy, float sz, float u, float v, Model model)
    {
        ModelCube cube = new ModelCube();

        cube.name = name;
        cube.origin.set(ox, oy, oz);
        cube.size.set(sx, sy, sz);
        cube.pivot.set(ox + sx * 0.5F, oy + sy * 0.5F, oz + sz * 0.5F);
        cube.setupBoxUV(new Vector2f(u, v), false);
        cube.generateQuads(model.textureWidth, model.textureHeight);

        return cube;
    }

    private static void configurePreset(Model model, ModelConfig config, RigPreset preset)
    {
        Map<String, String> proc = new LinkedHashMap<>();
        Map<String, String> flipped = new LinkedHashMap<>();

        if (preset == RigPreset.HUMANOID)
        {
            config.anchor.set("anchor");
            config.poseGroup.set("humanoid");
            config.procedural.set(true);
            config.lookAt.head.set("head");
            config.lookAt.pitch.set(true);
            config.lookAt.headLimit.set(45F);

            proc.put(ProceduralBone.HEAD.id, "head");
            proc.put(ProceduralBone.TORSO.id, "body");
            proc.put(ProceduralBone.RIGHT_ARM.id, "right_arm");
            proc.put(ProceduralBone.LEFT_ARM.id, "left_arm");
            proc.put(ProceduralBone.RIGHT_LEG.id, "right_leg");
            proc.put(ProceduralBone.LEFT_LEG.id, "left_leg");
            proc.put(ProceduralBone.ANCHOR.id, "anchor");

            flipped.put("right_arm", "left_arm");
            flipped.put("left_arm", "right_arm");
            flipped.put("right_leg", "left_leg");
            flipped.put("left_leg", "right_leg");
        }
        else if (preset == RigPreset.QUADRUPED)
        {
            config.anchor.set("anchor");
            config.poseGroup.set("quadruped");
            config.procedural.set(false);
            config.lookAt.head.set("head");
            config.lookAt.pitch.set(true);
            config.lookAt.headLimit.set(45F);

            flipped.put("leg_front_right", "leg_front_left");
            flipped.put("leg_front_left", "leg_front_right");
            flipped.put("leg_back_right", "leg_back_left");
            flipped.put("leg_back_left", "leg_back_right");
        }
        else
        {
            config.anchor.set("root");
            config.poseGroup.set("");
            config.procedural.set(false);
            config.lookAt.head.set("");
        }

        config.proceduralBones.set(proc);
        config.flippedParts.set(flipped);
        config.rebuild();
    }

    /**
     * Inspects existing group names on a custom model and maps matching
     * anchor, look-at, procedural, and mirror pairs in {@link ModelConfig}.
     */
    public static int autoMapExisting(Model model, ModelConfig config)
    {
        if (model == null || config == null)
        {
            return 0;
        }

        Collection<String> keys = model.getAllGroupKeys();
        String head = findMatch(keys, "head", "skull", "neck");
        String torso = findMatch(keys, "torso", "body", "chest", "spine");
        String rightArm = findMatch(keys, "right_arm", "arm_right", "r_arm", "rightarm", "armr");
        String leftArm = findMatch(keys, "left_arm", "arm_left", "l_arm", "leftarm", "arml");
        String rightLeg = findMatch(keys, "right_leg", "leg_right", "r_leg", "rightleg", "legr");
        String leftLeg = findMatch(keys, "left_leg", "leg_left", "l_leg", "leftleg", "legl");
        String anchor = findMatch(keys, "anchor", "root", "pelvis", "hips", "waist");

        if (anchor.isEmpty() && !torso.isEmpty())
        {
            anchor = torso;
        }

        int count = 0;
        Map<String, String> proc = new LinkedHashMap<>(config.proceduralBones.get());
        Map<String, String> flipped = new LinkedHashMap<>(config.flippedParts.get());

        count += mapRole(proc, ProceduralBone.HEAD, head);
        count += mapRole(proc, ProceduralBone.TORSO, torso);
        count += mapRole(proc, ProceduralBone.RIGHT_ARM, rightArm);
        count += mapRole(proc, ProceduralBone.LEFT_ARM, leftArm);
        count += mapRole(proc, ProceduralBone.RIGHT_LEG, rightLeg);
        count += mapRole(proc, ProceduralBone.LEFT_LEG, leftLeg);
        count += mapRole(proc, ProceduralBone.ANCHOR, anchor);

        if (!anchor.isEmpty())
        {
            config.anchor.set(anchor);
        }

        if (!head.isEmpty())
        {
            config.lookAt.head.set(head);
            config.lookAt.pitch.set(true);
        }

        if (!rightArm.isEmpty() && !leftArm.isEmpty())
        {
            flipped.put(rightArm, leftArm);
            flipped.put(leftArm, rightArm);
        }

        if (!rightLeg.isEmpty() && !leftLeg.isEmpty())
        {
            flipped.put(rightLeg, leftLeg);
            flipped.put(leftLeg, rightLeg);
        }

        if (count >= 4)
        {
            config.procedural.set(true);
        }

        config.proceduralBones.set(proc);
        config.flippedParts.set(flipped);
        config.rebuild();

        return count;
    }

    private static int mapRole(Map<String, String> proc, ProceduralBone role, String bone)
    {
        if (bone.isEmpty())
        {
            return 0;
        }

        proc.put(role.id, bone);

        return 1;
    }

    private static String findMatch(Collection<String> keys, String... aliases)
    {
        for (String alias : aliases)
        {
            for (String key : keys)
            {
                if (key.equalsIgnoreCase(alias))
                {
                    return key;
                }
            }
        }

        for (String alias : aliases)
        {
            for (String key : keys)
            {
                if (key.toLowerCase().contains(alias))
                {
                    return key;
                }
            }
        }

        return "";
    }

    public enum SkeletonLOD
    {
        STANDARD(UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_LOD_STANDARD),
        NO_FINGERS(UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_LOD_NO_FINGERS),
        BASIC(UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_LOD_BASIC),
        THREE_FINGER(UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_LOD_THREE_FINGER);

        public final IKey label;

        SkeletonLOD(IKey label)
        {
            this.label = label;
        }
    }

    public static class MixamoMarkers
    {
        public float chinX;
        public float chinY;
        public float wristLX;
        public float wristLY;
        public float wristRX;
        public float wristRY;
        public float elbowLX;
        public float elbowLY;
        public float elbowRX;
        public float elbowRY;
        public float kneeLX;
        public float kneeLY;
        public float kneeRX;
        public float kneeRY;
        public float groinX;
        public float groinY;
        public float bodyZ;
        public float minY;
        public float maxY;
    }

    public static class AnalysisResult
    {
        public final boolean success;
        public final boolean human;
        public final IKey message;
        public final IKey suggestion;

        public AnalysisResult(boolean success, boolean human, IKey message, IKey suggestion)
        {
            this.success = success;
            this.human = human;
            this.message = message;
            this.suggestion = suggestion;
        }
    }

    public static List<ModelCube> collectAllCubes(Model model)
    {
        List<ModelCube> out = new ArrayList<>();

        if (model == null)
        {
            return out;
        }

        for (ModelGroup group : model.getOrderedGroups())
        {
            out.addAll(group.cubes);
        }

        return out;
    }

    public static MixamoMarkers computeDefaultMarkers(Model model)
    {
        MixamoMarkers m = new MixamoMarkers();
        List<ModelCube> cubes = collectAllCubes(model);

        float minX = -8F;
        float maxX = 8F;
        float minY = 0F;
        float maxY = 32F;
        float minZ = -4F;
        float maxZ = 4F;

        if (!cubes.isEmpty())
        {
            minX = Float.POSITIVE_INFINITY;
            maxX = Float.NEGATIVE_INFINITY;
            minY = Float.POSITIVE_INFINITY;
            maxY = Float.NEGATIVE_INFINITY;
            minZ = Float.POSITIVE_INFINITY;
            maxZ = Float.NEGATIVE_INFINITY;

            for (ModelCube c : cubes)
            {
                minX = Math.min(minX, Math.min(c.origin.x, c.origin.x + c.size.x));
                maxX = Math.max(maxX, Math.max(c.origin.x, c.origin.x + c.size.x));
                minY = Math.min(minY, Math.min(c.origin.y, c.origin.y + c.size.y));
                maxY = Math.max(maxY, Math.max(c.origin.y, c.origin.y + c.size.y));
                minZ = Math.min(minZ, Math.min(c.origin.z, c.origin.z + c.size.z));
                maxZ = Math.max(maxZ, Math.max(c.origin.z, c.origin.z + c.size.z));
            }
        }

        float height = Math.max(8F, maxY - minY);
        float halfSpan = Math.max(6F, Math.max(Math.abs(minX), Math.abs(maxX)));
        float centerX = (minX + maxX) * 0.5F;

        m.minY = minY;
        m.maxY = maxY;
        m.bodyZ = (minZ + maxZ) * 0.5F;
        m.chinX = centerX;
        m.chinY = minY + height * 0.74F;
        m.groinX = centerX;
        m.groinY = minY + height * 0.42F;

        float armY = minY + height * 0.65F;
        float kneeY = minY + height * 0.21F;

        /* Positive X is viewer right (character left), negative X is viewer left (character right) */
        m.elbowLX = centerX + halfSpan * 0.52F;
        m.elbowLY = armY;
        m.elbowRX = centerX - halfSpan * 0.52F;
        m.elbowRY = armY;

        m.wristLX = centerX + halfSpan * 0.85F;
        m.wristLY = armY;
        m.wristRX = centerX - halfSpan * 0.85F;
        m.wristRY = armY;

        m.kneeLX = centerX + Math.max(2F, halfSpan * 0.24F);
        m.kneeLY = kneeY;
        m.kneeRX = centerX - Math.max(2F, halfSpan * 0.24F);
        m.kneeRY = kneeY;

        return m;
    }

    public static AnalysisResult analyzeMarkers(Model model, MixamoMarkers m)
    {
        List<ModelCube> cubes = collectAllCubes(model);

        if (cubes.isEmpty())
        {
            return new AnalysisResult(false, false, UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_FAIL_EMPTY, UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_FAIL_EMPTY_TIP);
        }

        float avgKneeY = (m.kneeLY + m.kneeRY) * 0.5F;

        if (m.chinY <= m.groinY + 1.5F || m.groinY <= avgKneeY + 1F)
        {
            return new AnalysisResult(false, false, UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_FAIL_VERTICAL, UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_FAIL_VERTICAL_TIP);
        }

        float spanL = Math.abs(m.wristLX - m.groinX);
        float spanR = Math.abs(m.wristRX - m.groinX);
        float elbowL = Math.abs(m.elbowLX - m.groinX);
        float elbowR = Math.abs(m.elbowRX - m.groinX);

        if (spanL < 1.5F || spanR < 1.5F || elbowL < 1F || elbowR < 1F || spanL + 0.2F < elbowL || spanR + 0.2F < elbowR)
        {
            return new AnalysisResult(false, false, UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_FAIL_ARMS, UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_FAIL_ARMS_TIP);
        }

        float height = Math.max(1F, m.maxY - m.minY);
        float torsoRatio = (m.chinY - m.groinY) / height;
        boolean humanLike = torsoRatio >= 0.26F && torsoRatio <= 0.45F && height >= 20F && height <= 44F;

        return new AnalysisResult(
            true,
            humanLike,
            humanLike ? UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_SUCCESS_HUMAN : UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_SUCCESS_HUMANOID,
            null
        );
    }

    /**
     * Generates a Mixamo-style skeleton matching the placed markers and LOD,
     * binding all existing cubes to their nearest bone while preserving cube coordinates and UVs.
     */
    public static void applyMixamoRig(Model model, ModelConfig config, MixamoMarkers m, SkeletonLOD lod)
    {
        if (model == null || m == null)
        {
            return;
        }

        List<ModelCube> allCubes = collectAllCubes(model);
        float torsoHeight = Math.max(4F, m.chinY - m.groinY);
        float shoulderY = m.groinY + torsoHeight * 0.84F;
        float armLenL = Math.max(2F, Math.abs(m.wristLX - m.elbowLX));
        float armLenR = Math.max(2F, Math.abs(m.wristRX - m.elbowRX));
        float shoulderLX = m.groinX + Math.max(2F, Math.abs(m.elbowLX - m.groinX) * 0.55F);
        float shoulderRX = m.groinX - Math.max(2F, Math.abs(m.elbowRX - m.groinX) * 0.55F);

        model.topGroups.clear();

        ModelGroup anchor = group("anchor", m.groinX, m.minY, m.bodyZ);
        ModelGroup body = group("body", m.groinX, m.groinY, m.bodyZ);
        ModelGroup head = group("head", m.chinX, m.chinY, m.bodyZ);

        ModelGroup rightArm = group("right_arm", shoulderRX, shoulderY, m.bodyZ);
        ModelGroup leftArm = group("left_arm", shoulderLX, shoulderY, m.bodyZ);
        ModelGroup rightForearm = null;
        ModelGroup leftForearm = null;
        ModelGroup rightHand = null;
        ModelGroup leftHand = null;

        ModelGroup rightLeg = group("right_leg", m.kneeRX, m.groinY, m.bodyZ);
        ModelGroup leftLeg = group("left_leg", m.kneeLX, m.groinY, m.bodyZ);
        ModelGroup rightShin = null;
        ModelGroup leftShin = null;
        ModelGroup rightFoot = null;
        ModelGroup leftFoot = null;

        body.children.add(head);
        body.children.add(rightArm);
        body.children.add(leftArm);

        if (lod != SkeletonLOD.BASIC)
        {
            rightForearm = group("right_forearm", m.elbowRX, m.elbowRY, m.bodyZ);
            leftForearm = group("left_forearm", m.elbowLX, m.elbowLY, m.bodyZ);
            rightHand = group("right_hand", m.wristRX, m.wristRY, m.bodyZ);
            leftHand = group("left_hand", m.wristLX, m.wristLY, m.bodyZ);

            rightArm.children.add(rightForearm);
            rightForearm.children.add(rightHand);
            leftArm.children.add(leftForearm);
            leftForearm.children.add(leftHand);

            if (lod == SkeletonLOD.STANDARD)
            {
                addFingers(rightHand, m.wristRX, m.wristRY, m.bodyZ, -1F, armLenR * 0.25F, new String[] {"thumb", "index", "middle", "ring", "pinky"});
                addFingers(leftHand, m.wristLX, m.wristLY, m.bodyZ, 1F, armLenL * 0.25F, new String[] {"thumb", "index", "middle", "ring", "pinky"});
            }
            else if (lod == SkeletonLOD.THREE_FINGER)
            {
                addFingers(rightHand, m.wristRX, m.wristRY, m.bodyZ, -1F, armLenR * 0.25F, new String[] {"thumb", "index", "pinky"});
                addFingers(leftHand, m.wristLX, m.wristLY, m.bodyZ, 1F, armLenL * 0.25F, new String[] {"thumb", "index", "pinky"});
            }

            rightShin = group("right_shin", m.kneeRX, m.kneeRY, m.bodyZ);
            leftShin = group("left_shin", m.kneeLX, m.kneeLY, m.bodyZ);
            rightFoot = group("right_foot", m.kneeRX, m.minY + 1F, m.bodyZ - 1F);
            leftFoot = group("left_foot", m.kneeLX, m.minY + 1F, m.bodyZ - 1F);

            rightLeg.children.add(rightShin);
            rightShin.children.add(rightFoot);
            leftLeg.children.add(leftShin);
            leftShin.children.add(leftFoot);
        }

        anchor.children.add(body);
        anchor.children.add(rightLeg);
        anchor.children.add(leftLeg);
        model.topGroups.add(anchor);

        /* Bind all existing cubes to the most anatomically matching bone */
        float innerTorsoL = Math.max(shoulderLX - 0.5F, m.groinX + 2.5F);
        float innerTorsoR = Math.min(shoulderRX + 0.5F, m.groinX - 2.5F);

        for (ModelCube cube : allCubes)
        {
            Vector3f center = new Vector3f(
                cube.origin.x + cube.size.x * 0.5F,
                cube.origin.y + cube.size.y * 0.5F,
                cube.origin.z + cube.size.z * 0.5F
            );

            if (center.y >= m.chinY - 1.25F)
            {
                head.cubes.add(cube);
            }
            else if (center.y < m.groinY)
            {
                if (center.x >= m.groinX)
                {
                    if (leftShin != null && center.y < m.kneeLY)
                    {
                        leftShin.cubes.add(cube);
                    }
                    else
                    {
                        leftLeg.cubes.add(cube);
                    }
                }
                else
                {
                    if (rightShin != null && center.y < m.kneeRY)
                    {
                        rightShin.cubes.add(cube);
                    }
                    else
                    {
                        rightLeg.cubes.add(cube);
                    }
                }
            }
            else if (center.x >= innerTorsoL)
            {
                if (leftForearm != null && Math.abs(center.x - m.wristLX) < Math.abs(center.x - shoulderLX))
                {
                    leftForearm.cubes.add(cube);
                }
                else
                {
                    leftArm.cubes.add(cube);
                }
            }
            else if (center.x <= innerTorsoR)
            {
                if (rightForearm != null && Math.abs(center.x - m.wristRX) < Math.abs(center.x - shoulderRX))
                {
                    rightForearm.cubes.add(cube);
                }
                else
                {
                    rightArm.cubes.add(cube);
                }
            }
            else
            {
                body.cubes.add(cube);
            }
        }

        model.initialize();

        if (config != null)
        {
            Map<String, String> proc = new LinkedHashMap<>();
            Map<String, String> flipped = new LinkedHashMap<>();

            config.anchor.set("anchor");
            config.poseGroup.set("humanoid");
            config.procedural.set(true);
            config.lookAt.head.set("head");
            config.lookAt.pitch.set(true);
            config.lookAt.headLimit.set(45F);

            proc.put(ProceduralBone.HEAD.id, "head");
            proc.put(ProceduralBone.TORSO.id, "body");
            proc.put(ProceduralBone.RIGHT_ARM.id, "right_arm");
            proc.put(ProceduralBone.LEFT_ARM.id, "left_arm");
            proc.put(ProceduralBone.RIGHT_LEG.id, "right_leg");
            proc.put(ProceduralBone.LEFT_LEG.id, "left_leg");
            proc.put(ProceduralBone.ANCHOR.id, "anchor");

            flipped.put("right_arm", "left_arm");
            flipped.put("left_arm", "right_arm");
            flipped.put("right_leg", "left_leg");
            flipped.put("left_leg", "right_leg");

            if (lod != SkeletonLOD.BASIC)
            {
                flipped.put("right_forearm", "left_forearm");
                flipped.put("left_forearm", "right_forearm");
                flipped.put("right_hand", "left_hand");
                flipped.put("left_hand", "right_hand");
                flipped.put("right_shin", "left_shin");
                flipped.put("left_shin", "right_shin");
                flipped.put("right_foot", "left_foot");
                flipped.put("left_foot", "right_foot");
            }

            config.proceduralBones.set(proc);
            config.flippedParts.set(flipped);
            config.rebuild();
        }
    }

    private static void addFingers(ModelGroup hand, float wx, float wy, float wz, float dirX, float len, String[] names)
    {
        float stepZ = 0.4F;
        float startZ = wz - (names.length - 1) * stepZ * 0.5F;
        String prefix = dirX < 0F ? "right_" : "left_";

        for (int i = 0; i < names.length; i++)
        {
            hand.children.add(group(prefix + names[i], wx + dirX * Math.max(0.5F, len), wy, startZ + i * stepZ));
        }
    }
}

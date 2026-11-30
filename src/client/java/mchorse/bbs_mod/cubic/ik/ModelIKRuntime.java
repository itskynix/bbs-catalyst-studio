package mchorse.bbs_mod.cubic.ik;

import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.RigBone;
import mchorse.bbs_mod.cubic.render.CubicRenderer;
import mchorse.bbs_mod.cubic.render.ModelPivotFrames;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.FormBone;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ModelIKRuntime
{
    private ModelIKRuntime()
    {
    }

    public static void apply(ModelInstance instance, Map<String, Vector3f> controllerTargets, Map<String, Vector3f> poleTargets)
    {
        apply(instance, controllerTargets, poleTargets, null);
    }

    public static void apply(ModelInstance instance, Map<String, Vector3f> controllerTargets, Map<String, Vector3f> poleTargets, GroundDetector.Context ground)
    {
        if (instance == null || instance.model == null || !(instance.form instanceof ModelForm form))
        {
            return;
        }

        IModel model = instance.model;
        ModelIKCache.Compiled compiled = ModelIKCache.compile(model, form);

        if (compiled == null)
        {
            return;
        }

        List<ModelIKCache.CompiledChain> chains = compiled.chains();

        if (chains == null || chains.isEmpty())
        {
            return;
        }

        Map<String, IKControl> controls = new HashMap<>();

        for (ModelIKCache.CompiledChain chain : chains)
        {
            FormBone bone = form.bones.getBone(chain.tip());

            controls.put(chain.tip(), bone == null ? IKControl.DEFAULT : bone.ik.get());
        }

        String head = BoneIKIO.isFkOnly("head") ? headToIsolate(model, chains) : null;
        String neck = head == null ? null : model.getParentGroupKey(head);
        Map<String, CubicRenderer.PivotFrame> before = null;

        if (neck != null)
        {
            before = new HashMap<>();
            ModelPivotFrames.collect(model, Set.of(neck), before, null);
        }

        ModelIKApplier.apply(model, chains, compiled.bones(), controllerTargets, poleTargets, form.ikTargetWeights, form.poleTargetWeights, controls, ground);

        if (before != null)
        {
            isolateHead(model, head, neck, before);
        }
    }

    private static String headToIsolate(IModel model, List<ModelIKCache.CompiledChain> chains)
    {
        if (model.getBone("head") == null)
        {
            return null;
        }

        String parent = model.getParentGroupKey("head");

        if (parent == null || parent.isEmpty() || parent.equals("head"))
        {
            return null;
        }

        for (ModelIKCache.CompiledChain chain : chains)
        {
            if (chain.chainRootToEffector().contains("head"))
            {
                return null;
            }
        }

        return "head";
    }

    private static void isolateHead(IModel model, String head, String neck, Map<String, CubicRenderer.PivotFrame> before)
    {
        Map<String, CubicRenderer.PivotFrame> after = new HashMap<>();

        ModelPivotFrames.collect(model, Set.of(neck), after, null);

        CubicRenderer.PivotFrame was = before.get(neck);
        CubicRenderer.PivotFrame now = after.get(neck);
        RigBone bone = model.getBone(head);

        if (was == null || now == null || bone == null || was.worldRotation() == null || now.worldRotation() == null)
        {
            return;
        }

        Quaternionf turn = new Quaternionf(now.worldRotation()).conjugate().mul(was.worldRotation());

        if (Math.abs(turn.w) > 1F - 1.0e-7f)
        {
            return;
        }

        bone.setOrient(turn.mul(bone.evaluatedRotation()));
    }

    public static boolean isCyclicTarget(IModel model, String tip, int chainLength, String target)
    {
        if (model == null || tip == null || tip.isEmpty() || target == null || target.isEmpty())
        {
            return false;
        }

        return ModelIKCache.chainIdsFor(model, tip, chainLength).contains(target);
    }

    public static boolean isClassicShape(IModel model, String tip, int chainLength, boolean tipRotation)
    {
        if (model == null || tip == null || tip.isEmpty())
        {
            return false;
        }

        List<String> ids = ModelIKCache.chainIdsFor(model, tip, chainLength);
        int size = ids.size();

        if (tipRotation && ModelIKApplier.autoTailId(model, ids) != null)
        {
            size--;
        }

        return size == 3;
    }

    public static List<String> chainBones(IModel model, String tip, int chainLength)
    {
        if (model == null || tip == null || tip.isEmpty())
        {
            return Collections.emptyList();
        }

        return ModelIKCache.chainIdsFor(model, tip, chainLength);
    }

    public static void logGesture(boolean active)
    {
        ModelIKApplier.setLogging(active);
    }

    public static boolean isRotationConstrained(IModel model, ModelForm form, String bone)
    {
        if (model == null || form == null || bone == null || bone.isEmpty())
        {
            return false;
        }

        ModelIKCache.Compiled compiled = ModelIKCache.compile(model, form);

        if (compiled == null || compiled.chains() == null)
        {
            return false;
        }

        for (ModelIKCache.CompiledChain chain : compiled.chains())
        {
            if (chain == null || chain.chainRootToEffector() == null)
            {
                continue;
            }

            FormBone tipBone = form.bones.getBone(chain.tip());
            IKControl control = tipBone == null ? IKControl.DEFAULT : tipBone.ik.get();

            if (!control.enabled || control.weight <= 0F)
            {
                continue;
            }

            if (!chain.chainRootToEffector().contains(bone))
            {
                continue;
            }

            if (!bone.equals(chain.tip()) || chain.tipRotation())
            {
                return true;
            }
        }

        return false;
    }

    public static Map<String, List<String>> getChains(IModel model, ModelForm form)
    {
        ModelIKCache.Compiled compiled = ModelIKCache.compile(model, form);

        if (compiled == null || compiled.chains() == null || compiled.chains().isEmpty())
        {
            return Collections.emptyMap();
        }

        Map<String, List<String>> chains = new LinkedHashMap<>();

        for (ModelIKCache.CompiledChain chain : compiled.chains())
        {
            chains.put(chain.tip(), List.copyOf(chain.chainRootToEffector()));
        }

        return chains;
    }

    public static List<String> getControllers(ModelInstance instance)
    {
        return targetsOf(instance, false);
    }

    public static List<String> getPoleControllers(ModelInstance instance)
    {
        return targetsOf(instance, true);
    }

    private static List<String> targetsOf(ModelInstance instance, boolean pole)
    {
        if (instance == null || instance.model == null || !(instance.form instanceof ModelForm form))
        {
            return Collections.emptyList();
        }

        ModelIKCache.Compiled compiled = ModelIKCache.compile(instance.model, form);

        if (compiled == null || compiled.chains() == null || compiled.chains().isEmpty())
        {
            return Collections.emptyList();
        }

        Set<String> unique = new LinkedHashSet<>();

        for (ModelIKCache.CompiledChain chain : compiled.chains())
        {
            String target = pole ? chain.poleTarget() : chain.target();

            if (target != null && !target.isEmpty())
            {
                unique.add(target);
            }
        }

        return unique.isEmpty() ? Collections.emptyList() : new ArrayList<>(unique);
    }
}

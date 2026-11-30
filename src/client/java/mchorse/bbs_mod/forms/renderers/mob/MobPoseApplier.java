package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.settings.values.core.ValuePose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.ModelPart;
import org.joml.Vector3f;

import java.util.Map;
import java.util.List;

public class MobPoseApplier
{
    private static class SavedTransform extends Transform
    {
        public boolean hidden;
    }

    public static Pose merge(Pose pose, Pose overlay)
    {
        return merge(pose, overlay, List.of());
    }

    public static Pose merge(Pose pose, Pose overlay, List<ValuePose> additional)
    {
        Pose merged = pose.copy();
        applyOverlay(merged, overlay);
        for (ValuePose value : additional) applyOverlay(merged, value.get());
        return merged;
    }

    private static void applyOverlay(Pose merged, Pose overlay)
    {
        if (overlay == null)
        {
            return;
        }

        for (Map.Entry<String, PoseTransform> entry : overlay.transforms.entrySet())
        {
            PoseTransform poseTransform = merged.getOrCreate(entry.getKey());
            PoseTransform value = entry.getValue();
            poseTransform.visible &= value.visible;

            if (value.fix != 0)
            {
                poseTransform.translate.lerp(value.translate, value.fix);
                poseTransform.scale.lerp(value.scale, value.fix);
                poseTransform.lerpRotation(value, value.fix);
            }
            else
            {
                poseTransform.translate.add(value.translate);
                poseTransform.scale.add(value.scale).sub(1, 1, 1);
                poseTransform.addRotation(value);
            }
        }
    }

    public static void apply(MobRig rig, Pose pose, Map<ModelPart, Transform> saved)
    {
        if (rig == null || pose == null)
        {
            return;
        }

        for (ModelPart part : rig.ordered())
        {
            PoseTransform poseTransform = rig.resolve(pose, rig.name(part));

            if (poseTransform == null)
            {
                continue;
            }

            SavedTransform transform = new SavedTransform();

            transform.hidden = part.hidden;
            part.hidden |= !poseTransform.visible;

            transform.translate.set(part.pivotX, part.pivotY, part.pivotZ);
            transform.rotate.set(part.pitch, part.yaw, part.roll);
            transform.scale.set(part.xScale, part.yScale, part.zScale);

            Vector3f rotation = poseTransform.getEulerRotation(new Vector3f());

            part.pivotX += poseTransform.translate.x;
            part.pivotY += poseTransform.translate.y;
            part.pivotZ += poseTransform.translate.z;
            part.pitch += rotation.x;
            part.yaw += rotation.y;
            part.roll += rotation.z;
            part.xScale += poseTransform.scale.x - 1F;
            part.yScale += poseTransform.scale.y - 1F;
            part.zScale += poseTransform.scale.z - 1F;

            saved.putIfAbsent(part, transform);
        }
    }

    public static void restore(Map<ModelPart, Transform> saved)
    {
        for (Map.Entry<ModelPart, Transform> entry : saved.entrySet())
        {
            ModelPart part = entry.getKey();
            Transform transform = entry.getValue();

            if (transform instanceof SavedTransform original)
            {
                part.hidden = original.hidden;
            }

            part.pivotX = transform.translate.x;
            part.pivotY = transform.translate.y;
            part.pivotZ = transform.translate.z;
            part.pitch = transform.rotate.x;
            part.yaw = transform.rotate.y;
            part.roll = transform.rotate.z;
            part.xScale = transform.scale.x;
            part.yScale = transform.scale.y;
            part.zScale = transform.scale.z;
        }

        saved.clear();
    }
}

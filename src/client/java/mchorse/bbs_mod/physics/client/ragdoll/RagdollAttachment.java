package mchorse.bbs_mod.physics.client.ragdoll;

import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.physics.client.collision.CollisionCollector;
import mchorse.bbs_mod.physics.client.collision.CollisionShapes;
import mchorse.bbs_mod.physics.collision.CollisionKind;
import mchorse.bbs_mod.physics.ragdoll.FormRagdoll;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class RagdollAttachment
{
    private RagdollAttachment()
    {}

    public static Map<String, String> resolve(FormRagdoll config, List<CollisionCollector.Piece> pieces, Model model, MatrixCache matrices, Matrix4f actorWorld)
    {
        Map<String, CollisionCollector.Piece> byBone = new LinkedHashMap<>();

        for (CollisionCollector.Piece piece : pieces)
        {
            byBone.put(piece.label(), piece);
        }

        Map<String, String> parents = new HashMap<>();
        List<String> loose = new ArrayList<>();

        for (String bone : byBone.keySet())
        {
            String attachTo = config.get(bone).attachTo();
            String chosen = attachTo.isEmpty() || attachTo.equals(bone) || !byBone.containsKey(attachTo) ? null : attachTo;

            if (chosen == null)
            {
                chosen = nearestMarkedAncestor(model == null ? null : model.getGroup(bone), byBone);
            }

            if (chosen != null)
            {
                parents.put(bone, chosen);
            }
            else
            {
                loose.add(bone);
            }
        }

        breakCycles(parents, byBone);

        if (loose.isEmpty())
        {
            return parents;
        }

        List<String> attached = new ArrayList<>(byBone.keySet());

        attached.removeAll(loose);

        if (attached.isEmpty())
        {
            String trunk = null;
            float best = -1F;

            for (String bone : loose)
            {
                float volume = shapesVolume(byBone.get(bone));

                if (volume > best)
                {
                    best = volume;
                    trunk = bone;
                }
            }

            loose.remove(trunk);
            attached.add(trunk);
        }

        while (!loose.isEmpty())
        {
            String bestBone = null;
            String bestTarget = null;
            float bestDistance = Float.MAX_VALUE;

            for (String bone : loose)
            {
                Vector3f pivot = pivotWorld(byBone.get(bone), matrices, actorWorld);

                if (pivot == null)
                {
                    continue;
                }

                for (String target : attached)
                {
                    float distance = distanceToShapes(pivot, byBone.get(target), matrices, actorWorld);

                    if (distance < bestDistance)
                    {
                        bestDistance = distance;
                        bestBone = bone;
                        bestTarget = target;
                    }
                }
            }

            if (bestBone == null)
            {
                break;
            }

            parents.put(bestBone, bestTarget);
            loose.remove(bestBone);
            attached.add(bestBone);
        }

        return parents;
    }

    private static void breakCycles(Map<String, String> parents, Map<String, CollisionCollector.Piece> byBone)
    {
        Set<String> settled = new HashSet<>();

        for (String start : byBone.keySet())
        {
            if (settled.contains(start))
            {
                continue;
            }

            Set<String> path = new LinkedHashSet<>();
            String at = start;

            while (at != null && !settled.contains(at) && path.add(at))
            {
                at = parents.get(at);
            }

            if (at != null && !settled.contains(at))
            {
                String trunk = null;
                float best = -1F;
                boolean inRing = false;

                for (String bone : path)
                {
                    inRing |= bone.equals(at);

                    if (!inRing)
                    {
                        continue;
                    }

                    float volume = shapesVolume(byBone.get(bone));

                    if (volume > best)
                    {
                        best = volume;
                        trunk = bone;
                    }
                }

                parents.remove(trunk);
            }

            settled.addAll(path);
        }
    }

    private static String nearestMarkedAncestor(ModelGroup group, Map<String, CollisionCollector.Piece> byBone)
    {
        ModelGroup parent = group == null ? null : group.parent;

        while (parent != null)
        {
            if (byBone.containsKey(parent.id))
            {
                return parent.id;
            }

            parent = parent.parent;
        }

        return null;
    }

    private static float shapesVolume(CollisionCollector.Piece piece)
    {
        if (piece == null)
        {
            return 0F;
        }

        float volume = 0F;

        for (CollisionShapes.SubShape sub : piece.shapes())
        {
            volume += 8F * sub.half().x * sub.half().y * sub.half().z;
        }

        return volume;
    }

    public static Vector3f pivotWorld(CollisionCollector.Piece piece, MatrixCache matrices, Matrix4f actorWorld)
    {
        MatrixCacheEntry entry = piece == null || matrices == null ? null : matrices.get(piece.path());

        if (entry == null || entry.matrix() == null)
        {
            return null;
        }

        return new Matrix4f(actorWorld).mul(entry.matrix()).getTranslation(new Vector3f());
    }

    private static float distanceToShapes(Vector3f point, CollisionCollector.Piece piece, MatrixCache matrices, Matrix4f actorWorld)
    {
        if (piece == null || piece.shapes().isEmpty() || matrices == null)
        {
            return Float.MAX_VALUE;
        }

        MatrixCacheEntry entry = matrices.get(piece.path());

        if (entry == null || entry.matrix() == null)
        {
            return Float.MAX_VALUE;
        }

        Vector3f local = new Matrix4f(actorWorld).mul(entry.matrix()).invert().transformPosition(new Vector3f(point));
        float best = Float.MAX_VALUE;

        for (CollisionShapes.SubShape sub : piece.shapes())
        {
            Vector3f p = new Vector3f(local).sub(sub.offset());

            new Quaternionf(sub.rotation()).conjugate().transform(p);

            float distance;

            if (sub.kind() == CollisionKind.SPHERE)
            {
                distance = Math.max(0F, p.length() - sub.half().x);
            }
            else
            {
                float dx = Math.max(0F, Math.abs(p.x) - sub.half().x);
                float dy = Math.max(0F, Math.abs(p.y) - sub.half().y);
                float dz = Math.max(0F, Math.abs(p.z) - sub.half().z);

                distance = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            }

            best = Math.min(best, distance);
        }

        return best;
    }
}

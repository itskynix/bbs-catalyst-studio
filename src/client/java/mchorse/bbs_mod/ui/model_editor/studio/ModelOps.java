package mchorse.bbs_mod.ui.model_editor.studio;

import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelUV;
import mchorse.bbs_mod.ui.model_editor.ModelNode;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure model mutation helpers for creating, duplicating, mirroring, reparenting,
 * centering pivots, and deleting bones or cubes.
 */
public final class ModelOps
{
    public static final float DEFAULT_CUBE_SIDE = 4F;
    private static final float EPSILON = 1E-4F;

    private ModelOps()
    {}

    public static String uniqueGroupName(Model model, String base, Set<String> extraTaken)
    {
        String clean = base == null || base.trim().isEmpty() ? "bone" : base.trim();
        String name = clean;

        for (int i = 2; model.getGroup(name) != null || (extraTaken != null && extraTaken.contains(name)); i++)
        {
            name = clean + "_" + i;
        }

        if (extraTaken != null)
        {
            extraTaken.add(name);
        }

        return name;
    }

    public static ModelGroup addGroup(Model model, ModelGroup parent, String baseName)
    {
        if (model == null)
        {
            return null;
        }

        String name = uniqueGroupName(model, baseName, null);
        ModelGroup group = new ModelGroup(name);

        if (parent != null)
        {
            group.initial.translate.set(parent.initial.translate);
            group.current.translate.set(parent.initial.translate);
            parent.children.add(group);
        }
        else
        {
            model.topGroups.add(group);
        }

        model.initialize();

        return group;
    }

    public static int addCube(Model model, ModelGroup targetGroup, int insertIndex)
    {
        if (model == null || targetGroup == null)
        {
            return -1;
        }

        ModelCube cube = new ModelCube();
        float half = DEFAULT_CUBE_SIDE / 2F;

        cube.size.set(DEFAULT_CUBE_SIDE, DEFAULT_CUBE_SIDE, DEFAULT_CUBE_SIDE);
        cube.pivot.set(targetGroup.initial.translate);
        cube.origin.set(cube.pivot).sub(half, half, half);
        cube.setupBoxUV(new Vector2f(0F, 0F), false);
        cube.generateQuads(model.textureWidth, model.textureHeight);

        int at = insertIndex >= 0 && insertIndex <= targetGroup.cubes.size() ? insertIndex : targetGroup.cubes.size();

        targetGroup.cubes.add(at, cube);

        return at;
    }

    public static ModelCube copyCube(Model model, ModelCube source)
    {
        ModelCube copy = new ModelCube();

        copy.fromData(source.toData());
        copy.generateQuads(model.textureWidth, model.textureHeight);

        return copy;
    }

    public static ModelGroup copyGroup(Model model, ModelGroup source, Set<String> taken)
    {
        ModelGroup copy = new ModelGroup(uniqueGroupName(model, source.id, taken));

        copy.fromData(source.toData());
        copy.generateQuads(model.textureWidth, model.textureHeight);

        for (ModelGroup child : source.children)
        {
            copy.children.add(copyGroup(model, child, taken));
        }

        return copy;
    }

    public static List<ModelNode> duplicateNodes(Model model, List<ModelNode> nodes)
    {
        List<ModelNode> picked = new ArrayList<>();

        if (model == null || nodes.isEmpty())
        {
            return picked;
        }

        Set<String> taken = new HashSet<>();
        List<ModelGroup> groups = new ArrayList<>();
        List<ModelGroup> groupCopies = new ArrayList<>();
        List<ModelNode> cubes = new ArrayList<>();
        List<ModelCube> cubeCopies = new ArrayList<>();

        for (ModelNode node : outermostNodes(model, nodes))
        {
            ModelGroup group = model.getGroup(node.group());

            if (group == null)
            {
                continue;
            }

            if (node.isGroup())
            {
                groups.add(group);
                groupCopies.add(copyGroup(model, group, taken));
            }
            else if (node.cube() >= 0 && node.cube() < group.cubes.size())
            {
                cubes.add(node);
                cubeCopies.add(copyCube(model, group.cubes.get(node.cube())));
            }
        }

        for (int i = 0; i < groups.size(); i++)
        {
            ModelGroup group = groups.get(i);
            List<ModelGroup> siblings = siblingsOf(model, group);

            siblings.add(siblings.indexOf(group) + 1, groupCopies.get(i));
        }

        for (int i = cubes.size() - 1; i >= 0; i--)
        {
            ModelNode node = cubes.get(i);
            ModelGroup group = model.getGroup(node.group());

            if (group != null)
            {
                group.cubes.add(Math.min(node.cube() + 1, group.cubes.size()), cubeCopies.get(i));
            }
        }

        model.initialize();

        for (ModelGroup copy : groupCopies)
        {
            picked.add(ModelNode.group(copy.id));
        }

        for (int i = 0; i < cubes.size(); i++)
        {
            ModelGroup group = model.getGroup(cubes.get(i).group());

            if (group != null)
            {
                int index = group.cubes.indexOf(cubeCopies.get(i));

                if (index >= 0)
                {
                    picked.add(ModelNode.cube(group.id, index));
                }
            }
        }

        return picked;
    }

    public static boolean mirrorNodeX(Model model, ModelNode node)
    {
        if (model == null || node == null)
        {
            return false;
        }

        ModelGroup group = model.getGroup(node.group());

        if (group == null)
        {
            return false;
        }

        if (node.isCube())
        {
            if (node.cube() < 0 || node.cube() >= group.cubes.size())
            {
                return false;
            }

            mirrorCubeX(model, group.cubes.get(node.cube()));

            return true;
        }

        mirrorGroupTreeX(model, group);

        return true;
    }

    private static void mirrorGroupTreeX(Model model, ModelGroup group)
    {
        group.initial.translate.x = -group.initial.translate.x;
        group.initial.rotate.y = -group.initial.rotate.y;
        group.initial.rotate.z = -group.initial.rotate.z;
        group.current.copy(group.initial);

        for (ModelCube cube : group.cubes)
        {
            mirrorCubeX(model, cube);
        }

        for (ModelGroup child : group.children)
        {
            mirrorGroupTreeX(model, child);
        }
    }

    private static void mirrorCubeX(Model model, ModelCube cube)
    {
        cube.origin.x = -(cube.origin.x + cube.size.x);
        cube.pivot.x = -cube.pivot.x;
        cube.rotate.y = -cube.rotate.y;
        cube.rotate.z = -cube.rotate.z;

        ModelUV oldLeft = cube.left;
        ModelUV oldRight = cube.right;

        cube.left = oldRight;
        cube.right = oldLeft;

        if (cube.front != null)
        {
            cube.front.flipX();
        }

        if (cube.back != null)
        {
            cube.back.flipX();
        }

        if (cube.top != null)
        {
            cube.top.flipX();
        }

        if (cube.bottom != null)
        {
            cube.bottom.flipX();
        }

        if (cube.left != null)
        {
            cube.left.flipX();
        }

        if (cube.right != null)
        {
            cube.right.flipX();
        }

        cube.generateQuads(model.textureWidth, model.textureHeight);
    }

    public static void deleteNodes(Model model, List<ModelNode> nodes)
    {
        if (model == null || nodes.isEmpty())
        {
            return;
        }

        List<ModelNode> outer = outermostNodes(model, nodes);
        List<ModelGroup> groups = new ArrayList<>();
        List<ModelGroup> cubeOwners = new ArrayList<>();
        List<ModelCube> cubes = new ArrayList<>();

        for (ModelNode node : outer)
        {
            ModelGroup group = model.getGroup(node.group());

            if (group == null)
            {
                continue;
            }

            if (node.isGroup())
            {
                groups.add(group);
            }
            else if (node.cube() >= 0 && node.cube() < group.cubes.size())
            {
                cubeOwners.add(group);
                cubes.add(group.cubes.get(node.cube()));
            }
        }

        for (ModelGroup group : groups)
        {
            siblingsOf(model, group).remove(group);
        }

        for (int i = 0; i < cubes.size(); i++)
        {
            cubeOwners.get(i).cubes.remove(cubes.get(i));
        }

        model.initialize();
    }

    public static ModelNode reparentNode(Model model, ModelNode dragged, String targetGroupId, int insertIndex)
    {
        if (model == null || dragged == null)
        {
            return null;
        }

        ModelGroup target = targetGroupId == null ? null : model.getGroup(targetGroupId);

        if (dragged.isGroup())
        {
            ModelGroup group = model.getGroup(dragged.group());

            if (group == null || group == target || (target != null && isDescendant(target, group)))
            {
                return null;
            }

            siblingsOf(model, group).remove(group);

            List<ModelGroup> dest = target == null ? model.topGroups : target.children;
            int at = insertIndex >= 0 && insertIndex <= dest.size() ? insertIndex : dest.size();

            dest.add(at, group);
            model.initialize();

            return ModelNode.group(group.id);
        }

        ModelGroup from = model.getGroup(dragged.group());

        if (from == null || target == null || dragged.cube() < 0 || dragged.cube() >= from.cubes.size())
        {
            return null;
        }

        ModelCube cube = from.cubes.get(dragged.cube());

        from.cubes.remove(dragged.cube());

        int adjusted = insertIndex;

        if (adjusted >= 0 && from == target && dragged.cube() < adjusted)
        {
            adjusted -= 1;
        }

        int at = adjusted < 0 ? target.cubes.size() : Math.max(0, Math.min(adjusted, target.cubes.size()));

        target.cubes.add(at, cube);
        model.initialize();

        return ModelNode.cube(target.id, target.cubes.indexOf(cube));
    }

    public static boolean centerGroupPivot(ModelGroup group)
    {
        if (group == null)
        {
            return false;
        }

        Vector3f min = new Vector3f();
        Vector3f max = new Vector3f();

        if (!group.getGeometryBounds(min, max))
        {
            return false;
        }

        Vector3f center = min.add(max).mul(0.5F);

        if (group.initial.translate.equals(center, EPSILON))
        {
            return false;
        }

        group.initial.translate.set(center);
        group.current.translate.set(center);

        return true;
    }

    public static boolean centerCubePivot(ModelCube cube)
    {
        if (cube == null)
        {
            return false;
        }

        Vector3f center = new Vector3f(cube.size).mul(0.5F).add(cube.origin);

        if (cube.pivot.equals(center, EPSILON))
        {
            return false;
        }

        cube.pivot.set(center);

        return true;
    }

    public static List<ModelNode> outermostNodes(Model model, List<ModelNode> selection)
    {
        Set<String> picked = new HashSet<>();

        for (ModelNode node : selection)
        {
            if (node.isGroup())
            {
                picked.add(node.group());
            }
        }

        List<ModelNode> outer = new ArrayList<>();

        for (ModelNode node : selection)
        {
            ModelGroup group = model.getGroup(node.group());

            if (group == null)
            {
                continue;
            }

            boolean carried = false;

            for (ModelGroup above = node.isGroup() ? group.parent : group; above != null && !carried; above = above.parent)
            {
                carried = picked.contains(above.id);
            }

            if (!carried)
            {
                outer.add(node);
            }
        }

        return outer;
    }

    public static boolean isDescendant(ModelGroup node, ModelGroup potentialAncestor)
    {
        for (ModelGroup current = node; current != null; current = current.parent)
        {
            if (current == potentialAncestor)
            {
                return true;
            }
        }

        return false;
    }

    public static List<ModelGroup> siblingsOf(Model model, ModelGroup group)
    {
        return group.parent == null ? model.topGroups : group.parent.children;
    }
}

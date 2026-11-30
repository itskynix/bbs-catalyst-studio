package mchorse.bbs_mod.cubic.jem;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelUV;
import mchorse.bbs_mod.math.molang.MolangParser;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public class JemModelParser
{
    public interface JpmResolver extends Function<String, JsonObject>
    {}

    public record Result(Model model, CemAnimation animation, Collection<String> warnings)
    {}

    public static Result parse(JsonObject jem, JpmResolver resolver, MolangParser parser)
    {
        return parse(jem, resolver, parser, CemHierarchy.NONE);
    }

    public static Result parse(JsonObject jem, JpmResolver resolver, MolangParser parser, CemHierarchy hierarchy)
    {
        Parse parse = new Parse(new Model(parser), new CemAnimation());
        Model model = parse.model;

        model.textureWidth = 64;
        model.textureHeight = 64;

        if (jem.has("textureSize"))
        {
            JsonArray size = jem.getAsJsonArray("textureSize");

            model.textureWidth = size.get(0).getAsInt();
            model.textureHeight = size.get(1).getAsInt();
        }

        if (!jem.has("models"))
        {
            return parse.result();
        }

        Map<String, GroupInfo> infos = new LinkedHashMap<>();

        for (JsonElement element : jem.getAsJsonArray("models"))
        {
            if (!element.isJsonObject())
            {
                continue;
            }

            JsonObject entry = resolveEntry(element.getAsJsonObject(), resolver, parse);
            String id = getString(entry, "id", getString(entry, "part", null));

            if (id == null)
            {
                continue;
            }

            infos.computeIfAbsent(id, GroupInfo::new).defs.add(entry);
            collectAnimations(entry, parse.animation);
        }

        parse.ids.addAll(infos.keySet());

        for (GroupInfo info : infos.values())
        {
            JsonObject primary = info.defs.get(0);
            Vector3f pivot = translate(primary).negate();

            setupBone(info.group, primary, pivot);
            parse.animation.markPart(info.group);

            for (JsonObject def : info.defs)
            {
                readContent(parse, info.group, def, ZERO, pivot, 0);
            }

            checkAttach(parse, info);
            model.topGroups.add(info.group);

            if (!hasGeometry(info.group))
            {
                parse.shells.add(info.group);
                parse.animation.markShell(info.group);
            }
        }

        applyHierarchy(parse, hierarchy);

        model.initialize();
        parse.animation.setup(model);

        return parse.result();
    }

    public static Collection<String> graft(Result base, Result layer, String material)
    {
        Set<String> warnings = new LinkedHashSet<>();
        Model model = base.model();

        for (ModelGroup root : layer.model().topGroups)
        {
            graft(model, null, root, material, layer.animation(), warnings);
        }

        model.initialize();

        return warnings;
    }

    private static void graft(Model model, ModelGroup parent, ModelGroup source, String material, CemAnimation program, Set<String> warnings)
    {
        ModelGroup target = model.getGroup(source.id);

        if (target == null)
        {
            target = new ModelGroup(source.id);
            target.initial.copy(source.initial);
            target.current.copy(source.initial);

            (parent == null ? model.topGroups : parent.children).add(target);

            if (program.mentions(source.id))
            {
                warnings.add("bone \"" + source.id + "\" is the layer's alone - its animation is left out");
            }
        }

        for (ModelCube cube : source.cubes)
        {
            cube.material = material;
            target.cubes.add(cube);
        }

        for (ModelGroup child : source.children)
        {
            graft(model, target, child, material, program, warnings);
        }
    }

    private static void applyHierarchy(Parse parse, CemHierarchy hierarchy)
    {
        if (hierarchy == null || hierarchy.isEmpty())
        {
            return;
        }

        Map<String, ModelGroup> byId = new LinkedHashMap<>();

        for (ModelGroup group : parse.model.topGroups)
        {
            byId.put(group.id, group);
        }

        for (Map.Entry<String, String> entry : hierarchy.parents.entrySet())
        {
            ModelGroup child = byId.get(entry.getKey());
            ModelGroup parent = byId.get(entry.getValue());

            if (child != null && parent != null && child != parent)
            {
                parse.model.topGroups.remove(child);
                parent.children.add(child);
                parse.animation.markParentRelative(child);
            }
        }

        for (ModelGroup group : parse.model.topGroups)
        {
            place(parse, group, null, hierarchy);
        }
    }

    private static void place(Parse parse, ModelGroup group, ModelGroup parent, CemHierarchy hierarchy)
    {
        Vector3f offset = parent == null ? null : hierarchy.offsets.get(group.id);
        Vector3f pivot = offset != null ? new Vector3f(parent.initial.translate).add(offset) : hierarchy.pivots.get(group.id);

        if (pivot != null && parse.shells.contains(group))
        {
            group.initial.translate.set(pivot);
            group.current.copy(group.initial);
        }

        for (ModelGroup child : group.children)
        {
            place(parse, child, group, hierarchy);
        }
    }

    private static final Vector3f ZERO = new Vector3f();

    private static void checkAttach(Parse parse, GroupInfo info)
    {
        for (JsonObject def : info.defs)
        {
            if (isTrue(def, "attach") && hasGeometry(info.group))
            {
                parse.warn("part \"" + info.group.id + "\" is attached to the vanilla part, whose geometry is not available here - only the pack's own boxes of it are drawn");

                return;
            }
        }
    }

    private static boolean hasGeometry(ModelGroup group)
    {
        if (!group.cubes.isEmpty())
        {
            return true;
        }

        for (ModelGroup child : group.children)
        {
            if (hasGeometry(child))
            {
                return true;
            }
        }

        return false;
    }

    private static boolean isTrue(JsonObject object, String key)
    {
        return object.has(key) && object.get(key).isJsonPrimitive() && object.get(key).getAsString().equalsIgnoreCase("true");
    }

    private static void readContent(Parse parse, ModelGroup group, JsonObject def, Vector3f boxOffset, Vector3f groupOrigin, int depth)
    {
        boolean geometry = def.has("boxes") || def.has("sprites");

        if (geometry)
        {
            checkInvertAxis(parse, def);
        }

        boolean mirror = mirrorTexture(parse, def);

        if (def.has("boxes"))
        {
            for (JsonElement element : def.getAsJsonArray("boxes"))
            {
                ModelCube cube = parseBox(parse, element.getAsJsonObject(), boxOffset, mirror);

                if (cube != null)
                {
                    group.cubes.add(cube);
                }
            }
        }

        if (def.has("sprites"))
        {
            for (JsonElement element : def.getAsJsonArray("sprites"))
            {
                ModelCube cube = parseSprite(parse, element.getAsJsonObject(), boxOffset);

                if (cube != null)
                {
                    group.cubes.add(cube);
                }
            }
        }

        if (def.has("submodels"))
        {
            for (JsonElement element : def.getAsJsonArray("submodels"))
            {
                parseSubmodel(parse, group, element.getAsJsonObject(), groupOrigin, depth);
            }
        }

        if (def.has("submodel"))
        {
            parseSubmodel(parse, group, def.getAsJsonObject("submodel"), groupOrigin, depth);
        }
    }

    private static void parseSubmodel(Parse parse, ModelGroup parent, JsonObject def, Vector3f parentOrigin, int depth)
    {
        Vector3f origin = translate(def);

        if (depth >= 1)
        {
            origin.add(parentOrigin);
        }

        ModelGroup group = new ModelGroup(uniqueId(parse, parent, getString(def, "id", null)));

        parent.children.add(group);
        setupBone(group, def, origin);
        readContent(parse, group, def, origin, origin, depth + 1);
    }

    private static JsonObject resolveEntry(JsonObject entry, JpmResolver resolver, Parse parse)
    {
        if (!entry.has("model") || resolver == null)
        {
            return entry;
        }

        String reference = entry.get("model").getAsString();
        JsonObject jpm = resolver.apply(reference);

        if (jpm == null)
        {
            parse.warn("part model \"" + reference + "\" was not found - the part it belongs to is empty");

            return entry;
        }

        JsonObject merged = jpm.deepCopy();

        for (Map.Entry<String, JsonElement> e : entry.entrySet())
        {
            merged.add(e.getKey(), e.getValue());
        }

        return merged;
    }

    private static void setupBone(ModelGroup group, JsonObject def, Vector3f pivot)
    {
        group.initial.translate.set(pivot);

        if (def.has("rotate"))
        {
            JsonArray r = def.getAsJsonArray("rotate");

            group.initial.rotate.set(r.get(0).getAsFloat(), r.get(1).getAsFloat(), r.get(2).getAsFloat());
        }

        group.current.copy(group.initial);
    }

    private static void checkInvertAxis(Parse parse, JsonObject def)
    {
        String invert = getString(def, "invertAxis", "");

        if (!invert.equalsIgnoreCase("xy"))
        {
            parse.warn("invertAxis \"" + invert + "\" is read as the standard \"xy\" - the part may come out flipped");
        }
    }

    private static boolean mirrorTexture(Parse parse, JsonObject def)
    {
        String mirror = getString(def, "mirrorTexture", "").toLowerCase();

        if (mirror.contains("v"))
        {
            parse.warn("mirrorTexture \"" + mirror + "\": only \"u\" is mirrored, the vertical mirror is ignored");
        }

        return mirror.contains("u");
    }

    private static ModelCube parseBox(Parse parse, JsonObject object, Vector3f offset, boolean mirror)
    {
        JsonArray coords = coordinates(parse, object, "box");

        if (coords == null)
        {
            return null;
        }

        Vector3f size = new Vector3f(coords.get(3).getAsFloat(), coords.get(4).getAsFloat(), coords.get(5).getAsFloat());

        ModelCube cube = new ModelCube();

        cube.size.set(size);
        cube.origin.set(coords.get(0).getAsFloat() + offset.x, coords.get(1).getAsFloat() + offset.y, coords.get(2).getAsFloat() + offset.z);
        cube.pivot.set(cube.origin);

        setupBoxUV(cube, object, mirror);

        if (object.has("sizeAdd"))
        {
            cube.inflate = object.get("sizeAdd").getAsFloat();
        }

        if (object.has("sizesAdd"))
        {
            grow(cube, object.getAsJsonArray("sizesAdd"));
        }

        cube.generateQuads(parse.model.textureWidth, parse.model.textureHeight);

        return cube;
    }

    private static void grow(ModelCube cube, JsonArray sizesAdd)
    {
        float x = sizesAdd.get(0).getAsFloat();
        float y = sizesAdd.get(1).getAsFloat();
        float z = sizesAdd.get(2).getAsFloat();

        cube.origin.sub(x, y, z);
        cube.pivot.set(cube.origin);
        cube.size.add(x * 2, y * 2, z * 2);
    }

    private static ModelCube parseSprite(Parse parse, JsonObject object, Vector3f offset)
    {
        JsonArray coords = coordinates(parse, object, "sprite");

        if (coords == null)
        {
            return null;
        }

        Vector3f size = new Vector3f(coords.get(3).getAsFloat(), coords.get(4).getAsFloat(), coords.get(5).getAsFloat());

        ModelCube cube = new ModelCube();

        cube.size.set(size);
        cube.origin.set(coords.get(0).getAsFloat() + offset.x, coords.get(1).getAsFloat() + offset.y, coords.get(2).getAsFloat() + offset.z);
        cube.pivot.set(cube.origin);

        if (object.has("textureOffset"))
        {
            JsonArray uv = object.getAsJsonArray("textureOffset");
            float u = uv.get(0).getAsFloat();
            float v = uv.get(1).getAsFloat();

            cube.front = ModelUV.fromXY(u, v, u + size.x, v + size.y);
            cube.back = ModelUV.fromXY(u + size.x, v, u, v + size.y);
        }

        cube.generateQuads(parse.model.textureWidth, parse.model.textureHeight);

        return cube;
    }

    private static JsonArray coordinates(Parse parse, JsonObject object, String what)
    {
        JsonArray coords = object.has("coordinates") && object.get("coordinates").isJsonArray() ? object.getAsJsonArray("coordinates") : null;

        if (coords == null || coords.size() < 6)
        {
            parse.warn("a " + what + " without six coordinates was skipped");

            return null;
        }

        return coords;
    }

    private static void setupBoxUV(ModelCube cube, JsonObject object, boolean mirror)
    {
        if (object.has("textureOffset"))
        {
            JsonArray uv = object.getAsJsonArray("textureOffset");

            cube.setupBoxUV(new Vector2f(uv.get(0).getAsFloat(), uv.get(1).getAsFloat()), mirror);

            return;
        }

        cube.front = parseFaceUV(object, "uvNorth", "uvFront");
        cube.back = parseFaceUV(object, "uvSouth", "uvBack");
        cube.left = parseFaceUV(object, "uvWest", "uvLeft");
        cube.right = parseFaceUV(object, "uvEast", "uvRight");
        cube.top = parseFaceUV(object, "uvUp", null);
        cube.bottom = parseFaceUV(object, "uvDown", null);
    }

    private static ModelUV parseFaceUV(JsonObject object, String key, String alias)
    {
        JsonArray uv = null;

        if (object.has(key))
        {
            uv = object.getAsJsonArray(key);
        }
        else if (alias != null && object.has(alias))
        {
            uv = object.getAsJsonArray(alias);
        }

        if (uv == null || uv.size() < 4)
        {
            return null;
        }

        return ModelUV.fromXY(uv.get(0).getAsFloat(), uv.get(1).getAsFloat(), uv.get(2).getAsFloat(), uv.get(3).getAsFloat());
    }

    private static void collectAnimations(JsonObject entry, CemAnimation animation)
    {
        if (!entry.has("animations"))
        {
            return;
        }

        for (JsonElement element : entry.getAsJsonArray("animations"))
        {
            if (!element.isJsonObject())
            {
                continue;
            }

            for (Map.Entry<String, JsonElement> e : element.getAsJsonObject().entrySet())
            {
                if (e.getValue().isJsonPrimitive())
                {
                    animation.addStatement(e.getKey(), e.getValue().getAsString());
                }
            }
        }
    }

    private static Vector3f translate(JsonObject def)
    {
        if (!def.has("translate"))
        {
            return new Vector3f();
        }

        JsonArray t = def.getAsJsonArray("translate");

        return new Vector3f(t.get(0).getAsFloat(), t.get(1).getAsFloat(), t.get(2).getAsFloat());
    }

    private static String uniqueId(Parse parse, ModelGroup parent, String id)
    {
        if (id == null)
        {
            id = parent.id + "_sub" + parent.children.size();
        }

        String unique = id;

        while (!parse.ids.add(unique))
        {
            unique = unique + "_";
        }

        if (!unique.equals(id))
        {
            parse.warn("duplicate bone id \"" + id + "\" renamed to \"" + unique + "\" - animations addressing it drive the first one");
        }

        return unique;
    }

    private static String getString(JsonObject object, String key, String fallback)
    {
        return object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : fallback;
    }

    private static class GroupInfo
    {
        public final ModelGroup group;
        public final List<JsonObject> defs = new ArrayList<>();

        public GroupInfo(String id)
        {
            this.group = new ModelGroup(id);
        }
    }

    private static class Parse
    {
        public final Model model;
        public final CemAnimation animation;
        public final Set<String> ids = new HashSet<>();

        public final Set<ModelGroup> shells = new HashSet<>();
        public final Set<String> warnings = new LinkedHashSet<>();

        public Parse(Model model, CemAnimation animation)
        {
            this.model = model;
            this.animation = animation;
        }

        public void warn(String message)
        {
            this.warnings.add(message);
        }

        public Result result()
        {
            return new Result(this.model, this.animation, this.warnings);
        }
    }
}

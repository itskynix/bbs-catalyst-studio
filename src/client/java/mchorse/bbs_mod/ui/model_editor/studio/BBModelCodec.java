package mchorse.bbs_mod.ui.model_editor.studio;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.CubicModelAnimator;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.AnimationInterpolation;
import mchorse.bbs_mod.cubic.data.animation.AnimationPart;
import mchorse.bbs_mod.cubic.data.model.CubeFace;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelUV;
import mchorse.bbs_mod.cubic.model.ModelManager;
import mchorse.bbs_mod.math.Constant;
import mchorse.bbs_mod.math.molang.MolangParser;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.math.molang.expressions.MolangValue;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import org.joml.Vector2f;
import org.joml.Vector3d;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Bidirectional converter for Blockbench (.bbmodel) project files:
 * exports and imports bones, cubes, per-face/box UVs, embedded textures, and keyframes.
 */
public class BBModelCodec
{
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String BASE64_PREFIX = "data:image/png;base64,";

    public static boolean exportToFile(ModelInstance instance, File file)
    {
        if (instance == null || !(instance.getModel() instanceof Model model) || file == null)
        {
            return false;
        }

        try
        {
            JsonObject root = new JsonObject();
            JsonObject meta = new JsonObject();

            meta.addProperty("format_version", "4.10");
            meta.addProperty("model_format", "bedrock");
            meta.addProperty("box_uv", false);
            root.add("meta", meta);

            root.addProperty("name", instance.id != null ? instance.id : "model");
            root.addProperty("model_identifier", instance.id != null ? instance.id : "model");

            JsonObject resolution = new JsonObject();

            resolution.addProperty("width", model.textureWidth);
            resolution.addProperty("height", model.textureHeight);
            root.add("resolution", resolution);

            JsonArray elements = new JsonArray();
            JsonArray outliner = new JsonArray();
            Map<String, String> groupUuids = new HashMap<>();

            for (ModelGroup top : model.topGroups)
            {
                outliner.add(exportGroupNode(top, elements, groupUuids));
            }

            root.add("elements", elements);
            root.add("outliner", outliner);

            JsonArray textures = new JsonArray();
            Link texLink = instance.getTexture();
            File texFile = texLink == null ? null : BBSMod.getProvider().getFile(texLink);

            if (texFile != null && texFile.isFile())
            {
                byte[] bytes = Files.readAllBytes(texFile.toPath());
                JsonObject texObj = new JsonObject();

                texObj.addProperty("path", texFile.getName());
                texObj.addProperty("name", texFile.getName());
                texObj.addProperty("id", "0");
                texObj.addProperty("uuid", UUID.randomUUID().toString());
                texObj.addProperty("source", BASE64_PREFIX + Base64.getEncoder().encodeToString(bytes));
                textures.add(texObj);
            }

            root.add("textures", textures);

            if (instance.animations != null && !instance.animations.animations.isEmpty())
            {
                root.add("animations", exportAnimations(instance, groupUuids));
            }

            if (file.getParentFile() != null)
            {
                file.getParentFile().mkdirs();
            }

            Files.writeString(file.toPath(), GSON.toJson(root), StandardCharsets.UTF_8);

            return true;
        }
        catch (Exception e)
        {
            e.printStackTrace();

            return false;
        }
    }

    private static JsonObject exportGroupNode(ModelGroup group, JsonArray elements, Map<String, String> groupUuids)
    {
        String groupUuid = UUID.randomUUID().toString();

        groupUuids.put(group.id, groupUuid);

        JsonObject node = new JsonObject();

        node.addProperty("name", group.id);
        node.addProperty("uuid", groupUuid);
        node.add("origin", vec3(-group.initial.translate.x, group.initial.translate.y, group.initial.translate.z));
        node.add("rotation", vec3(-group.initial.rotate.x, -group.initial.rotate.y, group.initial.rotate.z));
        node.addProperty("visibility", group.visible);
        node.addProperty("export", true);
        node.addProperty("isOpen", true);

        JsonArray children = new JsonArray();

        for (int i = 0; i < group.cubes.size(); i++)
        {
            ModelCube cube = group.cubes.get(i);
            String cubeUuid = UUID.randomUUID().toString();
            JsonObject elem = new JsonObject();

            elem.addProperty("name", cube.name != null && !cube.name.isEmpty() ? cube.name : group.id);
            elem.addProperty("box_uv", false);
            elem.addProperty("rescale", false);
            elem.addProperty("type", "cube");
            elem.addProperty("uuid", cubeUuid);
            elem.add("from", vec3(-cube.origin.x - cube.size.x, cube.origin.y, cube.origin.z));
            elem.add("to", vec3(-cube.origin.x, cube.origin.y + cube.size.y, cube.origin.z + cube.size.z));
            elem.addProperty("inflate", cube.inflate);
            elem.add("origin", vec3(-cube.pivot.x, cube.pivot.y, cube.pivot.z));
            elem.add("rotation", vec3(-cube.rotate.x, -cube.rotate.y, cube.rotate.z));
            elem.add("faces", exportFaces(cube));

            elements.add(elem);
            children.add(cubeUuid);
        }

        for (ModelGroup child : group.children)
        {
            children.add(exportGroupNode(child, elements, groupUuids));
        }

        node.add("children", children);

        return node;
    }

    private static JsonObject exportFaces(ModelCube cube)
    {
        JsonObject faces = new JsonObject();

        addFace(faces, "north", cube.front, false);
        addFace(faces, "east", cube.right, false);
        addFace(faces, "south", cube.back, false);
        addFace(faces, "west", cube.left, false);
        addFace(faces, "up", cube.top, true);
        addFace(faces, "down", cube.bottom, true);

        return faces;
    }

    private static void addFace(JsonObject faces, String key, ModelUV uv, boolean flippedTopBottom)
    {
        JsonObject face = new JsonObject();
        JsonArray rect = new JsonArray();

        if (uv == null)
        {
            rect.add(0F);
            rect.add(0F);
            rect.add(0F);
            rect.add(0F);
        }
        else if (flippedTopBottom)
        {
            rect.add(uv.origin.x + uv.size.x);
            rect.add(uv.origin.y + uv.size.y);
            rect.add(uv.origin.x);
            rect.add(uv.origin.y);
        }
        else
        {
            rect.add(uv.origin.x);
            rect.add(uv.origin.y);
            rect.add(uv.origin.x + uv.size.x);
            rect.add(uv.origin.y + uv.size.y);
        }

        face.add("uv", rect);

        if (uv != null && uv.rotation != 0F)
        {
            face.addProperty("rotation", (int) uv.rotation);
        }

        face.addProperty("texture", 0);
        faces.add(key, face);
    }

    private static JsonArray exportAnimations(ModelInstance instance, Map<String, String> groupUuids)
    {
        JsonArray anims = new JsonArray();

        for (Animation anim : instance.animations.getAll())
        {
            JsonObject obj = new JsonObject();

            obj.addProperty("uuid", UUID.randomUUID().toString());
            obj.addProperty("name", anim.id);
            obj.addProperty("loop", "loop");
            obj.addProperty("length", anim.getLength());

            JsonObject animators = new JsonObject();

            for (Map.Entry<String, AnimationPart> entry : anim.parts.entrySet())
            {
                String bone = entry.getKey();
                AnimationPart part = entry.getValue();
                String uuid = groupUuids.getOrDefault(bone, bone);

                JsonObject animator = new JsonObject();

                animator.addProperty("name", bone);
                animator.addProperty("type", "bone");

                JsonArray keyframes = new JsonArray();

                appendKeyframes(keyframes, "position", part.x, part.y, part.z, 0D);
                appendKeyframes(keyframes, "rotation", part.rx, part.ry, part.rz, 0D);
                appendKeyframes(keyframes, "scale", part.sx, part.sy, part.sz, 1D);

                animator.add("keyframes", keyframes);
                animators.add(uuid, animator);
            }

            obj.add("animators", animators);
            anims.add(obj);
        }

        return anims;
    }

    private static void appendKeyframes(JsonArray target, String channel, KeyframeChannel<MolangExpression> x, KeyframeChannel<MolangExpression> y, KeyframeChannel<MolangExpression> z, double def)
    {
        Set<Float> ticks = new TreeSet<>();

        for (Keyframe<MolangExpression> kf : x.getKeyframes())
        {
            ticks.add(kf.getTick());
        }

        for (Keyframe<MolangExpression> kf : y.getKeyframes())
        {
            ticks.add(kf.getTick());
        }

        for (Keyframe<MolangExpression> kf : z.getKeyframes())
        {
            ticks.add(kf.getTick());
        }

        Vector3d interpValues = new Vector3d();

        for (float tick : ticks)
        {
            CubicModelAnimator.interpolateList(interpValues, x, y, z, tick, def);

            Keyframe<MolangExpression> ref = findKeyAt(x, tick);

            if (ref == null)
            {
                ref = findKeyAt(y, tick);
            }

            if (ref == null)
            {
                ref = findKeyAt(z, tick);
            }

            String interpName = ref != null ? AnimationInterpolation.toName(ref.getInterpolation().getInterp()) : "linear";

            if (interpName == null)
            {
                interpName = "linear";
            }

            JsonObject kf = new JsonObject();
            JsonArray pts = new JsonArray();
            JsonObject pt = new JsonObject();

            pt.addProperty("x", interpValues.x);
            pt.addProperty("y", interpValues.y);
            pt.addProperty("z", interpValues.z);
            pts.add(pt);

            kf.addProperty("channel", channel);
            kf.addProperty("time", tick / 20D);
            kf.addProperty("interpolation", interpName);
            kf.add("data_points", pts);

            target.add(kf);
        }
    }

    private static Keyframe<MolangExpression> findKeyAt(KeyframeChannel<MolangExpression> ch, float tick)
    {
        for (Keyframe<MolangExpression> kf : ch.getKeyframes())
        {
            if (Math.abs(kf.getTick() - tick) < 1E-4F)
            {
                return kf;
            }
        }

        return null;
    }

    public static boolean importFromFile(File file, ModelInstance instance)
    {
        if (file == null || !file.isFile() || instance == null || !(instance.getModel() instanceof Model model))
        {
            return false;
        }

        try
        {
            String json = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();

            boolean globalBoxUv = root.has("meta") && root.getAsJsonObject("meta").has("box_uv")
                && root.getAsJsonObject("meta").get("box_uv").getAsBoolean();

            if (root.has("resolution"))
            {
                JsonObject res = root.getAsJsonObject("resolution");

                if (res.has("width"))
                {
                    model.textureWidth = Math.max(1, res.get("width").getAsInt());
                }

                if (res.has("height"))
                {
                    model.textureHeight = Math.max(1, res.get("height").getAsInt());
                }
            }

            Map<String, ModelCube> cubesByUuid = new HashMap<>();

            if (root.has("elements"))
            {
                for (JsonElement elem : root.getAsJsonArray("elements"))
                {
                    if (!elem.isJsonObject())
                    {
                        continue;
                    }

                    JsonObject obj = elem.getAsJsonObject();

                    if (obj.has("type") && !"cube".equals(obj.get("type").getAsString()))
                    {
                        continue;
                    }

                    String uuid = obj.has("uuid") ? obj.get("uuid").getAsString() : UUID.randomUUID().toString();
                    cubesByUuid.put(uuid, parseElement(obj, model, globalBoxUv));
                }
            }

            model.topGroups.clear();

            Set<String> usedGroupIds = new HashSet<>();
            Set<String> consumedCubes = new HashSet<>();

            if (root.has("outliner"))
            {
                for (JsonElement entry : root.getAsJsonArray("outliner"))
                {
                    parseOutlinerNode(entry, null, model, cubesByUuid, consumedCubes, usedGroupIds);
                }
            }

            if (consumedCubes.size() < cubesByUuid.size())
            {
                ModelGroup looseRoot = new ModelGroup(uniqueGroupId("root", usedGroupIds));

                for (Map.Entry<String, ModelCube> entry : cubesByUuid.entrySet())
                {
                    if (!consumedCubes.contains(entry.getKey()))
                    {
                        looseRoot.cubes.add(entry.getValue());
                    }
                }

                if (!looseRoot.cubes.isEmpty())
                {
                    model.topGroups.add(looseRoot);
                }
            }

            model.initialize();

            importTextures(root, instance);
            importAnimations(root, instance);

            return true;
        }
        catch (Exception e)
        {
            e.printStackTrace();

            return false;
        }
    }

    private static void parseOutlinerNode(JsonElement entry, ModelGroup parent, Model model, Map<String, ModelCube> cubesByUuid, Set<String> consumedCubes, Set<String> usedIds)
    {
        if (entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString())
        {
            String uuid = entry.getAsString();
            ModelCube cube = cubesByUuid.get(uuid);

            if (cube != null && consumedCubes.add(uuid))
            {
                if (parent != null)
                {
                    parent.cubes.add(cube);
                }
                else
                {
                    ModelGroup root = new ModelGroup(uniqueGroupId("group", usedIds));

                    root.cubes.add(cube);
                    model.topGroups.add(root);
                }
            }

            return;
        }

        if (!entry.isJsonObject())
        {
            return;
        }

        JsonObject obj = entry.getAsJsonObject();
        String rawName = obj.has("name") ? obj.get("name").getAsString() : "bone";
        ModelGroup group = new ModelGroup(uniqueGroupId(rawName, usedIds));

        if (obj.has("origin"))
        {
            JsonArray arr = obj.getAsJsonArray("origin");

            group.initial.translate.set(-arr.get(0).getAsFloat(), arr.get(1).getAsFloat(), arr.get(2).getAsFloat());
        }

        if (obj.has("rotation"))
        {
            JsonArray arr = obj.getAsJsonArray("rotation");

            group.initial.rotate.set(-arr.get(0).getAsFloat(), -arr.get(1).getAsFloat(), arr.get(2).getAsFloat());
        }

        if (obj.has("visibility"))
        {
            group.visible = obj.get("visibility").getAsBoolean();
        }

        if (parent != null)
        {
            parent.children.add(group);
        }
        else
        {
            model.topGroups.add(group);
        }

        if (obj.has("children"))
        {
            for (JsonElement child : obj.getAsJsonArray("children"))
            {
                parseOutlinerNode(child, group, model, cubesByUuid, consumedCubes, usedIds);
            }
        }
    }

    private static String uniqueGroupId(String base, Set<String> used)
    {
        String clean = (base == null || base.isBlank()) ? "bone" : base.trim();
        String candidate = clean;
        int i = 1;

        while (!used.add(candidate))
        {
            i += 1;
            candidate = clean + "_" + i;
        }

        return candidate;
    }

    private static ModelCube parseElement(JsonObject obj, Model model, boolean globalBoxUv)
    {
        ModelCube cube = new ModelCube();

        if (obj.has("name"))
        {
            cube.name = obj.get("name").getAsString();
        }

        if (obj.has("inflate"))
        {
            cube.inflate = obj.get("inflate").getAsFloat();
        }

        JsonArray from = obj.getAsJsonArray("from");
        JsonArray to = obj.getAsJsonArray("to");

        float fx = from.get(0).getAsFloat();
        float fy = from.get(1).getAsFloat();
        float fz = from.get(2).getAsFloat();
        float tx = to.get(0).getAsFloat();
        float ty = to.get(1).getAsFloat();
        float tz = to.get(2).getAsFloat();

        cube.size.set(tx - fx, ty - fy, tz - fz);
        cube.origin.set(-tx, fy, fz);

        if (obj.has("origin"))
        {
            JsonArray pivot = obj.getAsJsonArray("origin");

            cube.pivot.set(-pivot.get(0).getAsFloat(), pivot.get(1).getAsFloat(), pivot.get(2).getAsFloat());
        }
        else
        {
            cube.pivot.set(cube.origin);
        }

        if (obj.has("rotation"))
        {
            JsonArray rot = obj.getAsJsonArray("rotation");

            cube.rotate.set(-rot.get(0).getAsFloat(), -rot.get(1).getAsFloat(), rot.get(2).getAsFloat());
        }

        boolean boxUv = obj.has("box_uv") ? obj.get("box_uv").getAsBoolean() : globalBoxUv;

        if (boxUv && obj.has("uv_offset"))
        {
            JsonArray uvOff = obj.getAsJsonArray("uv_offset");
            boolean mirror = obj.has("mirror_uv") && obj.get("mirror_uv").getAsBoolean();

            cube.setupBoxUV(new Vector2f(uvOff.get(0).getAsFloat(), uvOff.get(1).getAsFloat()), mirror);
        }
        else if (obj.has("faces"))
        {
            JsonObject faces = obj.getAsJsonObject("faces");

            cube.front = parseFace(faces, "north", false);
            cube.right = parseFace(faces, "east", false);
            cube.back = parseFace(faces, "south", false);
            cube.left = parseFace(faces, "west", false);
            cube.top = parseFace(faces, "up", true);
            cube.bottom = parseFace(faces, "down", true);
        }

        cube.generateQuads(model.textureWidth, model.textureHeight);

        return cube;
    }

    private static ModelUV parseFace(JsonObject faces, String name, boolean flipTopBottom)
    {
        if (!faces.has(name) || !faces.get(name).isJsonObject())
        {
            return null;
        }

        JsonObject face = faces.getAsJsonObject(name);

        if (!face.has("uv"))
        {
            return null;
        }

        JsonArray uvArr = face.getAsJsonArray("uv");

        if (uvArr.size() < 4)
        {
            return null;
        }

        float u1 = uvArr.get(0).getAsFloat();
        float v1 = uvArr.get(1).getAsFloat();
        float u2 = uvArr.get(2).getAsFloat();
        float v2 = uvArr.get(3).getAsFloat();

        ModelUV uv = new ModelUV();

        if (flipTopBottom)
        {
            uv.origin.set(u2, v2);
            uv.size.set(u1 - u2, v1 - v2);
        }
        else
        {
            uv.origin.set(u1, v1);
            uv.size.set(u2 - u1, v2 - v1);
        }

        if (face.has("rotation"))
        {
            uv.rotation = face.get("rotation").getAsFloat();
        }

        return uv;
    }

    private static void importTextures(JsonObject root, ModelInstance instance) throws Exception
    {
        if (!root.has("textures") || instance.id == null)
        {
            return;
        }

        for (JsonElement elem : root.getAsJsonArray("textures"))
        {
            if (!elem.isJsonObject())
            {
                continue;
            }

            JsonObject obj = elem.getAsJsonObject();

            if (!obj.has("source"))
            {
                continue;
            }

            String src = obj.get("source").getAsString();

            if (!src.startsWith(BASE64_PREFIX))
            {
                continue;
            }

            byte[] png = Base64.getDecoder().decode(src.substring(BASE64_PREFIX.length()));
            Link link = instance.getTexture();

            if (link == null)
            {
                link = Link.assets(ModelManager.MODELS_PREFIX + instance.id + "/texture.png");
                instance.baseTexture = link;

                if (instance.config != null)
                {
                    instance.config.texture.set(link);
                }
            }

            File target = BBSMod.getProvider().getFile(link);

            if (target == null)
            {
                target = BBSMod.getAssetsPath(ModelManager.MODELS_PREFIX + instance.id + "/texture.png");
            }

            if (target.getParentFile() != null)
            {
                target.getParentFile().mkdirs();
            }

            Files.write(target.toPath(), png);
            BBSModClient.getTextures().delete(link);

            break;
        }
    }

    private static void importAnimations(JsonObject root, ModelInstance instance)
    {
        if (!root.has("animations") || instance.animations == null)
        {
            return;
        }

        MolangParser parser = instance.animations.parser;

        for (JsonElement elem : root.getAsJsonArray("animations"))
        {
            if (!elem.isJsonObject())
            {
                continue;
            }

            JsonObject obj = elem.getAsJsonObject();
            String name = obj.has("name") ? obj.get("name").getAsString() : "animation";
            double length = obj.has("length") ? obj.get("length").getAsDouble() : 1D;
            Animation anim = new Animation(name, parser);

            anim.setLength(length);

            if (obj.has("animators") && obj.get("animators").isJsonObject())
            {
                for (Map.Entry<String, JsonElement> entry : obj.getAsJsonObject("animators").entrySet())
                {
                    if (!entry.getValue().isJsonObject())
                    {
                        continue;
                    }

                    JsonObject animator = entry.getValue().getAsJsonObject();
                    String bone = animator.has("name") ? animator.get("name").getAsString() : entry.getKey();

                    if (!animator.has("keyframes") || !animator.get("keyframes").isJsonArray())
                    {
                        continue;
                    }

                    AnimationPart part = new AnimationPart(parser);

                    for (JsonElement kfElem : animator.getAsJsonArray("keyframes"))
                    {
                        if (!kfElem.isJsonObject())
                        {
                            continue;
                        }

                        parseBBKeyframe(kfElem.getAsJsonObject(), part, parser);
                    }

                    for (KeyframeChannel<MolangExpression> ch : part.channels)
                    {
                        ch.sort();
                    }

                    anim.parts.put(bone, part);
                }
            }

            instance.animations.add(anim);
        }
    }

    private static void parseBBKeyframe(JsonObject kf, AnimationPart part, MolangParser parser)
    {
        String channel = kf.has("channel") ? kf.get("channel").getAsString() : "";
        float tick = kf.has("time") ? kf.get("time").getAsFloat() * 20F : 0F;
        IInterp interp = kf.has("interpolation") ? AnimationInterpolation.byName(kf.get("interpolation").getAsString()) : AnimationInterpolation.byName("linear");

        if (!kf.has("data_points") || !kf.get("data_points").isJsonArray() || kf.getAsJsonArray("data_points").isEmpty())
        {
            return;
        }

        JsonObject pt = kf.getAsJsonArray("data_points").get(0).getAsJsonObject();
        double vx = parseNum(pt.get("x"));
        double vy = parseNum(pt.get("y"));
        double vz = parseNum(pt.get("z"));

        KeyframeChannel<MolangExpression> cx;
        KeyframeChannel<MolangExpression> cy;
        KeyframeChannel<MolangExpression> cz;

        if ("position".equals(channel))
        {
            cx = part.x;
            cy = part.y;
            cz = part.z;
        }
        else if ("rotation".equals(channel))
        {
            cx = part.rx;
            cy = part.ry;
            cz = part.rz;
        }
        else if ("scale".equals(channel))
        {
            cx = part.sx;
            cy = part.sy;
            cz = part.sz;
        }
        else
        {
            return;
        }

        int ix = cx.insert(tick, new MolangValue(parser, new Constant(vx)));
        int iy = cy.insert(tick, new MolangValue(parser, new Constant(vy)));
        int iz = cz.insert(tick, new MolangValue(parser, new Constant(vz)));

        cx.get(ix).getInterpolation().setInterp(interp);
        cy.get(iy).getInterpolation().setInterp(interp);
        cz.get(iz).getInterpolation().setInterp(interp);
    }

    private static double parseNum(JsonElement elem)
    {
        if (elem == null)
        {
            return 0D;
        }

        try
        {
            return elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isNumber()
                ? elem.getAsDouble()
                : Double.parseDouble(elem.getAsString().trim());
        }
        catch (Exception ignored)
        {
            return 0D;
        }
    }

    private static JsonArray vec3(float x, float y, float z)
    {
        JsonArray arr = new JsonArray();

        arr.add(x);
        arr.add(y);
        arr.add(z);

        return arr;
    }
}

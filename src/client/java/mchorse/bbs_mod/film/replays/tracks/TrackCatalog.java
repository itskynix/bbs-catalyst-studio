package mchorse.bbs_mod.film.replays.tracks;

import mchorse.bbs_mod.ui.utils.icons.Icon;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.ik.ModelIKRuntime;
import mchorse.bbs_mod.film.replays.FormProperties;
import mchorse.bbs_mod.cubic.constraints.BoneConstraint;
import mchorse.bbs_mod.cubic.ik.IKControls;
import mchorse.bbs_mod.cubic.physics.PhysicsControls;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.effects.FormEffect;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.forms.forms.utils.FormBone;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.cubic.IBoneHierarchy;
import mchorse.bbs_mod.forms.forms.IPosedForm;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.MobFormRenderer;
import mchorse.bbs_mod.forms.forms.utils.FormMaterial;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.settings.values.core.ValueBoneConstraint;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValueTransform;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.pose.PoseBones;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.pose.PoseTransform;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class TrackCatalog
{
    private static final int BONE_TRACK_HUE_COUNT = 12;

    private static final String ANCHOR = "anchor";

    public static List<TrackDescriptor> of(Form root)
    {
        return of(root, null);
    }

    public static List<TrackDescriptor> of(Form root, FormProperties properties)
    {
        List<TrackDescriptor> tracks = new ArrayList<>();

        collect(root, root, "", properties, tracks);

        return tracks;
    }

    public static List<TrackDescriptor> forPart(Form root, FormProperties properties, String path)
    {
        List<TrackDescriptor> tracks = of(root, properties);

        tracks.removeIf(track -> !ownerPath(track).equals(path));

        return ordered(tracks);
    }

    private static String ownerPath(TrackDescriptor track)
    {
        String own = track.id().formPath();

        if (track.property() != null && track.property().getParent() instanceof FormEffect effect)
        {
            String id = effect.getId();

            if (own.equals(id))
            {
                return "";
            }

            if (own.endsWith(FormUtils.PATH_SEPARATOR + id))
            {
                return own.substring(0, own.length() - id.length() - FormUtils.PATH_SEPARATOR.length());
            }
        }

        return own;
    }

    public static List<TrackDescriptor> ordered(List<TrackDescriptor> tracks)
    {
        Map<TrackId, List<TrackDescriptor>> children = new HashMap<>();
        Map<TrackId, TrackDescriptor> present = new HashMap<>();

        for (TrackDescriptor track : tracks)
        {
            present.put(track.id(), track);

            if (track.parent() != null)
            {
                children.computeIfAbsent(track.parent(), (k) -> new ArrayList<>()).add(track);
            }
        }

        List<TrackDescriptor> out = new ArrayList<>();
        Set<TrackId> appended = new HashSet<>();

        for (TrackDescriptor track : tracks)
        {
            if (track.parent() == null || !present.containsKey(track.parent()))
            {
                if (track.kind() == TrackKind.PROPERTY && track.id().subject().equals("transform"))
                {
                    TrackDescriptor pose = present.get(TrackId.property(track.id().formPath(), FormProperties.POSE_PROPERTY));

                    if (pose != null && pose.parent() == null && appended.add(pose.id()))
                    {
                        append(pose, children, out);
                    }
                }

                if (appended.add(track.id())) append(track, children, out);
            }
        }

        return out;
    }

    private static void append(TrackDescriptor track, Map<TrackId, List<TrackDescriptor>> children, List<TrackDescriptor> out)
    {
        out.add(track);

        for (TrackDescriptor child : children.getOrDefault(track.id(), List.of()))
        {
            append(child, children, out);
        }
    }

    private static void collect(Form root, Form form, String path, FormProperties properties, List<TrackDescriptor> out)
    {
        if (form == null)
        {
            return;
        }

        ModelInstance model = form instanceof ModelForm modelForm ? ModelFormRenderer.getModel(modelForm) : null;

        effects(root, form, path, properties, out);
        properties(root, form, model, path, properties, out);

        if (form instanceof ModelForm modelForm)
        {
            materials(modelForm, model, path, properties, out);
            bones(modelForm, model == null ? null : model.model, model == null ? null : model.getDisabledBones(), path, properties, out);
            ik(modelForm, model, path, properties, out);
            physics(modelForm, path, properties, out);
        }
        else if (form instanceof MobForm mobForm)
        {
            bones(mobForm, MobFormRenderer.getRig(mobForm), null, path, properties, out);
        }

        for (BodyPart part : form.parts.getAllTyped())
        {
            collect(root, part.getForm(), StringUtils.combinePaths(path, part.getId()), properties, out);
        }
    }


    private static KeyframeChannel channel(FormProperties properties, TrackId id)
    {
        return properties == null ? null : properties.getOrCreate(id);
    }

    private static void properties(Form root, Form form, ModelInstance model, String path, FormProperties properties, List<TrackDescriptor> out)
    {
        for (BaseValue value : form.getAll())
        {
            if (!value.isVisible())
            {
                continue;
            }

            String name = value.getId();

            if (form instanceof ModelForm modelForm && value == modelForm.shapeKeys
                && (model == null || model.model.getShapeKeys().isEmpty()))
            {
                continue;
            }

            if (form instanceof ModelForm && name.startsWith("cem_") && (model == null || model.cemAnimation == null))
            {
                continue;
            }

            if (ANCHOR.equals(name) && !path.isEmpty())
            {
                continue;
            }

            if (!(value instanceof BaseKeyframeFactoryValue))
            {
                continue;
            }

            TrackId id = TrackId.property(path, name);
            KeyframeChannel channel = properties == null ? null : properties.getOrCreate(root, id);

            if (channel == null && properties != null)
            {
                continue;
            }

            BaseValueBasic property = FormUtils.getProperty(root, id.toKey());
            IKey title = value instanceof mchorse.bbs_mod.forms.forms.PostProcessForm.SlotValue slot && form instanceof mchorse.bbs_mod.forms.forms.PostProcessForm volume
                ? IKey.constant(volume.slotTrackName(slot))
                : TrackStyle.label(id);
            TrackDescriptor track = new TrackDescriptor(id, channel, form, title,
                TrackStyle.icon(name), TrackStyle.color(name), property);

            if (name.startsWith("pose_overlay"))
            {
                track = track.under(TrackId.property(path, FormProperties.POSE_PROPERTY));
            }
            else if (name.startsWith("transform_overlay"))
            {
                track = track.under(TrackId.property(path, "transform"));
            }

            if (TrackId.MATERIAL_PROP_OVERLAY.equals(name))
            {
                track = track.seed(() -> opaqueOverlaySeed(property.get() instanceof Color color ? color : null));
            }

            out.add(track);
        }
    }

    private static void effects(Form root, Form form, String path, FormProperties properties, List<TrackDescriptor> out)
    {
        for (FormEffect effect : form.effects.getAllTyped())
        {
            for (BaseValue value : effect.getAll())
            {
                if (!value.isVisible() || !(value instanceof BaseKeyframeFactoryValue))
                {
                    continue;
                }

                String key = (path.isEmpty() ? "" : path + FormUtils.PATH_SEPARATOR) + effect.getId() + FormUtils.PATH_SEPARATOR + value.getId();
                TrackId id = TrackId.parse(key);

                if (id == null)
                {
                    continue;
                }

                KeyframeChannel channel = properties == null ? null : properties.getOrCreate(root, id);

                if (channel == null && properties != null)
                {
                    continue;
                }

                BaseValueBasic property = FormUtils.getProperty(root, key);

                if (property == null)
                {
                    continue;
                }

                IKey title = L10n.lang("bbs.ui.film.effect_tracks." + effect.getType() + "." + value.getId());

                out.add(new TrackDescriptor(id, channel, form, title, null, 0xb48cff, property));
            }
        }
    }

    private static void bones(IPosedForm posedForm, IBoneHierarchy iModel, Collection<String> disabledBones, String path, FormProperties properties, List<TrackDescriptor> out)
    {
        if (!posedForm.hasBoneTracks() || iModel == null)
        {
            return;
        }

        Form owner = (Form) posedForm;
        ModelForm modelForm = posedForm instanceof ModelForm m ? m : null;
        TrackId pose = TrackId.property(path, FormProperties.POSE_PROPERTY);
        Map<String, Integer> parentToColor = new HashMap<>();
        Set<String> shown = new HashSet<>();
        int[] hue = {0};

        for (String bone : iModel.getGroupKeysInHierarchyOrder())
        {
            if (PoseBones.isHidden(disabledBones, bone))
            {
                continue;
            }

            shown.add(bone);

            String parent = iModel.getParentGroupKey(bone);
            int color = parentToColor.computeIfAbsent(parent, (p) ->
                Colors.HSVtoRGB((hue[0]++ % BONE_TRACK_HUE_COUNT) / (float) BONE_TRACK_HUE_COUNT, 0.7F, 0.7F).getRGBColor());

            TrackId id = TrackId.bone(path, bone);
            String title = bone;

            String ancestor = nearestShown(iModel, shown, parent);

            out.add(new TrackDescriptor(id, channel(properties, id), owner, IKey.constant(title),
                null, color, new ValueTransform(id.toKey(), new PoseTransform()))
                .under(ancestor == null ? pose : TrackId.bone(path, ancestor)));

            if (modelForm != null)
            {
                boneConstraint(modelForm, path, bone, id, color, properties, out);
            }
        }
    }

    private static void boneConstraint(ModelForm modelForm, String path, String bone, TrackId boneTrack, int color, FormProperties properties, List<TrackDescriptor> out)
    {
        FormBone formBone = modelForm.bones.getBone(bone);
        boolean enabled = formBone != null && formBone.constraints.get().isActive();
        TrackId id = TrackId.boneConstraint(path, bone);

        if (!enabled && (properties == null || !properties.has(id)))
        {
            return;
        }

        String title = bone + FormUtils.PATH_SEPARATOR + "constraints";
        BaseValueBasic property = formBone != null
            ? formBone.constraints
            : new ValueBoneConstraint(id.toKey(), new BoneConstraint());

        out.add(new TrackDescriptor(id, channel(properties, id), modelForm, IKey.constant(title),
            Icons.LOCKED, color, property)
            .seed(() -> formBone != null ? formBone.constraints.get().copy() : new BoneConstraint())
            .under(boneTrack));
    }

    private static String nearestShown(IBoneHierarchy model, Set<String> shown, String bone)
    {
        String current = bone;

        while (current != null && !current.isEmpty())
        {
            if (shown.contains(current))
            {
                return current;
            }

            current = model.getParentGroupKey(current);
        }

        return null;
    }

    private static void materials(ModelForm modelForm, ModelInstance model, String path, FormProperties properties, List<TrackDescriptor> out)
    {
        if (model == null)
        {
            return;
        }

        TrackId texture = TrackId.property(path, "texture");

        pbr(modelForm, path, "", modelForm.materials.getMaterial(""), texture, properties, out);

        if (model.materials.size() <= 1)
        {
            return;
        }

        for (String material : model.materials)
        {
            if (material == null || material.isEmpty())
            {
                continue;
            }

            TrackId id = TrackId.materialTexture(path, material);

            Link fallback = modelForm.materialTextures.getLink(material);

            if (fallback == null)
            {
                fallback = model.getMaterialTexture(material, model.getTexture());
            }

            out.add(new TrackDescriptor(id, channel(properties, id), modelForm, IKey.constant(material),
                Icons.MATERIAL, Colors.BLUE, new ValueLink(id.toKey(), fallback))
                .under(texture));

            materialProps(modelForm, path, material, id, properties, out);
        }
    }

    private static void materialProps(ModelForm modelForm, String path, String material, TrackId parent, FormProperties properties, List<TrackDescriptor> out)
    {
        FormMaterial staticMaterial = modelForm.materials.getMaterial(material);
        String prefix = material + FormUtils.PATH_SEPARATOR;

        TrackId visible = TrackId.materialProp(path, material, TrackId.MATERIAL_PROP_VISIBLE);

        out.add(prop(modelForm, visible, parent, prefix + TrackId.MATERIAL_PROP_VISIBLE, Icons.VISIBLE,
            new ValueBoolean(visible.toKey(), staticMaterial == null || staticMaterial.visible.get()), properties));

        TrackId color = TrackId.materialProp(path, material, TrackId.MATERIAL_PROP_COLOR);

        out.add(prop(modelForm, color, parent, prefix + TrackId.MATERIAL_PROP_COLOR, Icons.BUCKET,
            new ValueColor(color.toKey(), staticMaterial == null ? Color.white() : staticMaterial.color.get().copy()), properties));

        TrackId overlay = TrackId.materialProp(path, material, TrackId.MATERIAL_PROP_OVERLAY);
        ValueColor overlayValue = new ValueColor(overlay.toKey(), staticMaterial == null ? new Color(1F, 1F, 1F, 0F) : staticMaterial.overlayColor.get().copy());

        out.add(prop(modelForm, overlay, parent, prefix + TrackId.MATERIAL_PROP_OVERLAY, Icons.COLOR, overlayValue, properties)
            .seed(() -> opaqueOverlaySeed(overlayValue.get())));

        TrackId lighting = TrackId.materialProp(path, material, TrackId.MATERIAL_PROP_LIGHTING);

        out.add(prop(modelForm, lighting, parent, prefix + TrackId.MATERIAL_PROP_LIGHTING, Icons.LIGHT,
            new ValueFloat(lighting.toKey(), staticMaterial == null ? 1F : staticMaterial.lighting.get()), properties));

        TrackId culling = TrackId.materialProp(path, material, TrackId.MATERIAL_PROP_CULLING);

        out.add(prop(modelForm, culling, parent, prefix + TrackId.MATERIAL_PROP_CULLING, Icons.CONVERT,
            new ValueInt(culling.toKey(), staticMaterial == null ? 0 : staticMaterial.culling.get()), properties));

        pbr(modelForm, path, material, staticMaterial, parent, properties, out);
    }

    private static void pbr(ModelForm modelForm, String path, String material, FormMaterial staticMaterial, TrackId parent, FormProperties properties, List<TrackDescriptor> out)
    {
        String prefix = material.isEmpty() ? "" : material + FormUtils.PATH_SEPARATOR;

        for (String slider : new String[] {
            TrackId.MATERIAL_PROP_SMOOTHNESS, TrackId.MATERIAL_PROP_METALLIC, TrackId.MATERIAL_PROP_SSS,
            TrackId.MATERIAL_PROP_PIXEL_EMISSION, TrackId.MATERIAL_PROP_RELIEF })
        {
            TrackId id = TrackId.materialProp(path, material, slider);
            float value = staticMaterial == null ? 0F : pbrSlider(staticMaterial, slider);

            out.add(prop(modelForm, id, parent, prefix + slider, Icons.MATERIAL,
                new ValueFloat(id.toKey(), value), properties));
        }
    }

    private static TrackDescriptor prop(ModelForm modelForm, TrackId id, TrackId parent, String title, Icon icon, BaseValueBasic value, FormProperties properties)
    {
        return new TrackDescriptor(id, channel(properties, id), modelForm, IKey.constant(title),
            icon, TrackStyle.color(id.property()), value).under(parent);
    }

    private static float pbrSlider(FormMaterial material, String property)
    {
        return switch (property)
        {
            case TrackId.MATERIAL_PROP_SMOOTHNESS -> material.smoothness.get();
            case TrackId.MATERIAL_PROP_METALLIC -> material.metallic.get();
            case TrackId.MATERIAL_PROP_SSS -> material.sss.get();
            case TrackId.MATERIAL_PROP_PIXEL_EMISSION -> material.pixelEmission.get();
            case TrackId.MATERIAL_PROP_RELIEF -> material.relief.get();
            default -> 0F;
        };
    }

    public static Color opaqueOverlaySeed(Color current)
    {
        Color seed = current == null ? new Color(1F, 1F, 1F, 1F) : current.copy();

        if (seed.a <= 0F)
        {
            seed.a = 1F;
        }

        return seed;
    }

    private static void ik(ModelForm modelForm, ModelInstance model, String path, FormProperties properties, List<TrackDescriptor> out)
    {
        if (model == null)
        {
            return;
        }

        model.form = modelForm;

        List<String> controllers = ModelIKRuntime.getControllers(model);

        if (!controllers.isEmpty())
        {
            TrackId id = TrackId.ikControls(path);

            out.add(new TrackDescriptor(id, channel(properties, id), modelForm,
                IKey.constant("ik"), Icons.IK, Colors.YELLOW, null)
                .seed(() -> ikControls(modelForm)));
        }

        for (String controller : controllers)
        {
            if (controller != null && !controller.isEmpty())
            {
                TrackId id = TrackId.ikTarget(path, controller);

                out.add(target(modelForm, id, properties, "ik/" + controller, Colors.CYAN));
            }
        }

        for (String controller : ModelIKRuntime.getPoleControllers(model))
        {
            if (controller != null && !controller.isEmpty())
            {
                TrackId id = TrackId.poleTarget(path, controller);

                out.add(target(modelForm, id, properties, "pole/" + controller, Colors.ORANGE));
            }
        }
    }

    private static void physics(ModelForm modelForm, String path, FormProperties properties, List<TrackDescriptor> out)
    {
        boolean hasChains = false;

        for (BaseValue value : modelForm.bones.getAll())
        {
            if (value instanceof FormBone bone && bone.hasPhysicsChain())
            {
                hasChains = true;

                break;
            }
        }

        if (!hasChains)
        {
            return;
        }

        TrackId controls = TrackId.physicsControls(path);

        out.add(new TrackDescriptor(controls, channel(properties, controls), modelForm,
            IKey.constant("physics"), Icons.PHYSICS, Colors.GREEN, null)
            .seed(() -> physicsControls(modelForm)));

        TrackId wind = TrackId.windControls(path);

        out.add(new TrackDescriptor(wind, channel(properties, wind), modelForm,
            IKey.constant("wind"), Icons.ARROW_RIGHT, Colors.CYAN, null)
            .seed(() -> modelForm.wind.get().copy()));

        for (BaseValue value : modelForm.bones.getAll())
        {
            if (!(value instanceof FormBone bone) || !bone.hasPhysicsChain())
            {
                continue;
            }

            TrackId id = TrackId.physicsTarget(path, bone.getId());

            out.add(target(modelForm, id, properties, "physics/" + bone.getId(), Colors.MAGENTA));
        }
    }

    public static IKControls ikControls(ModelForm modelForm)
    {
        IKControls controls = new IKControls();

        for (BaseValue value : modelForm.bones.getAll())
        {
            if (value instanceof FormBone bone && bone.hasChain() && bone.ik.getOriginalValue().enabled)
            {
                controls.get(bone.getId()).copy(bone.ik.getOriginalValue());
            }
        }

        return controls;
    }

    private static PhysicsControls physicsControls(ModelForm modelForm)
    {
        PhysicsControls controls = new PhysicsControls();

        for (BaseValue value : modelForm.bones.getAll())
        {
            if (value instanceof FormBone bone && bone.hasPhysicsChain())
            {
                controls.get(bone.getId()).copy(bone.physics.getOriginalValue());
            }
        }

        return controls;
    }

    private static TrackDescriptor target(ModelForm modelForm, TrackId id, FormProperties properties, String title, int color)
    {
        return new TrackDescriptor(id, channel(properties, id), modelForm, IKey.constant(title),
            id.is(TrackKind.PHYSICS_TARGET) ? Icons.PHYSICS : Icons.IK, color, null);
    }
}

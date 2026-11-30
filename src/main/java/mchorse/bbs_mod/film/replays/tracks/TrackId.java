package mchorse.bbs_mod.film.replays.tracks;

import mchorse.bbs_mod.settings.values.core.StableIds;
import mchorse.bbs_mod.forms.FormUtils;

public record TrackId(TrackKind kind, String formPath, String subject, String property)
{
    public static final String BONE_PREFIX = "pose.bones.";
    public static final String CONSTRAINT_PREFIX = "constraints.bones.";
    public static final String MATERIAL_TEXTURE_PREFIX = "texture.materials.";
    public static final String MATERIAL_PROP_PREFIX = "materials.";
    public static final String IK_TARGETS = "ik_targets";
    public static final String POLE_TARGETS = "pole_targets";
    public static final String PHYSICS_TARGETS = "physics_targets";

    public static final String MATERIAL_DEFAULT = "*";

    public static final String MATERIAL_PROP_COLOR = "color";
    public static final String MATERIAL_PROP_OVERLAY = "color_overlay";
    public static final String MATERIAL_PROP_LIGHTING = "lighting";
    public static final String MATERIAL_PROP_CULLING = "culling";
    public static final String MATERIAL_PROP_VISIBLE = "visible";
    public static final String MATERIAL_PROP_SMOOTHNESS = "smoothness";
    public static final String MATERIAL_PROP_METALLIC = "metallic";
    public static final String MATERIAL_PROP_SSS = "sss";
    public static final String MATERIAL_PROP_PIXEL_EMISSION = "pixel_emission";
    public static final String MATERIAL_PROP_RELIEF = "relief";

    public static final String[] MATERIAL_PROPS_ALL = {
        MATERIAL_PROP_PIXEL_EMISSION, MATERIAL_PROP_OVERLAY, MATERIAL_PROP_SMOOTHNESS,
        MATERIAL_PROP_LIGHTING, MATERIAL_PROP_METALLIC, MATERIAL_PROP_CULLING, MATERIAL_PROP_VISIBLE,
        MATERIAL_PROP_RELIEF, MATERIAL_PROP_COLOR, MATERIAL_PROP_SSS
    };

    public TrackId
    {
        formPath = formPath == null ? "" : formPath;
        subject = subject == null ? "" : subject;
        property = property == null ? "" : property;
    }

    public static TrackId property(String formPath, String name)
    {
        return new TrackId(TrackKind.PROPERTY, formPath, name, "");
    }

    public static TrackId bone(String formPath, String bone)
    {
        return new TrackId(TrackKind.BONE, formPath, bone, "");
    }

    public static TrackId boneConstraint(String formPath, String bone)
    {
        return new TrackId(TrackKind.BONE_CONSTRAINT, formPath, bone, "");
    }

    public static TrackId materialTexture(String formPath, String material)
    {
        return new TrackId(TrackKind.MATERIAL_TEXTURE, formPath, material, "");
    }

    public static TrackId materialProp(String formPath, String material, String property)
    {
        return new TrackId(TrackKind.MATERIAL_PROP, formPath, material, property);
    }

    public static TrackId ikTarget(String formPath, String controller)
    {
        return new TrackId(TrackKind.IK_TARGET, formPath, controller, "");
    }

    public static TrackId poleTarget(String formPath, String controller)
    {
        return new TrackId(TrackKind.POLE_TARGET, formPath, controller, "");
    }

    public static TrackId physicsTarget(String formPath, String rootBone)
    {
        return new TrackId(TrackKind.PHYSICS_TARGET, formPath, rootBone, "");
    }

    public static TrackId ikControls(String formPath)
    {
        return new TrackId(TrackKind.IK_CONTROLS, formPath, "", "");
    }

    public static TrackId physicsControls(String formPath)
    {
        return new TrackId(TrackKind.PHYSICS_CONTROLS, formPath, "", "");
    }

    public static TrackId windControls(String formPath)
    {
        return new TrackId(TrackKind.WIND_CONTROLS, formPath, "", "");
    }

    public boolean is(TrackKind kind)
    {
        return this.kind == kind;
    }

    public String material()
    {
        return MATERIAL_DEFAULT.equals(this.subject) ? "" : this.subject;
    }

    public String subjectPath()
    {
        return prefix(this.formPath, this.subject);
    }

    public String toKey()
    {
        return prefix(this.formPath, switch (this.kind)
        {
            case PROPERTY -> this.subject;
            case BONE -> BONE_PREFIX + this.subject;
            case BONE_CONSTRAINT -> CONSTRAINT_PREFIX + this.subject;
            case MATERIAL_TEXTURE -> MATERIAL_TEXTURE_PREFIX + this.subject;
            case MATERIAL_PROP -> MATERIAL_PROP_PREFIX + (this.subject.isEmpty() ? MATERIAL_DEFAULT : this.subject) + "." + this.property;
            case IK_TARGET -> IK_TARGETS + FormUtils.PATH_SEPARATOR + this.subject;
            case POLE_TARGET -> POLE_TARGETS + FormUtils.PATH_SEPARATOR + this.subject;
            case PHYSICS_TARGET -> PHYSICS_TARGETS + FormUtils.PATH_SEPARATOR + this.subject;
            case IK_CONTROLS, PHYSICS_CONTROLS, WIND_CONTROLS -> this.kind.key;
        });
    }

    public String label()
    {
        return switch (this.kind)
        {
            case PROPERTY -> this.subject;
            case BONE -> this.subject;
            case BONE_CONSTRAINT -> this.subject + FormUtils.PATH_SEPARATOR + "constraints";
            case MATERIAL_TEXTURE -> this.subject;
            case MATERIAL_PROP -> (this.subject.isEmpty() ? MATERIAL_DEFAULT : this.subject) + "." + this.property;
            case IK_TARGET -> "ik" + FormUtils.PATH_SEPARATOR + this.subject;
            case POLE_TARGET -> "pole" + FormUtils.PATH_SEPARATOR + this.subject;
            case PHYSICS_TARGET -> "physics" + FormUtils.PATH_SEPARATOR + this.subject;
            case IK_CONTROLS, PHYSICS_CONTROLS, WIND_CONTROLS -> this.kind.key;
        };
    }

    @Override
    public String toString()
    {
        return this.toKey();
    }

    private static String prefix(String formPath, String rest)
    {
        return formPath.isEmpty() ? rest : formPath + FormUtils.PATH_SEPARATOR + rest;
    }

    public static TrackId parse(String id)
    {
        if (id == null || id.isEmpty())
        {
            return null;
        }

        int split = formPathLength(id);
        String formPath = split == 0 ? "" : id.substring(0, split - 1);
        String rest = id.substring(split);

        if (rest.isEmpty())
        {
            return null;
        }

        if (rest.startsWith(BONE_PREFIX))
        {
            return bone(formPath, rest.substring(BONE_PREFIX.length()));
        }

        if (rest.startsWith(CONSTRAINT_PREFIX))
        {
            return boneConstraint(formPath, rest.substring(CONSTRAINT_PREFIX.length()));
        }

        if (rest.startsWith(MATERIAL_TEXTURE_PREFIX))
        {
            return materialTexture(formPath, rest.substring(MATERIAL_TEXTURE_PREFIX.length()));
        }

        if (rest.startsWith(MATERIAL_PROP_PREFIX))
        {
            return parseMaterialProp(formPath, rest.substring(MATERIAL_PROP_PREFIX.length()));
        }

        TrackId target = parseTarget(formPath, rest, IK_TARGETS, TrackKind.IK_TARGET);

        if (target == null)
        {
            target = parseTarget(formPath, rest, POLE_TARGETS, TrackKind.POLE_TARGET);
        }

        if (target == null)
        {
            target = parseTarget(formPath, rest, PHYSICS_TARGETS, TrackKind.PHYSICS_TARGET);
        }

        if (target != null)
        {
            return target;
        }

        for (TrackKind kind : TrackKind.values())
        {
            if (kind.isWholeForm() && rest.equals(kind.key))
            {
                return new TrackId(kind, formPath, "", "");
            }
        }

        return property(formPath, rest);
    }

    public static TrackKind kindOf(String id)
    {
        TrackId track = parse(id);

        return track == null ? null : track.kind();
    }

    public static TrackId parse(String id, TrackKind kind)
    {
        TrackId track = parse(id);

        return track != null && track.kind() == kind ? track : null;
    }

    private static int formPathLength(String id)
    {
        int length = 0;

        while (true)
        {
            int separator = id.indexOf(FormUtils.PATH_SEPARATOR, length);

            if (separator < 0 || separator == length || !isAddress(id, length, separator))
            {
                return length;
            }

            length = separator + 1;
        }
    }

    private static boolean isAddress(String id, int from, int to)
    {
        String segment = id.substring(from, to);

        if (StableIds.isStableId(segment))
        {
            return true;
        }

        for (int i = 0; i < segment.length(); i++)
        {
            if (!Character.isDigit(segment.charAt(i)))
            {
                return false;
            }
        }

        return true;
    }

    private static TrackId parseTarget(String formPath, String rest, String namespace, TrackKind kind)
    {
        if (!rest.startsWith(namespace))
        {
            return null;
        }

        String subject = rest.substring(namespace.length());

        if (subject.startsWith(FormUtils.PATH_SEPARATOR))
        {
            subject = subject.substring(FormUtils.PATH_SEPARATOR.length());
        }

        return new TrackId(kind, formPath, subject, "");
    }

    private static TrackId parseMaterialProp(String formPath, String rest)
    {
        for (String property : MATERIAL_PROPS_ALL)
        {
            if (rest.endsWith("." + property))
            {
                String material = rest.substring(0, rest.length() - property.length() - 1);

                if (material.isEmpty())
                {
                    return null;
                }

                return materialProp(formPath, MATERIAL_DEFAULT.equals(material) ? "" : material, property);
            }
        }

        return null;
    }
}

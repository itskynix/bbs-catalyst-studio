package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.graphics.texture.SkinDownloader;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CineMultiActorEngine
{
    private static final Pattern CALL = Pattern.compile("^([A-Za-z][A-Za-z0-9]*)\\s*\\((.*)\\)$");
    private static final int STEP_TICKS = CineMovementEngine.STEP_TICKS;

    private CineMultiActorEngine()
    {}

    public record ActorCommand(String name, List<String> args)
    {}

    public static Replay findActor(Film film, String nickname)
    {
        if (film == null || nickname == null || nickname.isBlank())
        {
            return null;
        }

        String query = nickname.trim();
        List<Replay> actors = film.replays.getList();

        if (query.matches("#\\d+"))
        {
            try
            {
                int index = Integer.parseInt(query.substring(1));

                return index >= 0 && index < actors.size() ? actors.get(index) : null;
            }
            catch (NumberFormatException ignored)
            {
                return null;
            }
        }

        String needle = query.toLowerCase(Locale.ROOT);

        for (Replay replay : actors)
        {
            if (matches(replay, needle, false))
            {
                return replay;
            }
        }

        Replay partial = null;

        for (Replay replay : actors)
        {
            if (matches(replay, needle, true))
            {
                if (partial != null)
                {
                    return null;
                }

                partial = replay;
            }
        }

        return partial;
    }

    private static boolean matches(Replay replay, String needle, boolean partial)
    {
        String label = replay.label.get().toLowerCase(Locale.ROOT);
        String id = replay.getId().toLowerCase(Locale.ROOT);

        return partial
            ? (!label.isEmpty() && label.contains(needle)) || (!id.isEmpty() && id.contains(needle))
            : label.equals(needle) || id.equals(needle);
    }

    public static Replay spawnActor(Film film, Replay template, String nickname, String skinOrModel,
                                    double x, double y, double z, float yaw, boolean absolute, int tick)
    {
        if (film == null || nickname == null || nickname.isBlank())
        {
            return null;
        }

        double[] target = absolute ? new double[] {x, y, z} : relativeTo(template, x, y, z, tick);

        Replay existing = findActor(film, nickname);

        if (existing != null)
        {
            double ex = target[0];
            double ey = target[1];
            double ez = target[2];

            BaseValue.edit(existing, values ->
            {
                CineMovementEngine.setPosition(existing, tick, ex, ey, ez);
                CineMovementEngine.turnTo(existing, tick, yaw, 1, "linear");

                String label = existing.label.get();

                if (label == null || label.isBlank())
                {
                    existing.label.set(nickname.trim());
                }
            });

            return existing;
        }

        Form form = template == null || template.form.get() == null ? playerForm(skinOrModel, nickname) : FormUtils.copy(template.form.get());

        String character = CineCharacterRegistry.specName(skinOrModel);

        if (character != null)
        {
            form = CineCharacterRegistry.loadForm(character);
        }
        else if (CineMobCatalog.specName(skinOrModel) != null || CineMobCatalog.isKnownMob(skinOrModel))
        {
            form = CineMobCatalog.createForm(skinOrModel);
        }
        else if (template != null && skinOrModel != null && !skinOrModel.isBlank())
        {
            form = playerForm(skinOrModel, nickname);
        }
        Form chosenForm = form;

        Replay replay = film.replays.addReplay();

        BaseValue.edit(replay, values ->
        {
            replay.category.set("");
            replay.label.set(nickname.trim());
            replay.enabled.set(true);
            replay.form.set(chosenForm);
            CineMovementEngine.setPosition(replay, tick, target[0], target[1], target[2]);
            CineMovementEngine.turnTo(replay, tick, yaw, 1, "linear");
        });

        return replay;
    }

    private static double[] relativeTo(Replay template, double x, double y, double z, int tick)
    {
        double[] base = template == null ? new double[] {0D, 0D, 0D} : getActorPos(template, tick);

        return new double[] {
            base[0] + x,
            Double.isNaN(y) ? Double.NaN : base[1] + y,
            base[2] + z
        };
    }

    private static Form playerForm(String skinOrModel, String nickname)
    {
        ModelForm form = new ModelForm();
        form.model.set("player/steve");

        if (skinOrModel == null || skinOrModel.isBlank())
        {
            SkinDownloader.SkinResult local = SkinDownloader.findLocalSkin(nickname);

            if (local != null)
            {
                form.model.set(local.getModelName());
                form.texture.set(local.textureLink);
            }

            return form;
        }

        String value = skinOrModel.trim();
        String lower = value.toLowerCase(Locale.ROOT);

        if (lower.equals("alex") || lower.equals("player/alex"))
        {
            form.model.set("player/alex");
            SkinDownloader.SkinResult local = SkinDownloader.findLocalSkin(nickname);
            if (local != null) form.texture.set(local.textureLink);
        }
        else if (lower.equals("steve") || lower.equals("player/steve"))
        {
            form.model.set("player/steve");
            SkinDownloader.SkinResult local = SkinDownloader.findLocalSkin(nickname);
            if (local != null) form.texture.set(local.textureLink);
        }
        else
        {
            SkinDownloader.SkinResult local = SkinDownloader.findLocalSkin(value);

            if (local != null)
            {
                form.model.set(local.getModelName());
                form.texture.set(local.textureLink);
            }
            else
            {
                Link link = Link.create(value);

                if (link != null)
                {
                    form.texture.set(link);
                    if (link.path.toLowerCase(Locale.ROOT).contains("/alex/")) form.model.set("player/alex");
                    else if (link.path.toLowerCase(Locale.ROOT).contains("/steve/")) form.model.set("player/steve");
                }
            }
        }

        return form;
    }

    public static double[] getActorPos(Replay replay, int tick)
    {
        if (replay == null)
        {
            return new double[] {0D, 0D, 0D};
        }

        double[] p = CineMovementEngine.position(replay, tick);

        return new double[] {p[0], p[1], p[2]};
    }

    public static double getActorYaw(Replay replay, int tick)
    {
        if (replay == null)
        {
            return 0D;
        }

        return CineMovementEngine.position(replay, tick)[3];
    }

    public static ActorCommand parse(String expression)
    {
        if (expression == null)
        {
            throw new IllegalArgumentException("Actor command is empty.");
        }

        Matcher matcher = CALL.matcher(expression.trim());

        if (!matcher.matches())
        {
            throw new IllegalArgumentException("Expected an actor command such as spawnActor(\"name\").");
        }

        String name = matcher.group(1).toLowerCase(Locale.ROOT);
        List<String> args = splitArgs(matcher.group(2));
        validate(name, args);

        return new ActorCommand(name, List.copyOf(args));
    }

    private static void validate(String name, List<String> args)
    {
        switch (name)
        {
            case "spawnactor":
            {
                require(args.size() >= 1 && args.size() <= 7, name,
                    "expects nickname [, skinOrModel] [, x, y, z [, yaw]] [, true|false]");
                int offset = args.size() > 1 && (isQuoted(args.get(1)) || !isNumber(args.get(1))) ? 2 : 1;
                int end = args.size();

                if (end > offset && isAbsoluteFlag(args.get(end - 1)))
                {
                    end--;
                }

                int count = end - offset;

                require(count == 0 || count == 3 || count == 4, name,
                    "expects nickname [, skinOrModel] [, x, y, z [, yaw]] [, true|false]");
                numberArgs(args, offset, end, "spawnActor");

                String character = offset == 2 ? CineCharacterRegistry.specName(unquote(args.get(1))) : null;

                if (character != null)
                {
                    require(CineCharacterRegistry.exists(character), name,
                        "character '" + character + "' is not saved (Characters section -> Save Selected, or remove \"char:\")");
                }
                return;
            }
            case "actorlabel":
            case "faceactor":
            case "walktoactor":
            case "followactor":
            case "actorinteract":
            case "actorswap":
            case "actoralign":
                break;
            case "actorvisible":
                require(args.size() == 1 && (args.get(0).equalsIgnoreCase("true") || args.get(0).equalsIgnoreCase("false")), name,
                    "expects true or false");
                return;
            case "actorscale":
                require(args.size() == 1, name, "expects a scale");
                numberArgs(args, 0, name);
                require(number(args.get(0)) > 0D, name, "scale must be greater than zero");
                return;
            case "actoraction":
                require(args.size() == 1 || args.size() == 2, name, "expects an action [, duration]");
                require(List.of("swing", "swingoff", "sneak", "unsneak", "sprint", "unsprint", "hurt", "jump").contains(unquote(args.get(0)).toLowerCase(Locale.ROOT)), name,
                    "unknown action");
                if (args.size() == 2) positiveInt(args.get(1), name);
                return;
            default:
                throw new IllegalArgumentException("Unknown actor command '" + name + "'.");
        }

        require(!args.isEmpty(), name, "expects arguments");

        switch (name)
        {
            case "actorlabel", "actorswap":
                require(args.size() == 1, name, "expects one nickname");
                break;
            case "faceactor":
                require(args.size() >= 1 && args.size() <= 3, name, "expects nickname [, duration] [, easing]");
                if (args.size() >= 2 && isNumber(unquote(args.get(1)))) positiveInt(args.get(1), name);
                if (args.size() == 3) requireEasing(args.get(2), name);
                break;
            case "walktoactor":
                require(args.size() >= 1 && args.size() <= 4, name, "expects nickname [, stopDistance [, speed]] [, easing]");
                if (args.size() >= 2 && isNumber(unquote(args.get(1)))) nonNegativeNumber(args.get(1), name);
                if (args.size() >= 3 && isNumber(unquote(args.get(2)))) positiveNumber(args.get(2), name);
                if (args.size() == 4) requireEasing(args.get(3), name);
                else if (args.size() == 3 && !isNumber(unquote(args.get(2)))) requireEasing(args.get(2), name);
                break;
            case "followactor":
                require(args.size() <= 4, name, "expects nickname [, distance [, duration [, speed]]]");
                if (args.size() >= 2) nonNegativeNumber(args.get(1), name);
                if (args.size() >= 3) positiveInt(args.get(2), name);
                if (args.size() == 4) positiveNumber(args.get(3), name);
                break;
            case "actorinteract":
                require(args.size() >= 2 && args.size() <= 4, name, "expects nickname, interaction [, duration] [, easing]");
                require(List.of("handshake", "hug", "push", "punch", "highfive", "tap", "clash").contains(unquote(args.get(1)).toLowerCase(Locale.ROOT)), name,
                    "unknown interaction");
                if (args.size() >= 3 && isNumber(unquote(args.get(2)))) positiveInt(args.get(2), name);
                if (args.size() == 4) requireEasing(args.get(3), name);
                else if (args.size() == 3 && !isNumber(unquote(args.get(2)))) requireEasing(args.get(2), name);
                break;
            case "actoralign":
                require(args.size() >= 2 && args.size() <= 4, name, "expects nickname, front|back|left|right [, distance] [, easing]");
                require(List.of("front", "back", "left", "right").contains(unquote(args.get(1)).toLowerCase(Locale.ROOT)), name,
                    "direction must be front, back, left, or right");
                if (args.size() >= 3 && isNumber(unquote(args.get(2)))) positiveNumber(args.get(2), name);
                if (args.size() == 4) requireEasing(args.get(3), name);
                else if (args.size() == 3 && !isNumber(unquote(args.get(2)))) requireEasing(args.get(2), name);
                break;
        }
    }

    public static String apply(Replay activeReplay, Film film, ActorCommand action, int tick)
    {
        if (action == null)
        {
            return "Actor command is empty.";
        }
        if (film == null)
        {
            return "No film is available.";
        }
        if (activeReplay == null && !action.name.equals("spawnactor"))
        {
            return "No active actor is selected.";
        }

        try
        {
            List<String> a = action.args;

            switch (action.name)
            {
                case "spawnactor":
                {
                    String nick = unquote(a.get(0));
                    boolean hasSkin = a.size() > 1 && (isQuoted(a.get(1)) || !isNumber(a.get(1)));
                    String skin = hasSkin ? unquote(a.get(1)) : null;
                    int offset = hasSkin ? 2 : 1;
                    Replay template = activeReplay;
                    boolean hasCoords = a.size() >= offset + 3;
                    boolean absolute = false;
                    double x;
                    double y;
                    double z;
                    float yaw = 0F;

                    if (hasCoords)
                    {
                        x = number(a.get(offset));
                        y = number(a.get(offset + 1));
                        z = number(a.get(offset + 2));

                        int cursor = offset + 3;

                        if (a.size() > cursor && isNumber(a.get(cursor)))
                        {
                            yaw = (float) number(a.get(cursor));
                            cursor++;
                        }

                        if (a.size() > cursor && isAbsoluteFlag(a.get(cursor)))
                        {
                            absolute = isAbsolute(a.get(cursor));
                        }
                    }
                    else if (template != null)
                    {
                        double[] base = getActorPos(template, tick);
                        double baseYaw = getActorYaw(template, tick);
                        double rad = Math.toRadians(baseYaw);

                        x = base[0] - Math.sin(rad) * 2D;
                        y = Double.NaN;
                        z = base[2] + Math.cos(rad) * 2D;
                        yaw = (float) (baseYaw + 180D);
                        absolute = true;
                    }
                    else
                    {
                        x = 0D;
                        y = Double.NaN;
                        z = 0D;
                        yaw = 0F;
                        absolute = true;
                    }

                    Replay created = spawnActor(film, template, nick, skin, x, y, z, yaw, absolute, tick);

                    return created == null ? "Could not create actor '" + nick + "'." : "Actor '" + nick + "' is ready.";
                }
                case "actorlabel":
                    BaseValue.edit(activeReplay, values -> activeReplay.label.set(unquote(a.get(0))));
                    return "Actor label set to '" + unquote(a.get(0)) + "'.";
                case "actorvisible":
                    return setVisible(activeReplay, Boolean.parseBoolean(a.get(0)), tick);
                case "actorscale":
                    return setScale(activeReplay, (float) number(a.get(0)), tick);
                case "actoralign":
                    return align(activeReplay, film, unquote(a.get(0)), unquote(a.get(1)),
                        a.size() > 2 && isNumber(unquote(a.get(2))) ? number(a.get(2)) : 1D,
                        lastEasing(a, "linear"), tick);
                case "faceactor":
                {
                    boolean easingOnly = a.size() > 1 && !isNumber(unquote(a.get(1)));
                    int duration = !easingOnly && a.size() > 1 ? Integer.parseInt(a.get(1)) : 1;
                    String ease = easingOnly ? unquote(a.get(1)) : lastEasing(a, "sine_inout");

                    return face(activeReplay, film, unquote(a.get(0)), duration, ease, tick);
                }
                case "walktoactor":
                    return walkTo(activeReplay, film, unquote(a.get(0)),
                        a.size() > 1 && isNumber(unquote(a.get(1))) ? number(a.get(1)) : 1D,
                        a.size() > 2 && isNumber(unquote(a.get(2))) ? number(a.get(2)) : CineMovementEngine.WALK_SPEED,
                        lastEasing(a, "linear"), tick);
                case "followactor":
                    return follow(activeReplay, film, unquote(a.get(0)), a.size() > 1 ? number(a.get(1)) : 1.2D,
                        a.size() > 2 ? Integer.parseInt(a.get(2)) : 40,
                        a.size() > 3 ? number(a.get(3)) : CineMovementEngine.WALK_SPEED, tick);
                case "actorinteract":
                    return interact(activeReplay, film, unquote(a.get(0)), unquote(a.get(1)),
                        a.size() > 2 && isNumber(unquote(a.get(2))) ? Integer.parseInt(a.get(2)) : 20,
                        lastEasing(a, "linear"), tick);
                case "actorswap":
                    return swap(activeReplay, film, unquote(a.get(0)), tick);
                case "actoraction":
                    return actorAction(activeReplay, unquote(a.get(0)), a.size() > 1 ? Integer.parseInt(a.get(1)) : 10, tick);
                default:
                    return "Unknown actor command '" + action.name + "'.";
            }
        }
        catch (RuntimeException error)
        {
            return "Actor command failed: " + (error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage());
        }
    }

    private static String setVisible(Replay replay, boolean visible, int tick)
    {
        Form form = replay.form.get();

        if (form == null)
        {
            return "The active actor has no form to show or hide.";
        }

        KeyframeChannel<Boolean> channel = propertyChannel(replay, form, "visible");

        if (channel == null)
        {
            return "The active form does not support visibility keyframes.";
        }

        BaseValue.edit(replay, values -> insert(channel, tick, visible, Interpolations.LINEAR));

        return "Actor visibility keyframed.";
    }

    private static String setScale(Replay replay, float scale, int tick)
    {
        Form form = replay.form.get();

        if (form == null)
        {
            return "The active actor has no form to scale.";
        }

        KeyframeChannel<Transform> channel = propertyChannel(replay, form, "transform");

        if (channel == null)
        {
            return "The active form does not support transform keyframes.";
        }

        Transform transform = new Transform();
        transform.fromData(form.transform.get().toData());
        transform.scale.set(scale, scale, scale);
        BaseValue.edit(replay, values -> insert(channel, tick, transform, Interpolations.LINEAR));

        return "Actor scale keyframed.";
    }

    private static String align(Replay replay, Film film, String targetName, String direction, double distance, String easing, int tick)
    {
        Replay target = target(film, targetName, replay);

        if (target == null)
        {
            return "Could not find actor '" + targetName + "'.";
        }

        double[] targetPos = getActorPos(target, tick);
        double yaw = getActorYaw(target, tick);
        double radians = Math.toRadians(yaw);
        double fx = -Math.sin(radians);
        double fz = Math.cos(radians);
        double rx = Math.cos(radians);
        double rz = Math.sin(radians);
        double x = targetPos[0];
        double z = targetPos[2];

        switch (direction.toLowerCase(Locale.ROOT))
        {
            case "front": x += fx * distance; z += fz * distance; break;
            case "back": x -= fx * distance; z -= fz * distance; break;
            case "left": x -= rx * distance; z -= rz * distance; break;
            case "right": x += rx * distance; z += rz * distance; break;
            default: return "Unknown alignment direction '" + direction + "'.";
        }

        CineMovementEngine.setPosition(replay, tick, x, targetPos[1], z);

        double faceYaw = yawTo(x, z, targetPos[0], targetPos[2]);
        CineMovementEngine.turnTo(replay, tick, faceYaw, 1, easing);

        return "Actor aligned " + direction + " of '" + target.getName() + "'.";
    }

    private static String face(Replay replay, Film film, String targetName, int duration, String easing, int tick)
    {
        Replay target = target(film, targetName, replay);

        if (target == null)
        {
            return "Could not find actor '" + targetName + "'.";
        }

        double[] from = getActorPos(replay, tick);
        double[] to = getActorPos(target, tick);
        CineMovementEngine.turnTo(replay, tick, yawTo(from[0], from[2], to[0], to[2]), duration, easing);

        return "Actor is facing '" + target.getName() + "'.";
    }

    private static String walkTo(Replay replay, Film film, String targetName, double stopDistance, double speed, String easing, int tick)
    {
        Replay target = target(film, targetName, replay);

        if (target == null)
        {
            return "Could not find actor '" + targetName + "'.";
        }

        double[] from = getActorPos(replay, tick);
        double[] to = getActorPos(target, tick);
        double dx = to[0] - from[0];
        double dz = to[2] - from[2];
        double length = Math.sqrt(dx * dx + dz * dz);
        double distance = Math.max(0D, length - stopDistance);

        if (distance <= 0.001D)
        {
            CineMovementEngine.turnTo(replay, tick, yawTo(from[0], from[2], to[0], to[2]), 1, easing);
            return "Actor is already within stopping distance.";
        }

        int duration = Math.max(1, (int) Math.ceil(distance / speed));
        float end = CineMovementEngine.walkTo(replay, tick, from[0] + dx / length * distance, from[2] + dz / length * distance, duration, easing);
        CineMovementEngine.turnTo(replay, end, yawTo(from[0], from[2], to[0], to[2]), 1, easing);

        return "Actor walked toward '" + target.getName() + "'.";
    }

    private static String follow(Replay replay, Film film, String targetName, double distance, int duration, double speed, int tick)
    {
        Replay target = target(film, targetName, replay);

        if (target == null)
        {
            return "Could not find actor '" + targetName + "'.";
        }

        double[] current = getActorPos(replay, tick);
        int elapsed = 0;

        while (elapsed <= duration)
        {
            int sample = Math.min(duration, elapsed);
            double[] targetPos = getActorPos(target, tick + sample);
            double dx = targetPos[0] - current[0];
            double dz = targetPos[2] - current[2];
            double length = Math.sqrt(dx * dx + dz * dz);

            if (length > 0.001D)
            {
                double wanted = Math.max(0D, length - distance);
                double step = Math.min(wanted, speed * Math.max(1, STEP_TICKS));
                double x = current[0] + dx / length * step;
                double z = current[2] + dz / length * step;
                int at = tick + sample;

                CineMovementEngine.setPosition(replay, at, x, targetPos[1], z);
                CineMovementEngine.turnTo(replay, at, yawTo(x, z, targetPos[0], targetPos[2]), 1, "linear");
                current = new double[] {x, targetPos[1], z};
            }

            if (sample >= duration)
            {
                break;
            }

            elapsed = Math.min(duration, elapsed + STEP_TICKS);
        }

        return "Actor follows '" + target.getName() + "' for " + duration + " ticks.";
    }

    private static String interact(Replay replay, Film film, String targetName, String interaction, int duration, String easing, int tick)
    {
        Replay target = target(film, targetName, replay);

        if (target == null)
        {
            return "Could not find actor '" + targetName + "'.";
        }

        double[] a = getActorPos(replay, tick);
        double[] b = getActorPos(target, tick);
        double dx = b[0] - a[0];
        double dz = b[2] - a[2];
        double length = Math.max(0.001D, Math.sqrt(dx * dx + dz * dz));
        double centerX = (a[0] + b[0]) / 2D;
        double centerZ = (a[2] + b[2]) / 2D;
        double contact = interaction.equalsIgnoreCase("hug") ? 0.45D : 0.7D;
        double separation = contact / 2D;
        double ax = centerX - dx / length * separation;
        double az = centerZ - dz / length * separation;
        double bx = centerX + dx / length * separation;
        double bz = centerZ + dz / length * separation;
        double yawA = yawTo(ax, az, bx, bz);
        double yawB = yawTo(bx, bz, ax, az);

        CineMovementEngine.setPosition(replay, tick, ax, a[1], az);
        CineMovementEngine.setPosition(target, tick, bx, b[1], bz);
        CineMovementEngine.turnTo(replay, tick, yawA, 1, easing);
        CineMovementEngine.turnTo(target, tick, yawB, 1, easing);
        interactionPose(replay, interaction, tick, duration, false);
        interactionPose(target, interaction, tick, duration, true);

        if (interaction.equalsIgnoreCase("push") || interaction.equalsIgnoreCase("punch"))
        {
            double recoil = interaction.equalsIgnoreCase("punch") ? 0.45D : 0.8D;
            CineMovementEngine.setPosition(target, tick + 1, bx + dx / length * recoil, b[1], bz + dz / length * recoil);
            BaseValue.edit(target, values ->
            {
                insert(target.keyframes.damage, tick + 1, 1D, Interpolations.LINEAR);
                insert(target.keyframes.fall, tick + 1, 1D, Interpolations.LINEAR);
                insert(target.keyframes.fall, tick + Math.max(2, duration / 2), 0D, Interpolations.LINEAR);
                insert(target.keyframes.damage, tick + Math.max(2, duration / 2), 0D, Interpolations.LINEAR);
            });
        }

        return "Actors performed " + interaction.toLowerCase(Locale.ROOT) + " at contact range.";
    }

    private static void interactionPose(Replay replay, String interaction, int tick, int duration, boolean target)
    {
        Pose pose = new Pose();
        String kind = interaction.toLowerCase(Locale.ROOT);
        float arm = target ? -0.75F : -0.75F;

        switch (kind)
        {
            case "handshake":
            case "highfive":
                pose.getOrCreate("right_arm").rotate.x = arm;
                pose.getOrCreate("right_arm").rotate.z = kind.equals("highfive") ? -0.65F : -0.2F;
                break;
            case "hug":
                pose.getOrCreate("right_arm").rotate.x = -1.05F;
                pose.getOrCreate("left_arm").rotate.x = -1.05F;
                pose.getOrCreate("right_arm").rotate.z = -0.45F;
                pose.getOrCreate("left_arm").rotate.z = 0.45F;
                break;
            case "push":
                pose.getOrCreate("right_arm").rotate.x = -1.2F;
                pose.getOrCreate("right_arm").rotate.z = -0.25F;
                break;
            case "punch":
            case "clash":
                pose.getOrCreate("right_arm").rotate.x = -1.35F;
                break;
            case "tap":
                pose.getOrCreate("right_arm").rotate.x = -0.65F;
                break;
        }

        KeyframeChannel<Pose> channel = CineMovementEngine.poseChannel(replay, true);

        if (channel != null)
        {
            BaseValue.edit(replay, values ->
            {
                insert(channel, tick, pose, Interpolations.SINE_INOUT);
                insert(channel, tick + Math.max(1, duration), new Pose(), Interpolations.SINE_INOUT);
            });
        }
    }

    private static String swap(Replay replay, Film film, String targetName, int tick)
    {
        Replay target = target(film, targetName, replay);

        if (target == null)
        {
            return "Could not find actor '" + targetName + "'.";
        }

        double[] a = getActorPos(replay, tick);
        double[] b = getActorPos(target, tick);
        double yawA = getActorYaw(replay, tick);
        double yawB = getActorYaw(target, tick);

        CineMovementEngine.setPosition(replay, tick, b[0], b[1], b[2]);
        CineMovementEngine.setPosition(target, tick, a[0], a[1], a[2]);
        CineMovementEngine.turnTo(replay, tick, yawB, 1, "linear");
        CineMovementEngine.turnTo(target, tick, yawA, 1, "linear");

        return "Actor positions swapped with '" + target.getName() + "'.";
    }

    private static String actorAction(Replay replay, String action, int duration, int tick)
    {
        String name = action.toLowerCase(Locale.ROOT);
        int end = tick + Math.max(1, duration);

        switch (name)
        {
            case "sneak":
                BaseValue.edit(replay, values -> insert(replay.keyframes.sneaking, tick, 1D, Interpolations.LINEAR));
                return "Actor starts sneaking.";
            case "unsneak":
                BaseValue.edit(replay, values -> insert(replay.keyframes.sneaking, tick, 0D, Interpolations.LINEAR));
                return "Actor stops sneaking.";
            case "sprint":
                BaseValue.edit(replay, values -> insert(replay.keyframes.sprinting, tick, 1D, Interpolations.LINEAR));
                return "Actor starts sprinting.";
            case "unsprint":
                BaseValue.edit(replay, values -> insert(replay.keyframes.sprinting, tick, 0D, Interpolations.LINEAR));
                return "Actor stops sprinting.";
            case "hurt":
                BaseValue.edit(replay, values ->
                {
                    insert(replay.keyframes.damage, tick, 1D, Interpolations.LINEAR);
                    insert(replay.keyframes.damage, end, 0D, Interpolations.LINEAR);
                    insert(replay.keyframes.fall, tick, 1D, Interpolations.LINEAR);
                    insert(replay.keyframes.fall, end, 0D, Interpolations.LINEAR);
                });
                return "Actor hurt reaction keyframed.";
            case "jump":
            {
                double[] p = getActorPos(replay, tick);
                double height = Math.max(0.2D, Math.min(1.5D, duration * 0.06D));
                CineMovementEngine.setPosition(replay, tick, p[0], p[1], p[2]);
                CineMovementEngine.setPosition(replay, tick + Math.max(1, duration / 2), p[0], p[1] + height, p[2]);
                CineMovementEngine.setPosition(replay, end, p[0], p[1], p[2]);
                return "Actor jump keyframed.";
            }
            case "swing":
            case "swingoff":
            {
                KeyframeChannel<Pose> channel = CineMovementEngine.poseChannel(replay, true);

                if (channel == null)
                {
                    return "The active form does not support pose keyframes.";
                }

                Pose pose = new Pose();
                String arm = name.equals("swingoff") ? "left_arm" : "right_arm";
                pose.getOrCreate(arm).rotate.x = -1.25F;
                BaseValue.edit(replay, values ->
                {
                    insert(channel, tick, pose, Interpolations.SINE_INOUT);
                    insert(channel, end, new Pose(), Interpolations.SINE_INOUT);
                });
                return "Actor swing keyframed.";
            }
            default:
                return "Unknown actor action '" + action + "'.";
        }
    }

    private static Replay target(Film film, String nickname, Replay active)
    {
        Replay target = findActor(film, nickname);

        return target == active ? null : target;
    }

    private static double yawTo(double fromX, double fromZ, double toX, double toZ)
    {
        return Math.toDegrees(Math.atan2(-(toX - fromX), toZ - fromZ));
    }

    @SuppressWarnings("unchecked")
    private static <T> KeyframeChannel<T> propertyChannel(Replay replay, Form form, String property)
    {
        String path = FormUtils.getPath(form);

        return (KeyframeChannel<T>) replay.properties.getOrCreate(form, TrackId.property(path, property));
    }

    private static <T> void insert(KeyframeChannel<T> channel, float tick, T value, IInterp interpolation)
    {
        int index = channel.insert(tick, value);

        if (index >= 0 && index < channel.getKeyframes().size())
        {
            channel.get(index).getInterpolation().setInterp(interpolation);
        }
    }

    private static <T> void insert(KeyframeChannel<T> channel, int tick, T value, IInterp interpolation)
    {
        insert(channel, (float) tick, value, interpolation);
    }

    private static List<String> splitArgs(String source)
    {
        List<String> args = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        char quote = 0;
        boolean escaped = false;
        int depth = 0;

        for (int i = 0; i < source.length(); i++)
        {
            char c = source.charAt(i);

            if (escaped)
            {
                current.append(c);
                escaped = false;
            }
            else if (c == '\\' && quote != 0)
            {
                current.append(c);
                escaped = true;
            }
            else if (quote != 0)
            {
                current.append(c);

                if (c == quote)
                {
                    quote = 0;
                }
            }
            else if (c == '"' || c == '\'')
            {
                quote = c;
                current.append(c);
            }
            else if (c == '(')
            {
                depth++;
                current.append(c);
            }
            else if (c == ')')
            {
                depth--;
                current.append(c);
            }
            else if (c == ',' && depth == 0)
            {
                args.add(current.toString().trim());
                current.setLength(0);
            }
            else
            {
                current.append(c);
            }
        }

        if (quote != 0 || depth != 0)
        {
            throw new IllegalArgumentException("Unclosed quote or parenthesis in actor command.");
        }

        if (!current.toString().isBlank() || !args.isEmpty())
        {
            args.add(current.toString().trim());
        }

        return args;
    }

    private static String unquote(String value)
    {
        String text = value == null ? "" : value.trim();

        if (text.length() >= 2 && ((text.charAt(0) == '"' && text.charAt(text.length() - 1) == '"')
            || (text.charAt(0) == '\'' && text.charAt(text.length() - 1) == '\'')))
        {
            return text.substring(1, text.length() - 1).replace("\\\"", "\"").replace("\\'", "'").replace("\\\\", "\\");
        }

        return text;
    }

    private static void numberArgs(List<String> args, int from, String command)
    {
        numberArgs(args, from, args.size(), command);
    }

    private static void numberArgs(List<String> args, int from, int to, String command)
    {
        for (int i = from; i < to; i++)
        {
            number(args.get(i));
        }
    }

    private static boolean isAbsoluteFlag(String value)
    {
        String text = flagText(value);

        return text.equals("true") || text.equals("false")
            || text.equals("abs") || text.equals("absolute")
            || text.equals("rel") || text.equals("relative");
    }

    private static boolean isAbsolute(String value)
    {
        String text = flagText(value);

        return text.equals("true") || text.equals("abs") || text.equals("absolute");
    }

    private static String flagText(String value)
    {
        String text = unquote(value).toLowerCase(Locale.ROOT).replace(" ", "");

        if (text.startsWith("abs=") || text.startsWith("absolute="))
        {
            text = unquote(text.substring(text.indexOf('=') + 1));
        }

        return text;
    }

    private static boolean isNumber(String value)
    {
        try
        {
            number(value);
            return true;
        }
        catch (IllegalArgumentException error)
        {
            return false;
        }
    }

    private static void requireEasing(String value, String command)
    {
        String raw = unquote(value).trim();

        if (!raw.isEmpty() && CineEasingSpec.isValid(raw)) return;

        throw new IllegalArgumentException("unknown easing '" + raw + "' in " + command);
    }

    private static String lastEasing(List<String> args, String fallback)
    {
        if (args.isEmpty()) return fallback;

        String last = unquote(args.get(args.size() - 1));

        return last.isBlank() || isNumber(last) ? fallback : last.toLowerCase(Locale.ROOT);
    }

    private static boolean isQuoted(String value)
    {
        String text = value == null ? "" : value.trim();

        return text.length() >= 2 && ((text.charAt(0) == '"' && text.charAt(text.length() - 1) == '"')
            || (text.charAt(0) == '\'' && text.charAt(text.length() - 1) == '\''));
    }

    private static double number(String value)
    {
        try
        {
            double result = Double.parseDouble(unquote(value));

            if (!Double.isFinite(result))
            {
                throw new NumberFormatException();
            }

            return result;
        }
        catch (NumberFormatException error)
        {
            throw new IllegalArgumentException("Expected a finite number, got '" + value + "'.");
        }
    }

    private static void positiveInt(String value, String command)
    {
        try
        {
            require(Integer.parseInt(unquote(value)) > 0, command, "duration must be greater than zero");
        }
        catch (NumberFormatException error)
        {
            throw new IllegalArgumentException(command + " expects an integer duration.");
        }
    }

    private static void positiveNumber(String value, String command)
    {
        require(number(value) > 0D, command, "value must be greater than zero");
    }

    private static void nonNegativeNumber(String value, String command)
    {
        require(number(value) >= 0D, command, "value cannot be negative");
    }

    private static void require(boolean condition, String command, String message)
    {
        if (!condition)
        {
            throw new IllegalArgumentException(command + " " + message + ".");
        }
    }
}

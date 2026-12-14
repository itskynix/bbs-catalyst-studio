package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class CineEasingSpec
{
    public static final CineEasingSpec DEFAULT = new CineEasingSpec(Interpolations.SINE_INOUT, null, null, null, null, null);

    private final IInterp interp;
    private final Double v1;
    private final Double v2;
    private final Double v3;
    private final Double v4;
    private final Float motionShift;

    public CineEasingSpec(IInterp interp, Double v1, Double v2, Double v3, Double v4, Float motionShift)
    {
        this.interp = interp == null ? Interpolations.SINE_INOUT : interp;
        this.v1 = v1;
        this.v2 = v2;
        this.v3 = v3;
        this.v4 = v4;
        this.motionShift = motionShift;
    }

    public static CineEasingSpec of(IInterp interp)
    {
        return new CineEasingSpec(interp, null, null, null, null, null);
    }

    public static IInterp resolveInterp(String name)
    {
        if (name == null || name.isBlank())
        {
            return null;
        }

        String normalized = normalizeName(name.trim());

        for (var entry : Interpolations.MAP.entrySet())
        {
            if (normalizeName(entry.getKey()).equals(normalized))
            {
                return entry.getValue();
            }
        }

        return null;
    }

    private static String normalizeName(String name)
    {
        String normalized = name.toLowerCase(Locale.ROOT).replace('-', '_');

        if (normalized.equals("const")) return "constant";
        if (normalized.equals("ease_in")) return "sine_in";
        if (normalized.equals("ease_out")) return "sine_out";
        if (normalized.equals("ease_in_out") || normalized.equals("ease_inout") || normalized.equals("smooth")) return "sine_inout";
        if (normalized.equals("bezier_cubic")) return "cubic_bezier";

        return normalized.replace("_in_out", "_inout");
    }

    public static float parseShift(String raw)
    {
        if (raw == null || raw.isBlank())
        {
            throw new IllegalArgumentException("motion shift must be a finite number");
        }

        String value = raw.trim();
        boolean percent = value.endsWith("%");

        if (percent)
        {
            value = value.substring(0, value.length() - 1).trim();
        }

        double parsed = parseFinite(value, "motion shift");

        if (percent || Math.abs(parsed) > 1D) parsed /= 100D;

        return (float) Math.max(-0.49D, Math.min(0.49D, parsed));
    }

    public static CineEasingSpec parse(String raw)
    {
        if (raw == null || raw.isBlank())
        {
            throw new IllegalArgumentException("easing name is required");
        }

        String text = raw.trim();

        if (text.length() > 1 && (text.charAt(0) == '"' || text.charAt(0) == '\''))
        {
            int end = text.indexOf(text.charAt(0), 1);

            if (end < 0)
            {
                throw new IllegalArgumentException("unclosed quote in easing");
            }

            String rest = text.substring(end + 1).trim();
            if (rest.startsWith(",")) rest = rest.substring(1).trim();
            text = (text.substring(1, end).trim() + " " + rest).trim();
        }

        int open = text.indexOf('(');
        int nameEnd = open < 0 ? firstSeparator(text) : open;
        String name = text.substring(0, nameEnd).trim();
        String argumentText = "";
        String trailing = open < 0 ? text.substring(nameEnd).trim() : "";
        if (trailing.startsWith(",")) trailing = trailing.substring(1).trim();

        if (open >= 0)
        {
            int close = matchingParen(text, open);

            if (close < 0)
            {
                throw new IllegalArgumentException("unclosed easing arguments");
            }

            argumentText = text.substring(open + 1, close).trim();
            trailing = text.substring(close + 1).trim();
            if (!trailing.isEmpty() && trailing.startsWith(",")) trailing = trailing.substring(1).trim();
        }

        IInterp interp = resolveInterp(name);

        if (interp == null)
        {
            throw new IllegalArgumentException("unknown easing '" + name + "'");
        }

        Double[] values = new Double[4];
        Float shift = null;
        int positional = 0;
        List<String> arguments = new ArrayList<>();

        if (!argumentText.isBlank())
        {
            arguments.addAll(splitArguments(argumentText));
        }
        if (!trailing.isBlank())
        {
            arguments.addAll(splitArguments(trailing.replaceAll("\\s*=\\s*", "=").replaceAll("[\\s,]+", ",")));
        }

        for (String argument : arguments)
        {
            String item = argument.trim();
            if (item.isEmpty()) continue;

            int equals = item.indexOf('=');

            if (equals >= 0)
            {
                String key = item.substring(0, equals).trim().toLowerCase(Locale.ROOT);
                String value = unquote(item.substring(equals + 1).trim());

                switch (key)
                {
                    case "shift", "motionshift", "speed" -> shift = parseShift(value);
                    case "v1" -> values[0] = parseFinite(value, key);
                    case "v2" -> values[1] = parseFinite(value, key);
                    case "v3" -> values[2] = parseFinite(value, key);
                    case "v4" -> values[3] = parseFinite(value, key);
                    default -> throw new IllegalArgumentException("unknown easing argument '" + key + "'");
                }
            }
            else
            {
                if (positional >= values.length)
                {
                    throw new IllegalArgumentException("easing accepts at most four positional arguments");
                }

                values[positional++] = parseFinite(unquote(item), "easing argument");
            }
        }

        return new CineEasingSpec(interp, values[0], values[1], values[2], values[3], shift);
    }

    public static boolean isValid(String raw)
    {
        if (raw == null || raw.isBlank()) return true;

        try
        {
            parse(raw);

            return true;
        }
        catch (IllegalArgumentException exception)
        {
            return false;
        }
    }

    public void applyTo(mchorse.bbs_mod.utils.interps.Interpolation interpolation)
    {
        interpolation.setInterp(this.interp);
        if (this.v1 != null) interpolation.setV1(this.v1);
        if (this.v2 != null) interpolation.setV2(this.v2);
        if (this.v3 != null) interpolation.setV3(this.v3);
        if (this.v4 != null) interpolation.setV4(this.v4);
    }

    public static CineEasingSpec parseOrDefault(String raw, CineEasingSpec fallback)
    {
        if (raw == null || raw.isBlank())
        {
            return fallback;
        }

        try
        {
            return parse(raw);
        }
        catch (IllegalArgumentException exception)
        {
            return fallback;
        }
    }

    private static int matchingParen(String text, int open)
    {
        int depth = 0;

        for (int i = open; i < text.length(); i++)
        {
            char character = text.charAt(i);
            if (character == '(') depth++;
            else if (character == ')' && --depth == 0) return i;
        }

        return -1;
    }

    private static int firstSeparator(String text)
    {
        for (int i = 0; i < text.length(); i++)
        {
            char character = text.charAt(i);
            if (Character.isWhitespace(character) || character == ',') return i;
        }

        return text.length();
    }

    private static String unquote(String value)
    {
        String text = value.trim();

        if (text.length() >= 2 && (text.charAt(0) == '"' || text.charAt(0) == '\'') && text.charAt(text.length() - 1) == text.charAt(0))
        {
            return text.substring(1, text.length() - 1).trim();
        }

        return text;
    }

    private static List<String> splitArguments(String text)
    {
        List<String> arguments = new ArrayList<>();
        int depth = 0;
        int start = 0;

        for (int i = 0; i < text.length(); i++)
        {
            char character = text.charAt(i);
            if (character == '(') depth++;
            else if (character == ')') depth--;
            else if (character == ',' && depth == 0)
            {
                arguments.add(text.substring(start, i));
                start = i + 1;
            }
        }

        arguments.add(text.substring(start));

        return arguments;
    }

    private static double parseFinite(String value, String label)
    {
        try
        {
            double number = Double.parseDouble(value.trim());
            if (!Double.isFinite(number)) throw new NumberFormatException();

            return number;
        }
        catch (NumberFormatException exception)
        {
            throw new IllegalArgumentException(label + " must be a finite number");
        }
    }

    public IInterp interp()
    {
        return this.interp;
    }

    public Double v1()
    {
        return this.v1;
    }

    public Double v2()
    {
        return this.v2;
    }

    public Double v3()
    {
        return this.v3;
    }

    public Double v4()
    {
        return this.v4;
    }

    public Float motionShift()
    {
        return this.motionShift;
    }

    public boolean hasArgs()
    {
        return this.v1 != null || this.v2 != null || this.v3 != null || this.v4 != null || this.motionShift != null;
    }

    public CineEasingSpec withMotionShift(Float shift)
    {
        return new CineEasingSpec(this.interp, this.v1, this.v2, this.v3, this.v4, shift);
    }

    public CineEasingSpec withArgs(Double v1, Double v2, Double v3, Double v4)
    {
        return new CineEasingSpec(this.interp, v1, v2, v3, v4, this.motionShift);
    }

    public void applyTo(Keyframe<?> keyframe)
    {
        keyframe.getInterpolation().setInterp(this.interp);
        if (this.v1 != null) keyframe.getInterpolation().setV1(this.v1);
        if (this.v2 != null) keyframe.getInterpolation().setV2(this.v2);
        if (this.v3 != null) keyframe.getInterpolation().setV3(this.v3);
        if (this.v4 != null) keyframe.getInterpolation().setV4(this.v4);
        if (this.motionShift != null && keyframe.supportsMotionShift()) keyframe.setMotionShift(this.motionShift);
    }
}

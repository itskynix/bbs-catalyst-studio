package mchorse.bbs_mod.cinebar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CineScriptTransform
{
    private static final Pattern TICK_LINE = Pattern.compile(
        "^(\\s*@tick\\s+)(-?\\d+)(.*)$",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern ANIM_CALL = Pattern.compile(
        "^(\\s*)(animate|animatePos|animateScale)(\\s*\\(\\s*\")([^\"]+)(\"\\s*,\\s*)([^,]+)(\\s*,\\s*)([^,]+)(\\s*,\\s*)([^)]+)(\\)\\s*)$",
        Pattern.CASE_INSENSITIVE
    );

    private CineScriptTransform()
    {}

    public record Result(String script, String summary) {}

    public static Result mirror(String script)
    {
        if (script == null || script.isBlank())
        {
            return new Result(script == null ? "" : script, "Mirror: bos script");
        }

        String[] lines = script.split("\\R", -1);
        int changed = 0;

        for (int i = 0; i < lines.length; i++)
        {
            Matcher matcher = ANIM_CALL.matcher(lines[i]);

            if (!matcher.matches()) continue;

            String fn = matcher.group(2).toLowerCase(Locale.ROOT);
            String bone = swapSides(matcher.group(4));

            Double x = parse(matcher.group(6));
            Double y = parse(matcher.group(8));
            Double z = parse(matcher.group(10));

            if (x == null || y == null || z == null) continue;

            if (fn.equals("animatepos"))
            {
                x = -x;
            }
            else if (fn.equals("animate"))
            {
                y = -y;
                z = -z;
            }

            lines[i] = matcher.group(1) + matcher.group(2) + matcher.group(3) + bone + matcher.group(5)
                + format(x) + matcher.group(7)
                + format(y) + matcher.group(9)
                + format(z) + matcher.group(11);

            changed++;
        }

        String summary = "Mirror: " + changed + " satir aynalandi (L<->R)";

        return new Result(String.join("\n", lines), summary);
    }

    public static Result reverse(String script)
    {
        if (script == null || script.isBlank())
        {
            return new Result(script == null ? "" : script, "Reverse: bos script");
        }

        String[] lines = script.split("\\R", -1);
        List<String> header = new ArrayList<>();
        List<Block> blocks = new ArrayList<>();
        Block current = null;
        boolean started = false;

        for (String line : lines)
        {
            Matcher matcher = TICK_LINE.matcher(line);

            if (matcher.matches())
            {
                started = true;
                current = new Block(
                    matcher.group(1),
                    Integer.parseInt(matcher.group(2)),
                    matcher.group(3) == null ? "" : matcher.group(3)
                );
                blocks.add(current);
                continue;
            }

            if (!started)
            {
                header.add(line);
            }
            else
            {
                current.lines.add(line);
            }
        }

        if (blocks.isEmpty())
        {
            return new Result(script, "Reverse: @tick blogu bulunamadi");
        }

        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;

        for (Block block : blocks)
        {
            if (block.tick < min) min = block.tick;
            if (block.tick > max) max = block.tick;
        }

        StringBuilder sb = new StringBuilder();

        for (String line : header)
        {
            sb.append(line).append('\n');
        }

        for (int i = blocks.size() - 1; i >= 0; i--)
        {
            Block block = blocks.get(i);
            int tick = min + max - block.tick;

            sb.append(block.prefix).append(tick).append(block.tail).append('\n');

            for (String line : block.lines)
            {
                sb.append(line).append('\n');
            }
        }

        String summary = "Reverse: " + blocks.size() + " blok ters cevrildi (" + min + ".." + max + "t)";

        return new Result(sb.toString().stripTrailing(), summary);
    }

    private static final class Block
    {
        final String prefix;
        final int tick;
        final String tail;
        final List<String> lines = new ArrayList<>();

        Block(String prefix, int tick, String tail)
        {
            this.prefix = prefix;
            this.tick = tick;
            this.tail = tail;
        }
    }

    private static String swapSides(String bone)
    {
        if (bone == null || bone.isEmpty()) return bone;

        StringBuilder sb = new StringBuilder(bone.length());
        int i = 0;

        while (i < bone.length())
        {
            if (bone.regionMatches(true, i, "left", 0, 4))
            {
                String original = bone.substring(i, i + 4);
                sb.append(original.equals(original.toUpperCase(Locale.ROOT)) ? "RIGHT" : (Character.isUpperCase(original.charAt(0)) ? "Right" : "right"));
                i += 4;
                continue;
            }

            if (bone.regionMatches(true, i, "right", 0, 5))
            {
                String original = bone.substring(i, i + 5);
                sb.append(original.equals(original.toUpperCase(Locale.ROOT)) ? "LEFT" : (Character.isUpperCase(original.charAt(0)) ? "Left" : "left"));
                i += 5;
                continue;
            }

            sb.append(bone.charAt(i));
            i++;
        }

        return sb.toString();
    }

    private static Double parse(String raw)
    {
        if (raw == null) return null;

        try
        {
            double value = Double.parseDouble(raw.trim());
            return Double.isFinite(value) ? value : null;
        }
        catch (NumberFormatException ignored)
        {
            return null;
        }
    }

    private static String format(double value)
    {
        if (Math.abs(value) < 0.0005D) return "0";

        if (Math.abs(value - Math.round(value)) < 0.0005D) return Integer.toString((int) Math.round(value));

        return String.format(Locale.ROOT, "%.3f", value);
    }
}

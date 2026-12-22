package mchorse.bbs_mod.triggers;

import java.util.ArrayList;
import java.util.List;

public class FlowNodeType
{
    public static final String EXEC = "exec";

    public enum Kind
    {
        EVENT(0xffc2453d),
        FLOW(0xff9b59d0),
        LOGIC(0xff7a5cc9),
        TIME(0xffd08a2f),
        STATE(0xffc96f9e),
        RANDOM(0xffd0b12f),
        MATH(0xff4fa3a8),
        TEXT(0xffd05ab8),
        ARRAY(0xff5f7fd6),
        VARIABLE(0xff2f9e5c),
        WORLD(0xff3f8fd0),
        ACTION(0xff2f6fc0),
        CINEMATIC(0xffe0663a),
        DEBUG(0xff6d7a86),
        SH_OUTPUT(0xffc2453d),
        SH_INPUT(0xff2f9e5c),
        SH_COLOR(0xffd05ab8),
        SH_UV(0xff3f8fd0),
        SH_PATTERN(0xffe0663a),
        SH_MATH(0xff4fa3a8);

        public final int color;

        Kind(int color)
        {
            this.color = color;
        }

        public boolean shader()
        {
            return this.name().startsWith("SH_");
        }
    }

    public record Param(String id, String fallback) {}

    public record DataPin(String id, String type, String fallback) {}

    public final String id;
    public final Kind kind;

    public final List<String> execInputs = new ArrayList<>();
    public final List<String> execOutputs = new ArrayList<>();
    public final List<DataPin> dataInputs = new ArrayList<>();
    public final List<DataPin> dataOutputs = new ArrayList<>();
    public final List<Param> params = new ArrayList<>();

    public int minInputs;
    public String growInputType = "any";
    public String growInputFallback = "0";

    public String growOutputPrefix;
    public int minOutputs;
    public String outputParam;
    public String outputParamFallback = "";

    public String command;

    public boolean hidden;

    public boolean templateInputs;

    public FlowNodeType(String id, Kind kind)
    {
        this.id = id;
        this.kind = kind;
    }

    public FlowNodeType in(String... names)
    {
        for (String name : names)
        {
            this.execInputs.add(name.equals(EXEC) ? EXEC : EXEC + ":" + name);
        }

        return this;
    }

    public FlowNodeType out(String... names)
    {
        this.execOutputs.addAll(List.of(names));

        return this;
    }

    public FlowNodeType data(String id, String type, String fallback)
    {
        this.dataInputs.add(new DataPin(id, type, fallback));

        return this;
    }

    public FlowNodeType value(String id, String type)
    {
        this.dataOutputs.add(new DataPin(id, type, ""));

        return this;
    }

    public FlowNodeType param(String id, String fallback)
    {
        this.params.add(new Param(id, fallback));

        return this;
    }

    public FlowNodeType grow(int min, String type, String fallback)
    {
        this.minInputs = min;
        this.growInputType = type;
        this.growInputFallback = fallback;

        return this;
    }

    public FlowNodeType growOut(String prefix, int min, String param, String paramFallback)
    {
        this.growOutputPrefix = prefix;
        this.minOutputs = min;
        this.outputParam = param;
        this.outputParamFallback = paramFallback;

        return this;
    }

    public FlowNodeType command(String command)
    {
        this.command = command;

        return this;
    }

    public FlowNodeType template()
    {
        this.templateInputs = true;

        return this;
    }

    public FlowNodeType hidden()
    {
        this.hidden = true;

        return this;
    }

    public boolean pure()
    {
        return this.execInputs.isEmpty() && this.kind != Kind.EVENT;
    }

    public boolean hasInput()
    {
        return this.execInputs.contains(EXEC);
    }

    public boolean growable()
    {
        return this.minInputs > 0;
    }

    public boolean growableOutputs()
    {
        return this.growOutputPrefix != null;
    }

    public DataPin dataInput(String id)
    {
        for (DataPin pin : this.dataInputs)
        {
            if (pin.id().equals(id))
            {
                return pin;
            }
        }

        return null;
    }

    public static String input(int i)
    {
        return "in" + i;
    }

    public static String templatePin(String name)
    {
        return "t_" + name;
    }

    public static boolean isExec(String pin)
    {
        return pin.equals(EXEC) || pin.startsWith(EXEC + ":");
    }
}

package mchorse.bbs_mod.shadergraph;

import java.util.List;

public record ShaderGraphCode(String source, List<Parameter> parameters, float[] constants, boolean depth, boolean sun, String problem)
{
    public record Parameter(int node, boolean color, float[] fallback)
    {
        public String uniform()
        {
            return "P" + this.node;
        }
    }

    public int constantGroups()
    {
        return (this.constants.length + 3) / 4;
    }
}

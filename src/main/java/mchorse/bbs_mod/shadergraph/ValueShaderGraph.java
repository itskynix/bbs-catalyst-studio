package mchorse.bbs_mod.shadergraph;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.triggers.FlowGraph;

import java.util.function.UnaryOperator;

public class ValueShaderGraph extends BaseValue
{
    private FlowGraph graph = ShaderGraphPresets.create("empty", 1, UnaryOperator.identity());
    private ShaderGraphCode code;

    public ValueShaderGraph(String id)
    {
        super(id);
    }

    public FlowGraph get()
    {
        return this.graph;
    }

    public void set(FlowGraph graph)
    {
        this.graph = graph;
        this.code = null;
    }

    public ShaderGraphCode getCode()
    {
        if (this.code == null)
        {
            this.code = ShaderGraphCompiler.compile(this.graph);
        }

        return this.code;
    }

    @Override
    public boolean equals(Object obj)
    {
        return super.equals(obj) || (obj instanceof ValueShaderGraph other && this.toData().equals(other.toData()));
    }

    @Override
    public BaseType toData()
    {
        return this.graph.toData();
    }

    @Override
    public void fromData(BaseType data)
    {
        if (data != null && data.isMap())
        {
            FlowGraph graph = new FlowGraph();

            graph.fromData(data.asMap());
            this.set(graph);
        }
    }
}

package mchorse.bbs_mod.ui.model_editor;

public record ModelNode(Kind kind, String group, int cube)
{
    public enum Kind
    {
        GROUP, CUBE
    }

    public static ModelNode group(String id)
    {
        return new ModelNode(Kind.GROUP, id, -1);
    }

    public static ModelNode cube(String group, int index)
    {
        return new ModelNode(Kind.CUBE, group, index);
    }

    public boolean isGroup()
    {
        return this.kind == Kind.GROUP;
    }

    public boolean isCube()
    {
        return this.kind == Kind.CUBE;
    }

    public String key()
    {
        return this.isCube() ? "c:" + this.group + "#" + this.cube : "g:" + this.group;
    }
}

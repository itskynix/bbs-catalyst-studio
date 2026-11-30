package mchorse.bbs_mod.obj;

import mchorse.bbs_mod.resources.Link;

public class OBJMaterial
{
    public String name;

    public float r = 1;
    public float g = 1;
    public float b = 1;

    public boolean useTexture;
    public boolean linear = false;
    public Link texture;

    public OBJMaterial(String name)
    {
        this.name = name;
    }
}
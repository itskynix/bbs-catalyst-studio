package mchorse.bbs_mod.obj;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class OBJDataMesh
{
    public String name;
    public Map<OBJMaterial, List<OBJFace>> groups = new LinkedHashMap<OBJMaterial, List<OBJFace>>();
}

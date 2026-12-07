package mchorse.bbs_mod.particles.vfx.data;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;

import java.util.ArrayList;
import java.util.List;

public class VfxSystem
{
    public static final int FORMAT_VERSION = 1;

    public String name = "new_vfx";
    public float duration = 3F;
    public boolean looping = true;
    public float warmupTime = 0F;
    public int maxParticles = 2000;
    public int seed = 0;

    public final List<VfxParameter> parameters = new ArrayList<>();
    public final List<VfxEmitter> emitters = new ArrayList<>();

    public static VfxSystem createDefault()
    {
        VfxSystem sys = new VfxSystem();
        VfxEmitter emitter = new VfxEmitter();

        emitter.id = "emitter_1";
        emitter.name = "Yayıcı 1";
        sys.emitters.add(emitter);

        return sys;
    }

    public VfxEmitter getEmitterById(String id)
    {
        if (id == null || id.isEmpty())
        {
            return null;
        }

        for (VfxEmitter e : this.emitters)
        {
            if (id.equals(e.id))
            {
                return e;
            }
        }

        return null;
    }

    public VfxParameter getParameterBySlot(int slot)
    {
        for (VfxParameter p : this.parameters)
        {
            if (p.slot == slot)
            {
                return p;
            }
        }

        return null;
    }

    public String ensureUniqueEmitterId(String base)
    {
        String clean = (base == null || base.isEmpty()) ? "emitter" : base;

        if (this.getEmitterById(clean) == null)
        {
            return clean;
        }

        int i = 2;

        while (this.getEmitterById(clean + "_" + i) != null)
        {
            i++;
        }

        return clean + "_" + i;
    }

    public VfxSystem copy()
    {
        VfxSystem c = new VfxSystem();

        c.name = this.name;
        c.duration = this.duration;
        c.looping = this.looping;
        c.warmupTime = this.warmupTime;
        c.maxParticles = this.maxParticles;
        c.seed = this.seed;

        for (VfxParameter p : this.parameters)
        {
            c.parameters.add(p.copy());
        }

        for (VfxEmitter e : this.emitters)
        {
            c.emitters.add(e.copy());
        }

        return c;
    }

    public MapType toData()
    {
        MapType root = new MapType(false);

        root.putInt("bbs_vfx", FORMAT_VERSION);
        root.putString("name", this.name);
        root.putFloat("duration", this.duration);
        root.putBool("looping", this.looping);
        root.putFloat("warmup_time", this.warmupTime);
        root.putInt("max_particles", this.maxParticles);
        root.putInt("seed", this.seed);

        ListType paramList = new ListType();

        for (VfxParameter p : this.parameters)
        {
            paramList.add(p.toData());
        }

        root.put("parameters", paramList);

        ListType emitterList = new ListType();

        for (VfxEmitter e : this.emitters)
        {
            emitterList.add(e.toData());
        }

        root.put("emitters", emitterList);

        return root;
    }

    public static VfxSystem fromData(MapType root)
    {
        VfxSystem sys = new VfxSystem();

        if (root == null)
        {
            return createDefault();
        }

        sys.name = root.getString("name", sys.name);
        sys.duration = Math.max(0.05F, root.getFloat("duration", 3F));
        sys.looping = root.getBool("looping", true);
        sys.warmupTime = Math.max(0F, root.getFloat("warmup_time", 0F));
        sys.maxParticles = Math.max(1, root.getInt("max_particles", 2000));
        sys.seed = root.getInt("seed", 0);

        if (root.has("parameters", BaseType.TYPE_LIST))
        {
            for (BaseType item : root.getList("parameters"))
            {
                if (item.isMap())
                {
                    sys.parameters.add(VfxParameter.fromData(item.asMap()));
                }
            }
        }

        if (root.has("emitters", BaseType.TYPE_LIST))
        {
            for (BaseType item : root.getList("emitters"))
            {
                if (item.isMap())
                {
                    sys.emitters.add(VfxEmitter.fromData(item.asMap()));
                }
            }
        }

        if (sys.emitters.isEmpty())
        {
            VfxEmitter fallback = new VfxEmitter();

            fallback.id = "emitter_1";
            fallback.name = "Yayıcı 1";
            sys.emitters.add(fallback);
        }

        return sys;
    }
}

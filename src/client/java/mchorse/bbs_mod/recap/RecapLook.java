package mchorse.bbs_mod.recap;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;

import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

public class RecapLook
{
    public static final int MAIN_HAND = 0;
    public static final int OFF_HAND = 1;
    public static final int FEET = 2;
    public static final int LEGS = 3;
    public static final int CHEST = 4;
    public static final int HEAD = 5;

    public String name = "";
    public boolean nameShown;
    public int outline = -1;
    public boolean hidden;
    public boolean hiddenInVideo;
    public boolean noCape;
    public String skinOwner = "";
    public String skinFile = "";
    public String capeFile = "";
    public int skinModel;
    public int hiddenGear;
    public int hiddenLayers;
    public int mainArm;
    public final Set<String> hiddenParts = new TreeSet<>();

    public boolean hidesGear(int slot)
    {
        return (this.hiddenGear & 1 << slot) != 0;
    }

    public void setGearHidden(int slot, boolean hidden)
    {
        this.hiddenGear = hidden ? this.hiddenGear | 1 << slot : this.hiddenGear & ~(1 << slot);
    }

    public boolean isPlain()
    {
        return this.equals(new RecapLook());
    }

    public MapType toData()
    {
        MapType data = new MapType();
        ListType parts = new ListType();

        for (String part : this.hiddenParts)
        {
            parts.addString(part);
        }

        data.putString("name", this.name);
        data.putBool("name_shown", this.nameShown);
        data.putInt("outline", this.outline);
        data.putBool("hidden", this.hidden);
        data.putBool("hidden_in_video", this.hiddenInVideo);
        data.putBool("no_cape", this.noCape);
        data.putString("skin_owner", this.skinOwner);
        data.putString("skin_file", this.skinFile);
        data.putString("cape_file", this.capeFile);
        data.putInt("skin_model", this.skinModel);
        data.putInt("hidden_gear", this.hiddenGear);
        data.putInt("hidden_layers", this.hiddenLayers);
        data.putInt("main_arm", this.mainArm);
        data.put("hidden_parts", parts);

        return data;
    }

    public static RecapLook fromData(MapType data)
    {
        RecapLook look = new RecapLook();

        look.name = data.getString("name", "");
        look.nameShown = data.getBool("name_shown", false);
        look.outline = data.getInt("outline", -1);
        look.hidden = data.getBool("hidden", false);
        look.hiddenInVideo = data.getBool("hidden_in_video", false);
        look.noCape = data.getBool("no_cape", false);
        look.skinOwner = data.getString("skin_owner", "");
        look.skinFile = data.getString("skin_file", "");
        look.capeFile = data.getString("cape_file", "");
        look.skinModel = Math.max(0, Math.min(2, data.getInt("skin_model", 0)));
        look.hiddenGear = data.getInt("hidden_gear", 0);
        look.hiddenLayers = data.getInt("hidden_layers", 0);
        look.mainArm = data.getInt("main_arm", 0);

        for (BaseType part : data.getList("hidden_parts"))
        {
            if (part.isString())
            {
                look.hiddenParts.add(part.asString());
            }
        }

        return look;
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof RecapLook other && this.name.equals(other.name) && this.nameShown == other.nameShown
            && this.outline == other.outline && this.hidden == other.hidden && this.hiddenInVideo == other.hiddenInVideo && this.noCape == other.noCape
            && this.skinOwner.equals(other.skinOwner) && this.skinFile.equals(other.skinFile) && this.capeFile.equals(other.capeFile) && this.skinModel == other.skinModel && this.hiddenGear == other.hiddenGear && this.hiddenLayers == other.hiddenLayers && this.mainArm == other.mainArm
            && this.hiddenParts.equals(other.hiddenParts);
    }

    @Override
    public int hashCode()
    {
        return Objects.hash(this.name, this.nameShown, this.outline, this.hidden, this.hiddenInVideo, this.noCape, this.skinOwner, this.skinFile, this.capeFile, this.skinModel, this.hiddenGear, this.hiddenParts, this.hiddenLayers, this.mainArm);
    }
}

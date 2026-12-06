package mchorse.bbs_mod.cubic.animation;

import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.MapType;

import java.util.Objects;

public class ActionConfig implements IMapSerializable
{
    public String name = "";
    public boolean loop = true;
    public PlaybackMode mode = PlaybackMode.LOOP;
    public float speed = 1;
    public float fade = 5;
    public int tick = 0;

    public enum PlaybackMode
    {
        LOOP,
        ONE_SHOT,
        HOLD,
        PING_PONG;

        public static PlaybackMode parse(String name)
        {
            for (PlaybackMode value : values())
            {
                if (value.name().equalsIgnoreCase(name))
                {
                    return value;
                }
            }

            return LOOP;
        }
    }

    public ActionConfig()
    {}

    public ActionConfig(String name)
    {
        this.name = name;
    }

    public PlaybackMode effectiveMode()
    {
        if (this.mode == null)
        {
            return this.loop ? PlaybackMode.LOOP : PlaybackMode.ONE_SHOT;
        }

        if (!this.loop && this.mode == PlaybackMode.LOOP)
        {
            return PlaybackMode.ONE_SHOT;
        }

        return this.mode;
    }

    @Override
    public boolean equals(Object obj)
    {
        if (super.equals(obj))
        {
            return true;
        }

        if (obj instanceof ActionConfig)
        {
            ActionConfig config = (ActionConfig) obj;

            return Objects.equals(this.name, config.name)
                && this.loop == config.loop
                && this.effectiveMode() == config.effectiveMode()
                && this.speed == config.speed
                && this.fade == config.fade
                && this.tick == config.tick;
        }

        return false;
    }

    public ActionConfig copy()
    {
        ActionConfig config = new ActionConfig(this.name);

        config.loop = this.loop;
        config.mode = this.mode;
        config.speed = this.speed;
        config.fade = this.fade;
        config.tick = this.tick;

        return config;
    }

    public boolean isDefault(String key)
    {
        return this.isDefault() && this.name.equals(key);
    }

    public boolean isDefault()
    {
        return this.loop && this.effectiveMode() == PlaybackMode.LOOP && this.speed == 1 && this.fade == 5 && this.tick == 0;
    }

    @Override
    public void toData(MapType data)
    {
        data.putString("name", this.name);
        data.putBool("loop", this.loop);
        data.putString("mode", this.effectiveMode().name());
        data.putFloat("speed", this.speed);
        data.putFloat("fade", this.fade);
        data.putInt("tick", this.tick);
    }

    @Override
    public void fromData(MapType data)
    {
        this.name = data.getString("name");
        this.loop = data.getBool("loop");
        this.speed = data.getFloat("speed");
        this.fade = data.getFloat("fade");
        this.tick = data.getInt("tick");

        if (data.has("mode"))
        {
            this.mode = PlaybackMode.parse(data.getString("mode"));
        }
        else
        {
            this.mode = this.loop ? PlaybackMode.LOOP : PlaybackMode.ONE_SHOT;
        }
    }
}
package mchorse.bbs_mod.dev;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public enum DevStage
{
    TESTER("Tester"),
    DEVELOPMENT("Development"),
    PRIVATE("Private"),
    UNDERRATING("Underrating"),
    PUBLIC("Public");

    public final String label;

    DevStage(String label)
    {
        this.label = label;
    }

    public static DevStage parse(String name)
    {
        String upper = name.trim().toUpperCase();

        return valueOf(upper.equals("DEVELOPER") ? "DEVELOPMENT" : upper);
    }

    public static DevStage fromBuildInfo()
    {
        try (InputStream stream = DevStage.class.getResourceAsStream("/assets/bbs/build_info.json"))
        {
            if (stream != null)
            {
                JsonObject json = new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), JsonObject.class);

                if (json != null && json.has("stage"))
                {
                    return parse(json.get("stage").getAsString());
                }
            }
        }
        catch (Throwable ignored)
        {}

        return TESTER;
    }
}

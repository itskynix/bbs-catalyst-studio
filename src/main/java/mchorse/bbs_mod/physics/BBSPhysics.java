package mchorse.bbs_mod.physics;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BBSPhysics
{
    public static final String MOD_ID = "bbs_physics";

    public static final String STANDALONE_ID = "bbs_physics";

    public static final String ASSETS = MOD_ID;

    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static Boolean integrated;

    public static boolean integrated()
    {
        if (integrated == null)
        {
            integrated = !FabricLoader.getInstance().isModLoaded(STANDALONE_ID);

            if (!integrated)
            {
                LOGGER.warn("The standalone physics add-on is installed, so the physics engine built into Blockbuster Catalyst Studio stays off.");
            }
        }

        return integrated;
    }
}

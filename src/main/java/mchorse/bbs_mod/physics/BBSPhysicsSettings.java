package mchorse.bbs_mod.physics;

import mchorse.bbs_mod.settings.SettingsBuilder;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.ui.utils.icons.Icons;

public class BBSPhysicsSettings
{
    public static ValueBoolean enabled;
    public static ValueBoolean debug;
    public static ValueBoolean manualCalculation;
    public static ValueBoolean calculationShortcutMigrated;

    public static ValueBoolean threads;

    public static ValueBoolean collisionPreview;

    public static ValueFloat debugLineWidth;

    public static ValueBoolean debugFlatPlates;

    public static void register(SettingsBuilder builder)
    {
        builder.category("general", Icons.PHYSICS);

        enabled = builder.getBoolean("enabled", true);
        manualCalculation = builder.getBoolean("manual_calculation", false);
        threads = builder.getBoolean("threads", true);
        calculationShortcutMigrated = builder.getBoolean("calculation_shortcut_migrated", false);
        calculationShortcutMigrated.invisible();

        builder.category("display", Icons.VISIBLE);

        collisionPreview = builder.getBoolean("collision_preview", true);
        debug = builder.getBoolean("debug", false);
        debugLineWidth = builder.getFloat("debug_line_width", 1F, 0.25F, 6F);
        debugFlatPlates = builder.getBoolean("debug_flat_plates", true);
    }
}

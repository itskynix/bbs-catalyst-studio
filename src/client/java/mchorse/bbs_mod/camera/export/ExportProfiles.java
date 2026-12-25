package mchorse.bbs_mod.camera.export;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ExportProfiles
{
    private static final List<VideoExportProfile> customs = new ArrayList<>();
    private static VideoExportProfile selectedProfile;
    private static boolean initialized;

    public static synchronized void initialize()
    {
        if (initialized)
        {
            return;
        }

        initialized = true;

        loadCustomProfiles();
    }

    public static List<VideoExportProfile> getProfiles()
    {
        initialize();

        List<VideoExportProfile> profiles = new ArrayList<>(ExportPresets.getAll());

        profiles.addAll(customs);

        return profiles;
    }

    public static List<VideoExportProfile> getCustomProfiles()
    {
        initialize();

        return Collections.unmodifiableList(customs);
    }

    public static VideoExportProfile getSelectedProfile()
    {
        initialize();

        return selectedProfile == null ? ExportPresets.getAll().get(0) : selectedProfile;
    }

    public static void setSelectedProfile(VideoExportProfile profile)
    {
        initialize();

        selectedProfile = profile;
        saveCustomProfiles();
    }

    public static void addProfile(VideoExportProfile profile)
    {
        if (profile == null)
        {
            return;
        }

        initialize();

        customs.add(profile);
        selectedProfile = profile;
        saveCustomProfiles();
    }

    public static void renameProfile(VideoExportProfile profile, String name)
    {
        profile.setName(name);
        saveCustomProfiles();
    }

    public static void replaceProfile(VideoExportProfile old, VideoExportProfile profile)
    {
        int index = customs.indexOf(old);

        if (index < 0)
        {
            return;
        }

        profile.setId(old.getId());
        profile.setName(old.getName());
        customs.set(index, profile);

        if (selectedProfile == old)
        {
            selectedProfile = profile;
        }

        saveCustomProfiles();
    }

    public static void removeProfile(VideoExportProfile profile)
    {
        if (profile == null)
        {
            return;
        }

        initialize();

        customs.remove(profile);

        if (selectedProfile == profile)
        {
            selectedProfile = null;
        }

        saveCustomProfiles();
    }

    private static File getConfigFile()
    {
        return BBSMod.getSettingsPath("export_profiles.json");
    }

    public static void saveCustomProfiles()
    {
        try
        {
            File file = getConfigFile();
            ListType list = new ListType();

            for (VideoExportProfile profile : customs)
            {
                list.add(profile.toData());
            }

            MapType root = new MapType();

            root.put("profiles", list);
            root.putString("selected", getSelectedProfile().getId());

            DataToString.write(file, root, true);
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    public static void loadCustomProfiles()
    {
        File file = getConfigFile();

        customs.clear();
        selectedProfile = null;

        if (!file.exists())
        {
            return;
        }

        try
        {
            MapType root = DataToString.read(file).asMap();
            ListType list = root.getList("profiles");

            for (int i = 0; i < list.size(); i++)
            {
                VideoExportProfile profile = new VideoExportProfile("", "", "");

                profile.fromData(list.getMap(i));

                if (!ExportPresets.isBuiltIn(profile.getId()))
                {
                    customs.add(profile);
                }
            }

            String selected = root.getString("selected");

            for (VideoExportProfile profile : getProfiles())
            {
                if (profile.getId().equals(selected))
                {
                    selectedProfile = profile;

                    break;
                }
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
            keepUnreadableFile(file);
        }
    }

    private static void keepUnreadableFile(File file)
    {
        try
        {
            Files.copy(file.toPath(), new File(file.getParentFile(), file.getName() + ".bak").toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        catch (IOException e)
        {
            e.printStackTrace();
        }
    }
}

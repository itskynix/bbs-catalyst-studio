package mchorse.bbs_mod.importers;

import mchorse.bbs_mod.importers.types.GIFImporter;
import mchorse.bbs_mod.importers.types.IImporter;
import mchorse.bbs_mod.importers.types.OldSkinImporter;
import mchorse.bbs_mod.importers.types.PNGImporter;
import mchorse.bbs_mod.importers.types.ToPNGImporter;
import mchorse.bbs_mod.importers.types.ToWAVImporter;
import mchorse.bbs_mod.importers.types.WAVImporter;
import mchorse.bbs_mod.ui.UIKeys;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Importers
{
    private final static List<IImporter> importers = new ArrayList<>();

    public static void setup()
    {
        importers.add(new ToPNGImporter(UIKeys.IMPORTER_JPEG, ".jpg", ".jpeg"));
        importers.add(new ToPNGImporter(UIKeys.IMPORTER_WEBP, ".webp"));
        importers.add(new ToWAVImporter(UIKeys.IMPORTER_MPEG, ".mp3", ".mp4"));
        importers.add(new ToWAVImporter(UIKeys.IMPORTER_FLAC, ".flac"));
        importers.add(new ToWAVImporter(UIKeys.IMPORTER_AIFF, ".aiff"));
        importers.add(new ToWAVImporter(UIKeys.IMPORTER_OGG, ".ogg"));
        importers.add(new GIFImporter());
        importers.add(new OldSkinImporter());
        importers.add(new PNGImporter());
        importers.add(new WAVImporter());
    }

    public static void register(IImporter importer)
    {
        importers.add(importer);
    }

    public static List<IImporter> getImporters()
    {
        return Collections.unmodifiableList(importers);
    }
}
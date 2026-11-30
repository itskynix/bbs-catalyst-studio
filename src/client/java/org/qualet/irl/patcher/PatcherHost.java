package org.qualet.irl.patcher;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;

public interface PatcherHost
{
    Path gameDir();

    Path shaderpacksDir();

    List<String> listShaderpacks();

    void openFolder(Path dir);

    String patchesDirName();

    List<String> bundledPatches();

    InputStream openBundledPatch(String name);
}

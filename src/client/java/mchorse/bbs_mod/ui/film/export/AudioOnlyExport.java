package mchorse.bbs_mod.ui.film.export;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.audio.AudioRenderer;
import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.export.AudioCodec;
import mchorse.bbs_mod.camera.export.ExportFiles;
import mchorse.bbs_mod.camera.export.FFmpegCommandBuilder;
import mchorse.bbs_mod.camera.export.VideoExportProfile;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class AudioOnlyExport
{
    private static final int SAMPLE_RATE = 48000;

    public static void start(List<AudioClip> clips, int duration, int from, int to, VideoExportProfile profile, File target, Consumer<Boolean> finished)
    {
        List<AudioClip> copies = new ArrayList<>();

        for (AudioClip clip : clips)
        {
            copies.add((AudioClip) clip.copy());
        }

        Thread thread = new Thread(() ->
        {
            boolean success = false;

            try
            {
                success = write(copies, duration, from, to, profile, target);
            }
            catch (Throwable e)
            {
                e.printStackTrace();
            }

            boolean result = success;

            MinecraftClient.getInstance().execute(() -> finished.accept(result));
        }, "BBS audio export");

        thread.setDaemon(true);
        thread.start();
    }

    public static boolean write(List<AudioClip> clips, int duration, int from, int to, VideoExportProfile profile, File target) throws Exception
    {
        File folder = target.getAbsoluteFile().getParentFile();
        String extension = ExportFiles.audioExtension(profile.getAudioCodec());
        File mix = new File(folder, target.getName() + ".tmp.mix.wav");
        File encoded = new File(folder, target.getName() + ".tmp.encode" + extension);

        folder.mkdirs();

        try
        {
            if (!AudioRenderer.renderAudio(mix, clips, Math.max(duration, to), SAMPLE_RATE, TimeUtils.toSeconds(from), TimeUtils.toSeconds(to)))
            {
                return false;
            }

            AudioCodec codec = profile.getAudioCodec();

            if (codec != AudioCodec.AAC && codec != AudioCodec.MP3 && codec != AudioCodec.OPUS)
            {
                return ExportFiles.replace(mix, target);
            }

            return encode(new FFmpegCommandBuilder(profile).audio(mix).buildAudioOnlyArgs(encoded), folder) && ExportFiles.replace(encoded, target);
        }
        finally
        {
            mix.delete();
            encoded.delete();
        }
    }

    private static boolean encode(List<String> args, File folder) throws Exception
    {
        ProcessBuilder builder = new ProcessBuilder(args);

        builder.directory(folder);
        builder.redirectErrorStream(true);
        builder.redirectOutput(BBSMod.getSettingsPath("video.log"));

        Process process = builder.start();

        process.getOutputStream().close();

        if (!process.waitFor(10L, TimeUnit.MINUTES))
        {
            process.destroyForcibly();

            return false;
        }

        return process.exitValue() == 0;
    }
}

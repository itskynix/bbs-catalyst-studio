package mchorse.bbs_mod.videodance;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.utils.FFMpegUtils;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class DanceVideo implements AutoCloseable
{
    public static final int RATE = 20;

    private final Process process;
    private final InputStream stream;

    public DanceVideo(File video, float from, float seconds) throws IOException
    {
        List<String> arguments = new ArrayList<>();

        arguments.add(FFMpegUtils.getFFMPEG().replace("\"", "").trim());
        arguments.add("-nostdin");
        arguments.add("-loglevel");
        arguments.add("error");
        arguments.add("-ss");
        arguments.add(String.format(Locale.ROOT, "%.3f", from));
        arguments.add("-t");
        arguments.add(String.format(Locale.ROOT, "%.3f", seconds));
        arguments.add("-i");
        arguments.add(video.getAbsolutePath());
        arguments.add("-an");
        arguments.add("-sn");
        arguments.add("-vf");
        arguments.add("fps=" + RATE + ",scale='min(1280,iw)':-2");
        arguments.add("-f");
        arguments.add("image2pipe");
        arguments.add("-vcodec");
        arguments.add("ppm");
        arguments.add("-");

        ProcessBuilder builder = new ProcessBuilder(arguments);

        builder.redirectError(BBSMod.getSettingsPath("video_dance.log"));

        this.process = builder.start();
        this.stream = new BufferedInputStream(this.process.getInputStream(), 1 << 20);
    }

    public DanceImage next() throws IOException
    {
        String magic = this.token();

        if (magic == null)
        {
            return null;
        }

        if (!magic.equals("P6"))
        {
            throw new IOException("Unexpected video stream");
        }

        int width = Integer.parseInt(this.token());
        int height = Integer.parseInt(this.token());

        this.token();

        byte[] rgb = new byte[width * height * 3];

        if (this.stream.readNBytes(rgb, 0, rgb.length) != rgb.length)
        {
            return null;
        }

        return new DanceImage(width, height, rgb);
    }

    private String token() throws IOException
    {
        StringBuilder builder = new StringBuilder();
        int read;

        while ((read = this.stream.read()) != -1)
        {
            if (Character.isWhitespace(read))
            {
                if (builder.length() > 0)
                {
                    return builder.toString();
                }
            }
            else
            {
                builder.append((char) read);
            }
        }

        return null;
    }

    @Override
    public void close()
    {
        this.process.destroy();
    }
}

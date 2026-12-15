package mchorse.bbs_mod.videodance;

import mchorse.bbs_mod.BBSMod;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

public class DanceJob
{
    public enum State
    {
        LOADING, READING, BUILDING, DONE, FAILED, CANCELLED
    }

    public enum Failure
    {
        NONE, JAVA, VIDEO, NOBODY, OTHER
    }

    private static volatile boolean busy;

    private final File video;
    private final int start;
    private final int limit;
    private final int count;
    private final List<TreeMap<Integer, DancePin>> pins;

    private volatile State state = State.LOADING;
    private volatile Failure failure = Failure.NONE;
    private volatile boolean cancelled;
    private volatile boolean gpu = true;
    private volatile int frames;
    private volatile List<List<DanceFrame>> dancers;

    public static boolean isBusy()
    {
        return busy;
    }

    public DanceJob(File video, int start, int limit, int count, List<TreeMap<Integer, DancePin>> pins)
    {
        this.video = video;
        this.start = start;
        this.limit = limit;
        this.count = count;
        this.pins = pins;
    }

    public int getStart()
    {
        return this.start;
    }

    public State getState()
    {
        return this.state;
    }

    public Failure getFailure()
    {
        return this.failure;
    }

    public boolean isGpu()
    {
        return this.gpu;
    }

    public float getProgress()
    {
        return Math.min(1F, this.frames / (this.limit * 2F));
    }

    public List<List<DanceFrame>> getDancers()
    {
        return this.dancers;
    }

    public void cancel()
    {
        this.cancelled = true;
    }

    public void start()
    {
        busy = true;

        Thread thread = new Thread(this::run, "BBS video dance");

        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        thread.start();
    }

    private void run()
    {
        try (DanceModels models = DanceModels.open())
        {
            this.gpu = models.isGpu();
            this.state = State.READING;

            List<List<DanceFrame>> read = this.read(models);

            if (this.cancelled)
            {
                this.state = State.CANCELLED;

                return;
            }

            if (read.get(0).isEmpty())
            {
                this.fail(Failure.VIDEO);

                return;
            }

            if (read.stream().noneMatch((dancer) -> dancer.stream().anyMatch((frame) -> frame.found)))
            {
                this.fail(Failure.NOBODY);

                return;
            }

            this.dancers = read;
            this.state = State.DONE;
        }
        catch (LinkageError e)
        {
            BBSMod.LOGGER.warn("Video dance cannot start ONNX Runtime: " + e);
            this.fail(Failure.JAVA);
        }
        catch (Throwable e)
        {
            BBSMod.LOGGER.error("Video dance failed", e);
            this.fail(Failure.OTHER);
        }
        finally
        {
            busy = false;
        }
    }

    private List<List<DanceFrame>> read(DanceModels models) throws Exception
    {
        List<List<DanceFrame>> result = new ArrayList<>();
        List<DanceTracker.Sight> sights = new ArrayList<>();
        float[] last = null;
        int width = 0;
        int height = 0;
        float from = this.start / (float) DanceVideo.RATE;
        float seconds = this.limit / (float) DanceVideo.RATE;

        for (int i = 0; i < this.count; i++)
        {
            result.add(new ArrayList<>());
        }

        try (DanceVideo reader = new DanceVideo(this.video, from, seconds))
        {
            DanceImage image;

            while (!this.cancelled && sights.size() < this.limit && (image = reader.next()) != null)
            {
                float[] thumbnail = image.thumbnail();
                boolean cut = last != null && difference(last, thumbnail) > 22F;

                last = thumbnail;
                width = image.width;
                height = image.height;
                sights.add(DanceTracker.look(image, models.detect(image), cut));
                this.frames += 1;
            }
        }

        float[][][] boxes = new DanceTracker(this.count).track(sights);

        float[][][] tracked = new float[boxes.length][][];

        for (int i = 0; i < boxes.length; i++)
        {
            tracked[i] = boxes[i].clone();
        }

        for (int i = 0; this.pins != null && i < this.count; i++)
        {
            DanceFollower.follow(boxes, tracked, i, sights, this.pins.get(i), this.start, width, height);
        }

        this.frames = this.limit + this.limit - sights.size();

        try (DanceVideo reader = new DanceVideo(this.video, from, seconds))
        {
            DanceImage image;

            for (int index = 0; !this.cancelled && index < sights.size() && (image = reader.next()) != null; index++)
            {
                for (int i = 0; i < this.count; i++)
                {
                    DanceFrame frame = new DanceFrame();

                    frame.cut = sights.get(index).isCut();
                    frame.width = image.width;
                    frame.height = image.height;

                    if (boxes[index][i] != null)
                    {
                        models.estimate(image, boxes[index][i], frame);
                    }

                    result.get(i).add(frame);
                }

                this.frames += 1;
            }
        }

        return result;
    }

    private void fail(Failure failure)
    {
        this.failure = failure;
        this.state = State.FAILED;
    }

    private static float difference(float[] a, float[] b)
    {
        float sum = 0F;

        for (int i = 0; i < a.length; i++)
        {
            sum += Math.abs(a[i] - b[i]);
        }

        return sum / a.length;
    }
}

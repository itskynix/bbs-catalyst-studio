package mchorse.bbs_mod.videodance;

import mchorse.bbs_mod.BBSMod;
import ai.onnxruntime.OrtEnvironment;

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

    public enum Kind
    {
        FULL, DETECT, POSE
    }

    private static final float CLAIMED = 0.5F;
    private static final int MOST_PEOPLE = 8;

    private static volatile boolean busy;

    private final File video;
    private final int start;
    private final int limit;
    private final int count;
    private final List<TreeMap<Integer, DancePin>> pins;
    private final List<List<DanceFrame>> kept;
    private final List<DanceTracker.Sight> cached;
    private final Kind kind;
    private final boolean useDepth = DanceFiles.useDepth();
    private volatile boolean depthFailed;
    private final int minimum;
    private final float[][][] chosen;
    private final int[] assign;

    private volatile State state = State.LOADING;
    private volatile Failure failure = Failure.NONE;
    private volatile boolean cancelled;
    private volatile boolean gpu = true;
    private volatile int frames;
    private volatile List<List<DanceFrame>> dancers;
    private volatile List<DanceTracker.Sight> sights;
    private volatile List<Integer> fresh;
    private volatile int ready;
    private volatile List<List<DanceFrame>> partial;
    private volatile float[][][] people;
    private volatile int peopleCount;
    private volatile int width;
    private volatile int height;

    public static boolean isBusy()
    {
        return busy;
    }

    public DanceJob(File video, int start, int limit, int count, List<TreeMap<Integer, DancePin>> pins)
    {
        this(video, start, limit, count, pins, null, null);
    }

    public DanceJob(File video, int start, int limit, int count, List<TreeMap<Integer, DancePin>> pins, List<List<DanceFrame>> kept, List<DanceTracker.Sight> cached)
    {
        this(Kind.FULL, video, start, limit, count, pins, kept, cached, 0, null, null, 0, 0);
    }

    private DanceJob(Kind kind, File video, int start, int limit, int count, List<TreeMap<Integer, DancePin>> pins, List<List<DanceFrame>> kept, List<DanceTracker.Sight> cached, int minimum, float[][][] chosen, int[] assign, int width, int height)
    {
        this.kind = kind;
        this.video = video;
        this.start = start;
        this.limit = limit;
        this.count = count;
        this.pins = pins;
        this.kept = kept;
        this.cached = cached;
        this.minimum = minimum;
        this.chosen = chosen;
        this.assign = assign;
        this.width = width;
        this.height = height;
    }

    public static DanceJob detect(File video, int start, int limit, int minimum)
    {
        return new DanceJob(Kind.DETECT, video, start, limit, 0, null, null, null, minimum, null, null, 0, 0);
    }

    public static DanceJob pose(File video, int start, int count, List<TreeMap<Integer, DancePin>> pins, List<DanceTracker.Sight> sights, float[][][] people, int[] assign, int width, int height)
    {
        return new DanceJob(Kind.POSE, video, start, sights.size(), count, pins, null, sights, 0, people, assign, width, height);
    }

    public Kind getKind()
    {
        return this.kind;
    }

    public int getReady()
    {
        return this.ready;
    }

    public int getSeen()
    {
        return this.frames;
    }

    public List<List<DanceFrame>> getPartial()
    {
        return this.partial;
    }

    public float[][][] getPeople()
    {
        return this.people;
    }

    public int getPeopleCount()
    {
        return this.peopleCount;
    }

    public int getWidth()
    {
        return this.width;
    }

    public int getHeight()
    {
        return this.height;
    }

    public List<DanceTracker.Sight> getSights()
    {
        return this.sights;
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

    public boolean depthFailed()
    {
        return this.depthFailed;
    }

    private DanceMap openMap()
    {
        if (this.useDepth && !this.cancelled)
        {
            try
            {
                return new DanceMap(OrtEnvironment.getEnvironment(), DanceFiles.getFile(DanceFiles.DEPTH).getAbsolutePath());
            }
            catch (Exception e)
            {
                this.mapFailure(e);
            }
        }

        return null;
    }

    private void mapFailure(Exception error)
    {
        this.depthFailed = true;
        BBSMod.LOGGER.warn("Koreograf depth map unavailable, continuing with pose data: " + error.getMessage());
    }

    public float getProgress()
    {
        if (this.kind == Kind.DETECT || this.kind == Kind.POSE)
        {
            return Math.min(1F, this.frames / (float) Math.max(1, this.limit));
        }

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

            if (this.kind == Kind.DETECT)
            {
                this.detectPeople(models);

                return;
            }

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

            List<Integer> fresh = this.fresh;

            if (read.stream().noneMatch((dancer) -> dancer.stream().anyMatch((frame) -> frame.found))
                || fresh != null && fresh.stream().noneMatch((slot) -> read.get(slot).stream().anyMatch((frame) -> frame.found)))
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

    private void detectPeople(DanceModels models) throws Exception
    {
        List<DanceTracker.Sight> sights = new ArrayList<>();
        float[] last = null;
        float from = this.start / (float) DanceVideo.RATE;
        float seconds = this.limit / (float) DanceVideo.RATE;

        try (DanceVideo reader = new DanceVideo(this.video, from, seconds))
        {
            DanceImage image;

            while (!this.cancelled && sights.size() < this.limit && (image = reader.next()) != null)
            {
                float[] thumbnail = image.thumbnail();
                boolean cut = last != null && difference(last, thumbnail) > 22F;

                last = thumbnail;
                this.width = image.width;
                this.height = image.height;
                sights.add(DanceTracker.look(image, models.detect(image), cut));
                this.frames += 1;
            }
        }

        if (this.cancelled)
        {
            this.state = State.CANCELLED;

            return;
        }

        if (sights.isEmpty())
        {
            this.fail(Failure.VIDEO);

            return;
        }

        int people = Math.max(this.minimum, Math.min(MOST_PEOPLE, crowd(sights)));

        if (people <= 0 || sights.stream().noneMatch((sight) -> !sight.getBoxes().isEmpty()))
        {
            this.fail(Failure.NOBODY);

            return;
        }

        this.sights = sights;
        this.peopleCount = people;
        this.people = new DanceTracker(people).track(sights);
        this.state = State.DONE;
    }

    private static int crowd(List<DanceTracker.Sight> sights)
    {
        int[] counts = new int[sights.size()];

        for (int i = 0; i < counts.length; i++)
        {
            float tallest = 0F;

            for (float[] box : sights.get(i).getBoxes())
            {
                tallest = Math.max(tallest, box[3] - box[1]);
            }

            for (float[] box : sights.get(i).getBoxes())
            {
                counts[i] += box[3] - box[1] >= tallest * 0.4F ? 1 : 0;
            }
        }

        java.util.Arrays.sort(counts);

        return counts[Math.min(counts.length - 1, (int) (counts.length * 0.85F))];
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
        boolean again = this.again();

        for (int i = 0; i < this.count; i++)
        {
            result.add(new java.util.concurrent.CopyOnWriteArrayList<>());
        }

        this.partial = result;

        if (again)
        {
            List<Integer> fresh = new ArrayList<>();

            sights.addAll(this.cached);

            for (int i = 0; i < this.count; i++)
            {
                if (this.kept.get(i) == null)
                {
                    fresh.add(i);
                }
                else if (width == 0)
                {
                    width = (int) this.kept.get(i).get(0).width;
                    height = (int) this.kept.get(i).get(0).height;
                }
            }

            this.fresh = fresh;
            this.frames = this.limit;
        }
        else if (this.kind == Kind.POSE)
        {
            sights.addAll(this.cached);
            width = this.width;
            height = this.height;
            this.frames = 0;
        }
        else
        {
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
        }

        this.sights = sights;

        float[][][] boxes = again ? this.followFresh(sights, width, height) : this.kind == Kind.POSE ? this.followChosen(sights, width, height) : this.followAll(sights, width, height);

        this.frames = this.kind == Kind.POSE ? 0 : this.limit + this.limit - sights.size();

        try (DanceVideo reader = new DanceVideo(this.video, from, seconds); DanceMap map = this.openMap())
        {
            DanceImage image;

            for (int index = 0; !this.cancelled && index < sights.size() && (image = reader.next()) != null; index++)
            {
                DanceFrame[] current = new DanceFrame[this.count];
                boolean found = false;

                for (int i = 0; i < this.count; i++)
                {
                    if (again && this.kept.get(i) != null)
                    {
                        DanceFrame keptFrame = this.kept.get(i).get(index);

                        current[i] = map == null ? keptFrame : DanceEdits.copy(keptFrame);

                        if (map != null)
                        {
                            current[i].box = keptFrame.box;
                        }

                        found |= keptFrame.found;

                        continue;
                    }

                    DanceFrame frame = new DanceFrame();

                    frame.cut = sights.get(index).isCut();
                    frame.width = image.width;
                    frame.height = image.height;

                    if (boxes[index][i] != null)
                    {
                        frame.box = boxes[index][i].clone();
                        models.estimate(image, boxes[index][i], frame);
                    }

                    current[i] = frame;
                    found |= frame.found;
                }

                if (map != null && found && !this.cancelled && !this.depthFailed)
                {
                    try
                    {
                        map.estimate(image, current);
                    }
                    catch (Exception e)
                    {
                        this.mapFailure(e);
                    }
                }

                for (int i = 0; i < this.count; i++)
                {
                    result.get(i).add(current[i]);
                }

                this.frames += 1;
                this.ready = index + 1;
            }
        }

        return result;
    }

    private boolean again()
    {
        if (this.kept == null || this.cached == null || this.kept.size() != this.count || this.cached.isEmpty() || this.cached.size() > this.limit)
        {
            return false;
        }

        boolean any = false;
        boolean fresh = false;

        for (List<DanceFrame> frames : this.kept)
        {
            fresh |= frames == null;
            any |= frames != null;

            if (frames != null && frames.size() != this.cached.size())
            {
                return false;
            }
        }

        return any && fresh;
    }

    private float[][][] followAll(List<DanceTracker.Sight> sights, int width, int height)
    {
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

        return boxes;
    }

    private float[][][] followChosen(List<DanceTracker.Sight> sights, int width, int height)
    {
        float[][][] boxes = new float[sights.size()][this.count][];

        for (int index = 0; index < boxes.length; index++)
        {
            for (int i = 0; i < this.count; i++)
            {
                int person = i < this.assign.length ? this.assign[i] : -1;

                if (person >= 0 && index < this.chosen.length && this.chosen[index] != null && person < this.chosen[index].length)
                {
                    boxes[index][i] = this.chosen[index][person];
                }
            }
        }

        float[][][] tracked = new float[boxes.length][][];

        for (int i = 0; i < boxes.length; i++)
        {
            tracked[i] = boxes[i].clone();
        }

        for (int i = 0; this.pins != null && i < this.count; i++)
        {
            DanceFollower.follow(boxes, tracked, i, sights, this.pins.get(i), this.start, width, height);
        }

        return boxes;
    }

    private float[][][] followFresh(List<DanceTracker.Sight> sights, int width, int height)
    {
        List<DanceTracker.Sight> free = new ArrayList<>();

        for (int index = 0; index < sights.size(); index++)
        {
            List<float[]> claimed = new ArrayList<>();

            for (int i = 0; i < this.count; i++)
            {
                DanceFrame frame = this.kept.get(i) == null ? null : this.kept.get(i).get(index);

                if (frame != null && frame.found && frame.box != null)
                {
                    claimed.add(frame.box);
                }
            }

            free.add(sights.get(index).without(claimed, CLAIMED));
        }

        float[][][] found = new DanceTracker(this.fresh.size()).track(free);
        float[][][] tracked = new float[found.length][][];
        float[][][] boxes = new float[found.length][this.count][];

        for (int i = 0; i < found.length; i++)
        {
            tracked[i] = found[i].clone();
        }

        for (int i = 0; this.pins != null && i < this.fresh.size(); i++)
        {
            DanceFollower.follow(found, tracked, i, free, this.pins.get(this.fresh.get(i)), this.start, width, height);
        }

        for (int index = 0; index < found.length; index++)
        {
            for (int i = 0; i < this.fresh.size(); i++)
            {
                boxes[index][this.fresh.get(i)] = found[index][i];
            }
        }

        return boxes;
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

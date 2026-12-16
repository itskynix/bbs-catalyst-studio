package mchorse.bbs_mod.videodance;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import mchorse.bbs_mod.BBSMod;

import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class DanceModels implements AutoCloseable
{
    private static final int DETECTOR_SIZE = 640;
    private static final int POSE_WIDTH = 288;
    private static final int POSE_HEIGHT = 384;
    private static final float DEPTH_RANGE = 2.1744869F;
    private static final float[] MEAN = {123.675F, 116.28F, 103.53F};
    private static final float[] DEVIATION = {58.395F, 57.12F, 57.375F};

    private final OrtEnvironment environment;
    private OrtSession detector;
    private OrtSession pose;
    private boolean gpu;

    private final FloatBuffer detectorInput = buffer(3 * DETECTOR_SIZE * DETECTOR_SIZE);
    private final FloatBuffer poseInput = buffer(3 * POSE_WIDTH * POSE_HEIGHT);
    private final float[] detectorPixels = new float[3 * DETECTOR_SIZE * DETECTOR_SIZE];
    private final float[] posePixels = new float[3 * POSE_WIDTH * POSE_HEIGHT];

    public static DanceModels open() throws Exception
    {
        DanceFiles.copyBridge();
        System.setProperty("onnxruntime.native.path", DanceFiles.getFolder().getAbsolutePath());

        DanceModels models = new DanceModels(OrtEnvironment.getEnvironment());

        try
        {
            models.load(true);
        }
        catch (Exception e)
        {
            BBSMod.LOGGER.warn("Video dance cannot use the graphics card, using the processor: " + e.getMessage());
            models.close();
            models.load(false);
        }

        return models;
    }

    private DanceModels(OrtEnvironment environment)
    {
        this.environment = environment;
    }

    public boolean isGpu()
    {
        return this.gpu;
    }

    private void load(boolean gpu) throws Exception
    {
        try (OrtSession.SessionOptions options = new OrtSession.SessionOptions())
        {
            if (gpu)
            {
                options.setMemoryPatternOptimization(false);
                options.setExecutionMode(OrtSession.SessionOptions.ExecutionMode.SEQUENTIAL);

                Method add = OrtSession.SessionOptions.class.getDeclaredMethod("addExecutionProvider", String.class, Map.class);

                add.setAccessible(true);
                add.invoke(options, "DML", Map.of("device_id", "0"));
            }

            this.detector = this.environment.createSession(DanceFiles.getFile(DanceFiles.DETECTOR).getAbsolutePath(), options);
            this.pose = this.environment.createSession(DanceFiles.getFile(DanceFiles.POSE).getAbsolutePath(), options);
            this.gpu = gpu;
        }
    }

    public List<float[]> detect(DanceImage image) throws OrtException
    {
        float ratio = Math.min(DETECTOR_SIZE / (float) image.height, DETECTOR_SIZE / (float) image.width);
        int width = (int) (image.width * ratio);
        int height = (int) (image.height * ratio);
        int plane = DETECTOR_SIZE * DETECTOR_SIZE;

        for (int i = 0; i < this.detectorPixels.length; i++)
        {
            this.detectorPixels[i] = 114F;
        }

        for (int y = 0; y < height; y++)
        {
            float sourceY = (y + 0.5F) * image.height / height - 0.5F;

            for (int x = 0; x < width; x++)
            {
                float sourceX = (x + 0.5F) * image.width / width - 0.5F;

                for (int channel = 0; channel < 3; channel++)
                {
                    this.detectorPixels[channel * plane + y * DETECTOR_SIZE + x] = image.sampleClamped(sourceX, sourceY, 2 - channel);
                }
            }
        }

        this.detectorInput.clear();
        this.detectorInput.put(this.detectorPixels).flip();

        try (
            OnnxTensor tensor = OnnxTensor.createTensor(this.environment, this.detectorInput, new long[] {1, 3, DETECTOR_SIZE, DETECTOR_SIZE});
            OrtSession.Result result = this.detector.run(Map.of(this.detector.getInputNames().iterator().next(), tensor))
        )
        {
            return this.people(((OnnxTensor) result.get(0)).getFloatBuffer(), ratio);
        }
    }

    private List<float[]> people(FloatBuffer output, float ratio)
    {
        List<float[]> found = new ArrayList<>();
        int row = 0;

        for (int stride : new int[] {8, 16, 32})
        {
            int size = DETECTOR_SIZE / stride;

            for (int gridY = 0; gridY < size; gridY++)
            {
                for (int gridX = 0; gridX < size; gridX++, row++)
                {
                    int offset = row * 85;
                    float score = output.get(offset + 4) * output.get(offset + 5);

                    if (score <= 0.5F)
                    {
                        continue;
                    }

                    float centreX = (output.get(offset) + gridX) * stride;
                    float centreY = (output.get(offset + 1) + gridY) * stride;
                    float width = (float) Math.exp(output.get(offset + 2)) * stride;
                    float height = (float) Math.exp(output.get(offset + 3)) * stride;

                    found.add(new float[] {
                        (centreX - width / 2F) / ratio,
                        (centreY - height / 2F) / ratio,
                        (centreX + width / 2F) / ratio,
                        (centreY + height / 2F) / ratio,
                        score
                    });
                }
            }
        }

        found.sort(Comparator.comparingDouble((box) -> -box[4]));

        List<float[]> people = new ArrayList<>();

        for (float[] box : found)
        {
            boolean repeated = false;

            for (float[] other : people)
            {
                repeated |= DanceTracker.overlap(box, other) > 0.6F;
            }

            if (!repeated)
            {
                people.add(box);
            }
        }

        return people;
    }

    public void estimate(DanceImage image, float[] box, DanceFrame frame) throws OrtException
    {
        float centreX = (box[0] + box[2]) / 2F;
        float centreY = (box[1] + box[3]) / 2F;
        float width = (box[2] - box[0]) * 1.25F;
        float height = (box[3] - box[1]) * 1.25F;
        float aspect = POSE_WIDTH / (float) POSE_HEIGHT;

        if (width > height * aspect)
        {
            height = width / aspect;
        }
        else
        {
            width = height * aspect;
        }

        int plane = POSE_WIDTH * POSE_HEIGHT;

        for (int y = 0; y < POSE_HEIGHT; y++)
        {
            float sourceY = centreY + (y - POSE_HEIGHT / 2F) * height / POSE_HEIGHT;

            for (int x = 0; x < POSE_WIDTH; x++)
            {
                float sourceX = centreX + (x - POSE_WIDTH / 2F) * width / POSE_WIDTH;

                for (int channel = 0; channel < 3; channel++)
                {
                    float value = image.sampleBordered(sourceX, sourceY, 2 - channel);

                    this.posePixels[channel * plane + y * POSE_WIDTH + x] = (value - MEAN[channel]) / DEVIATION[channel];
                }
            }
        }

        this.poseInput.clear();
        this.poseInput.put(this.posePixels).flip();

        try (
            OnnxTensor tensor = OnnxTensor.createTensor(this.environment, this.poseInput, new long[] {1, 3, POSE_HEIGHT, POSE_WIDTH});
            OrtSession.Result result = this.pose.run(Map.of(this.pose.getInputNames().iterator().next(), tensor))
        )
        {
            FloatBuffer xs = ((OnnxTensor) result.get(0)).getFloatBuffer();
            FloatBuffer ys = ((OnnxTensor) result.get(1)).getFloatBuffer();
            FloatBuffer zs = ((OnnxTensor) result.get(2)).getFloatBuffer();
            int binsX = POSE_WIDTH * 2;
            int binsY = POSE_HEIGHT * 2;
            int binsZ = zs.remaining() / (xs.remaining() / binsX);

            for (int joint = 0; joint < DanceFrame.JOINTS; joint++)
            {
                int bestX = argmax(xs, joint * binsX, binsX);
                int bestY = argmax(ys, joint * binsY, binsY);
                int bestZ = argmax(zs, joint * binsZ, binsZ);
                float subX = refinePeak(xs, joint * binsX, binsX, bestX);
                float subY = refinePeak(ys, joint * binsY, binsY, bestY);
                float subZ = refinePeak(zs, joint * binsZ, binsZ, bestZ);
                frame.depthConfidence[joint] = DanceDepth.confidence(zs, joint * binsZ, binsZ, bestZ);

                frame.score[joint] = Math.min(xs.get(joint * binsX + bestX), ys.get(joint * binsY + bestY));
                frame.x[joint] = subX / 2F / POSE_WIDTH * width + centreX - width / 2F;
                frame.y[joint] = subY / 2F / POSE_HEIGHT * height + centreY - height / 2F;
                frame.z[joint] = (subZ / 2F / (POSE_HEIGHT / 2F) - 1F) * DEPTH_RANGE;
                frame.valid[joint] = frame.score[joint] > (joint >= 7 && joint <= 10 ? 0.45F : 0.3F)
                    && frame.x[joint] > 2F && frame.x[joint] < image.width - 2F
                    && frame.y[joint] > 2F && frame.y[joint] < image.height - 4F;
            }

            connect(frame, image.width, image.height);
            frame.found = true;
        }
    }

    private static void connect(DanceFrame frame, int width, int height)
    {
        for (int side = 0; side < 2; side++)
        {
            int elbow = 7 + side;
            int wrist = 9 + side;
            boolean near = frame.x[elbow] > -width * 0.15F && frame.x[elbow] < width * 1.15F && frame.y[elbow] < height * 1.15F;

            if (frame.valid[wrist] && !frame.valid[elbow] && near && frame.score[elbow] > 0.3F)
            {
                frame.valid[elbow] = true;
            }

            frame.valid[wrist] &= frame.valid[elbow];
            frame.valid[13 + side] &= frame.valid[11 + side];
            frame.valid[15 + side] &= frame.valid[13 + side];
        }
    }

    private static int argmax(FloatBuffer values, int offset, int length)
    {
        int best = 0;
        float value = values.get(offset);

        for (int i = 1; i < length; i++)
        {
            float next = values.get(offset + i);

            if (next > value)
            {
                value = next;
                best = i;
            }
        }

        return best;
    }

    private static float refinePeak(FloatBuffer values, int offset, int length, int best)
    {
        int from = Math.max(0, best - 3);
        int to = Math.min(length - 1, best + 3);
        float floor = Float.MAX_VALUE;

        for (int i = from; i <= to; i++)
        {
            floor = Math.min(floor, values.get(offset + i));
        }

        float weighted = 0F;
        float total = 0F;

        for (int i = from; i <= to; i++)
        {
            float weight = values.get(offset + i) - floor;

            if (weight > 0F)
            {
                weighted += i * weight;
                total += weight;
            }
        }

        return total > 1.0E-6F ? weighted / total : best;
    }

    private static FloatBuffer buffer(int size)
    {
        return ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    @Override
    public void close()
    {
        try
        {
            if (this.detector != null)
            {
                this.detector.close();
            }

            if (this.pose != null)
            {
                this.pose.close();
            }
        }
        catch (OrtException e)
        {
            BBSMod.LOGGER.warn("Failed to close video dance models: " + e.getMessage());
        }

        this.detector = null;
        this.pose = null;
    }
}

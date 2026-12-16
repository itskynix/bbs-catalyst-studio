package mchorse.bbs_mod.videodance;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Map;

final class DanceMap implements AutoCloseable
{
    private static final int SIDE = 518;
    private static final float[] MEAN = {123.675F, 116.28F, 103.53F};
    private static final float[] STD = {58.395F, 57.12F, 57.375F};

    private final OrtEnvironment environment;
    private final OrtSession session;
    private final FloatBuffer pixels = ByteBuffer.allocateDirect(3 * SIDE * SIDE * Float.BYTES)
        .order(ByteOrder.nativeOrder()).asFloatBuffer();

    DanceMap(OrtEnvironment environment, String path) throws OrtException
    {
        this.environment = environment;

        try (OrtSession.SessionOptions options = new OrtSession.SessionOptions())
        {
            options.setIntraOpNumThreads(Math.min(4, Runtime.getRuntime().availableProcessors()));
            this.session = environment.createSession(path, options);
        }
    }

    void estimate(DanceImage image, DanceFrame[] people) throws OrtException
    {
        float scale = SIDE / (float) Math.max(image.width, image.height);
        int width = Math.max(1, Math.round(image.width * scale / 14F)) * 14;
        int height = Math.max(1, Math.round(image.height * scale / 14F)) * 14;
        int area = width * height;

        this.pixels.clear().limit(3 * area);

        for (int y = 0; y < height; y++)
        {
            float sy = (y + 0.5F) * image.height / height - 0.5F;

            for (int x = 0; x < width; x++)
            {
                float sx = (x + 0.5F) * image.width / width - 0.5F;

                for (int c = 0; c < 3; c++)
                {
                    this.pixels.put(c * area + y * width + x, (image.sampleClamped(sx, sy, c) - MEAN[c]) / STD[c]);
                }
            }
        }

        try (
            OnnxTensor input = OnnxTensor.createTensor(this.environment, this.pixels, new long[] {1, 3, height, width});
            OrtSession.Result output = this.session.run(Map.of(this.session.getInputNames().iterator().next(), input))
        )
        {
            OnnxTensor map = (OnnxTensor) output.get(0);
            long[] shape = map.getInfo().getShape();

            if (shape.length != 3 || shape[0] != 1 || shape[1] != height || shape[2] != width)
            {
                throw new IllegalStateException("Unexpected Depth Anything output shape");
            }

            DanceMasks.measure(map.getFloatBuffer(), width, height, people);
        }
    }

    @Override
    public void close() throws OrtException
    {
        this.session.close();
    }
}

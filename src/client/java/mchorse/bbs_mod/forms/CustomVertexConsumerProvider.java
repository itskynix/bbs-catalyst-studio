package mchorse.bbs_mod.forms;

import mchorse.bbs_mod.utils.Bufs;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.renderers.utils.RecolorVertexConsumer;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.util.Map;
//? if >=1.21 {
/*import java.util.SequencedMap;
import net.minecraft.client.util.BufferAllocator;
*///?}
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

import mchorse.bbs_mod.forms.renderers.utils.FormFx;

public class CustomVertexConsumerProvider extends VertexConsumerProvider.Immediate
{
    private static Consumer<RenderLayer> runnables;

    public static java.util.function.UnaryOperator<RenderLayer> layerRemap;

    private Function<VertexConsumer, VertexConsumer> substitute;
    private Color overlay;
    private boolean ui;

    public static void drawLayer(RenderLayer layer)
    {
        if (runnables != null)
        {
            runnables.accept(layer);
        }

        if (FormMasking.isSliceActive())
        {
            FormFx.useDissolveProgram(layer);
        }
    }

    public static void hijackVertexFormat(Consumer<RenderLayer> runnable)
    {
        runnables = runnable;
    }

    public static void clearRunnables()
    {
        runnables = null;
    }

    //? if >=1.21 {
    /*public CustomVertexConsumerProvider(BufferAllocator fallback, SequencedMap<RenderLayer, BufferAllocator> layers)
    {
        super(fallback, layers);
    }
    *///?} else {
    public CustomVertexConsumerProvider(BufferBuilder fallback, Map<RenderLayer, BufferBuilder> layers)
    {
        super(fallback, layers);
    }
    //?}

    public Function<VertexConsumer, VertexConsumer> getSubstitute()
    {
        return this.substitute;
    }

    public void setSubstitute(Function<VertexConsumer, VertexConsumer> substitute)
    {
        this.substitute = substitute;

        if (this.substitute == null)
        {
            RecolorVertexConsumer.newColor = null;
        }
    }

    public void setOverlay(Color overlay)
    {
        this.overlay = overlay;
    }

    public void setUI(boolean ui)
    {
        this.ui = ui;
    }

    @Override
    public VertexConsumer getBuffer(RenderLayer renderLayer)
    {
        if (layerRemap != null)
        {
            renderLayer = layerRemap.apply(renderLayer);
        }

        VertexConsumer buffer = super.getBuffer(renderLayer);

        if (this.substitute != null)
        {
            VertexConsumer apply = this.substitute.apply(buffer);

            if (apply != null)
            {
                return apply;
            }
        }

        return buffer;
    }

    @Override
    public void draw(RenderLayer layer)
    {
        Vector3f origin = FormTranslucentQueue.getSortOrigin();

        boolean textLayer = FormTranslucentQueue.isGroupOpen() && layer.getVertexFormat() == VertexFormats.POSITION_COLOR_TEXTURE_LIGHT;

        if (origin == null || !FormTranslucentQueue.isActive() || !(textLayer || isDeferrableTranslucent(layer)))
        {
            super.draw(layer);

            return;
        }

        //? if >=1.21 {
        /*boolean current = Objects.equals(this.currentLayer, layer);
        BufferBuilder builder = this.pending.remove(layer);

        if (builder == null)
        {
            return;
        }

        var built = builder.endNullable();

        if (built != null)
        {
            boolean extended = BBSRendering.beginIrisBufferUpload(builder);
            VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);

            try
            {
                buffer.bind();
                buffer.upload(built);
                VertexBuffer.unbind();
            }
            finally
            {
                BBSRendering.endIrisBufferUpload(extended);
            }

            FormTranslucentQueue.add(new FormTranslucentQueue.RenderLayerCommand(layer, buffer, new Matrix4f(RenderSystem.getModelViewMatrix()), new Vector3f(origin)).overlayColor(this.overlay));
        }

        if (current)
        {
            this.currentLayer = null;
        }
        *///?} else {
        BufferBuilder builder = this.layerBuffers.getOrDefault(layer, this.fallbackBuffer);
        boolean current = Objects.equals(this.currentLayer, layer.asOptional());

        if (!current && builder == this.fallbackBuffer)
        {
            return;
        }

        if (!this.activeConsumers.remove(builder))
        {
            return;
        }

        if (builder.isBuilding())
        {
            boolean extended = BBSRendering.beginIrisBufferUpload(builder);
            VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);

            try
            {
                buffer.bind();
                Bufs.upload(buffer, builder);
                VertexBuffer.unbind();
            }
            finally
            {
                BBSRendering.endIrisBufferUpload(extended);
            }

            FormTranslucentQueue.add(new FormTranslucentQueue.RenderLayerCommand(layer, buffer, new Matrix4f(RenderSystem.getModelViewMatrix()), new Vector3f(origin)).overlayColor(this.overlay));
        }

        if (current)
        {
            this.currentLayer = java.util.Optional.empty();
        }
        //?}
    }

    private static boolean isDeferrableTranslucent(RenderLayer layer)
    {
        String name = layer.toString();

        return name.contains("translucent") && !name.contains("glint");
    }

    public void draw()
    {
        super.draw();

        if (this.ui)
        {
            RenderSystem.depthFunc(GL11.GL_ALWAYS);
        }
    }
}
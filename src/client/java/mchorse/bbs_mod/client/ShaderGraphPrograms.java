package mchorse.bbs_mod.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import mchorse.bbs_mod.shadergraph.ShaderGraphCode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceFactory;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class ShaderGraphPrograms
{
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int LIMIT = 24;

    private static final Map<String, Entry> PROGRAMS = new LinkedHashMap<>(16, 0.75F, true);

    private static int counter;

    private record Entry(ShaderProgram program, String error) {}

    public static ShaderProgram get(ShaderGraphCode code)
    {
        return code.source() == null ? null : entry(code).program();
    }

    public static String getError(ShaderGraphCode code)
    {
        Entry entry = code.source() == null ? null : PROGRAMS.get(code.source());

        return entry == null ? null : entry.error();
    }

    public static void purge()
    {
        for (Entry entry : PROGRAMS.values())
        {
            close(entry);
        }

        PROGRAMS.clear();
    }

    private static void close(Entry entry)
    {
        if (entry.program() != null)
        {
            entry.program().close();
        }
    }

    private static Entry entry(ShaderGraphCode code)
    {
        Entry entry = PROGRAMS.get(code.source());

        if (entry == null)
        {
            entry = compile(code);
            PROGRAMS.put(code.source(), entry);

            if (PROGRAMS.size() > LIMIT)
            {
                Iterator<Entry> eldest = PROGRAMS.values().iterator();

                close(eldest.next());
                eldest.remove();
            }
        }

        return entry;
    }

    private static Entry compile(ShaderGraphCode code)
    {
        String name = "bbs_shader_graph_" + counter;

        counter += 1;

        try
        {
            return new Entry(new ShaderProgram(new GraphResourceFactory(name, code), name, VertexFormats.POSITION_TEXTURE_COLOR), null);
        }
        catch (Throwable e)
        {
            LOGGER.error("[BBS] A shader graph failed to compile, so its clip draws nothing. Generated source:\n{}", code.source(), e);

            return new Entry(null, String.valueOf(e.getMessage()));
        }
    }

    private static String description(String name, ShaderGraphCode code)
    {
        JsonObject root = new JsonObject();
        JsonObject blend = new JsonObject();
        JsonArray attributes = new JsonArray();
        JsonArray samplers = new JsonArray();
        JsonArray uniforms = new JsonArray();

        blend.addProperty("func", "add");
        blend.addProperty("srcrgb", "one");
        blend.addProperty("dstrgb", "zero");

        attributes.add("Position");
        attributes.add("UV0");
        attributes.add("Color");

        samplers.add(named("Sampler0"));

        uniforms.add(uniform("Size", 2));
        uniforms.add(uniform("Time", 1));
        uniforms.add(uniform("Intensity", 1));

        if (code.depth())
        {
            samplers.add(named("Sampler1"));
            uniforms.add(uniform("DepthInfo", 3));
        }

        if (code.sun())
        {
            uniforms.add(uniform("Sun", 3));
        }

        for (ShaderGraphCode.Parameter parameter : code.parameters())
        {
            uniforms.add(uniform(parameter.uniform(), parameter.fallback().length));
        }

        for (int i = 0; i < code.constantGroups(); i++)
        {
            uniforms.add(uniform("K" + i, 4));
        }

        root.add("blend", blend);
        root.addProperty("vertex", "postfx");
        root.addProperty("fragment", name);
        root.add("attributes", attributes);
        root.add("samplers", samplers);
        root.add("uniforms", uniforms);

        return root.toString();
    }

    private static JsonObject named(String name)
    {
        JsonObject object = new JsonObject();

        object.addProperty("name", name);

        return object;
    }

    private static JsonObject uniform(String name, int count)
    {
        JsonObject object = named(name);
        JsonArray values = new JsonArray();

        for (int i = 0; i < count; i++)
        {
            values.add(0F);
        }

        object.addProperty("type", "float");
        object.addProperty("count", count);
        object.add("values", values);

        return object;
    }

    private static class GraphResourceFactory implements ResourceFactory
    {
        private final ResourceFactory parent = new BBSShaders.ProxyResourceFactory(MinecraftClient.getInstance().getResourceManager());
        private final String name;
        private final ShaderGraphCode code;

        private GraphResourceFactory(String name, ShaderGraphCode code)
        {
            this.name = name;
            this.code = code;
        }

        @Override
        public Optional<Resource> getResource(Identifier id)
        {
            if (id.getPath().endsWith("/" + this.name + ".json"))
            {
                return Optional.of(this.resource(description(this.name, this.code)));
            }

            if (id.getPath().endsWith("/" + this.name + ".fsh"))
            {
                return Optional.of(this.resource(this.code.source()));
            }

            return this.parent.getResource(id);
        }

        private Resource resource(String text)
        {
            byte[] bytes = text.getBytes(StandardCharsets.UTF_8);

            return new Resource(MinecraftClient.getInstance().getDefaultResourcePack(), () -> new ByteArrayInputStream(bytes));
        }
    }
}

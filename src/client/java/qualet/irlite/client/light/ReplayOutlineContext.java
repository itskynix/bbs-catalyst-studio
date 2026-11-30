package qualet.irlite.client.light;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Films;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import org.lwjgl.opengl.GL11;
import org.qualet.irl.light.shadow.ShadowBakeState;
import mchorse.bbs_mod.mixin.client.bbs.FilmsAccessor;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

public final class ReplayOutlineContext
{
    private static final IdentityHashMap<IEntity, Integer> ENTITIES = new IdentityHashMap<>();
    private static final IdentityHashMap<Form, Integer> FORMS = new IdentityHashMap<>();
    private static final Map<String, Map<String, Integer>> TOKENS = new HashMap<>();
    private static final Map<String, Map<String, Integer>> ACTIVE = new HashMap<>();

    private static final int MAX_TOKEN = 1 << 24;
    private static final boolean IRIS_LOADED = FabricLoader.getInstance().isModLoaded("iris");

    private static Object world;
    private static int nextId = 1;
    private static int currentId;
    private static Runnable listener;

    public static void setListener(Runnable value)
    {
        listener = value;
    }

    private ReplayOutlineContext()
    {}

    public static int currentId()
    {
        return currentId;
    }

    public static int resolve(String film, String replay)
    {
        Map<String, Integer> ids = ACTIVE.get(film);

        return ids == null ? 0 : ids.getOrDefault(replay, 0);
    }

    public static void beginFrame()
    {
        if (!IRIS_LOADED)
        {
            return;
        }

        Object now = MinecraftClient.getInstance().world;

        if (world != now)
        {
            world = now;
            TOKENS.clear();
            nextId = 1;
        }

        ENTITIES.clear();
        FORMS.clear();
        ACTIVE.clear();
        set(0);

        if (now == null)
        {
            return;
        }

        Films films = BBSModClient.getFilms();

        if (films != null)
        {
            for (BaseFilmController controller : ((FilmsAccessor) (Object) films).irlite$getControllers())
            {
                collect(controller);
            }
        }

        collect(LightCollector.getActiveEditorController());
    }

    private static void collect(BaseFilmController controller)
    {
        if (controller == null || controller.film == null)
        {
            return;
        }

        String film = controller.film.getId();
        Map<String, IEntity> entities = controller.getEntities();
        Map<String, Integer> ids = TOKENS.computeIfAbsent(film, (k) -> new HashMap<>());
        Map<String, Integer> active = ACTIVE.computeIfAbsent(film, (k) -> new HashMap<>());

        for (Replay replay : controller.film.replays.getList())
        {
            IEntity entity = entities.get(replay.getId());

            if (entity == null || !replay.enabled.get())
            {
                continue;
            }

            if (!ReplaySelection.isSelectable(replay.form.get()) || !ReplaySelection.isSelectable(entity.getForm()))
            {
                continue;
            }

            int token = ids.computeIfAbsent(replay.getId(), (k) -> nextId++);

            if (token >= MAX_TOKEN)
            {
                throw new IllegalStateException("IRLights: replay tag precision exhausted (" + token + ")");
            }

            ENTITIES.put(entity, token);
            if (entity.getForm() != null)
            {
                FORMS.put(entity.getForm(), token);
            }
            active.put(replay.getId(), token);
        }
    }

    static int renderId(Form form, IEntity entity)
    {
        Integer token = ENTITIES.get(entity);

        if (token != null)
        {
            return token;
        }

        for (Form owner = form; owner != null; owner = owner.getParentForm())
        {
            token = FORMS.get(owner);

            if (token != null)
            {
                return token;
            }
        }

        return 0;
    }

    private static void set(int id)
    {
        if (id == currentId)
        {
            return;
        }

        currentId = id;

        if (listener != null)
        {
            listener.run();
        }
    }

    public static void render(FormRenderer<?> renderer, FormRenderingContext context)
    {
        if (!IRIS_LOADED)
        {
            renderer.render(context);

            return;
        }

        int previous = currentId;
        boolean untagged = context.ui || context.isPicking() || BBSRendering.isIrisShadowPass() || ShadowBakeState.isBaking();
        int id = untagged ? 0 : renderId(renderer.getForm(), context.entity);

        if (id == previous)
        {
            renderer.render(context);

            return;
        }

        VertexConsumerProvider.Immediate consumers = MinecraftClient.getInstance().getBufferBuilders().getEntityVertexConsumers();

        if (renderer instanceof ModelFormRenderer)
        {
            set(id);

            try
            {
                renderer.render(context);
            }
            finally
            {
                set(previous);
            }

            return;
        }

        drawPreservingCull(consumers);
        set(id);

        try
        {
            renderer.render(context);
        }
        finally
        {
            try
            {
                drawPreservingCull(consumers);
            }
            finally
            {
                set(previous);
            }
        }
    }

    private static void drawPreservingCull(VertexConsumerProvider.Immediate consumers)
    {
        boolean enabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        int face = GL11.glGetInteger(GL11.GL_CULL_FACE_MODE);
        int winding = GL11.glGetInteger(GL11.GL_FRONT_FACE);

        try
        {
            consumers.draw();
        }
        finally
        {
            GL11.glCullFace(face);
            GL11.glFrontFace(winding);

            if (enabled)
            {
                RenderSystem.enableCull();
            }
            else
            {
                RenderSystem.disableCull();
            }
        }
    }
}

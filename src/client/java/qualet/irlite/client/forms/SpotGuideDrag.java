package qualet.irlite.client.forms;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.CameraUtils;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.ui.forms.editors.utils.UIPickableFormRenderer;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.Pair;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import qualet.irlite.client.ui.forms.editors.panels.UISpotlightFormPanel;
import qualet.irlite.forms.SpotlightForm;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

public final class SpotGuideDrag
{
    public static final String HANDLE_RADIUS = "radius";
    public static final String HANDLE_INNER = "inner_radius";
    public static final String HANDLE_RANGE = "range";

    private static final float EPSILON = 1e-5F;

    private static final Map<SpotlightForm, Matrix4f> GUIDE_MATRICES = new WeakHashMap<>();

    private static WeakReference<UISpotlightFormPanel> panel = new WeakReference<>(null);
    private static WeakReference<UIFilmPanel> filmPanelCache = new WeakReference<>(null);

    private static SpotlightForm dragForm;
    private static String dragHandle;
    private static Object dragHost;
    private static Camera dragCamera;
    private static Area dragViewport;

    private static SpotGuideKeyframes filmKeyframes;
    private static int dragMouseX;
    private static int dragMouseY;
    private static boolean dragMoved;

    private SpotGuideDrag()
    {}

    public static void bindPanel(UISpotlightFormPanel activePanel)
    {
        panel = new WeakReference<>(activePanel);
    }

    public static void captureGuideMatrix(SpotlightForm form, MatrixStack stack)
    {
        GUIDE_MATRICES.put(form, new Matrix4f(stack.peek().getPositionMatrix()));
    }

    public static boolean isDragging()
    {
        return dragForm != null;
    }

    public static boolean tryStart(UIPickableFormRenderer renderer, UIContext context)
    {
        return tryStartWith(renderer, renderer.getStencil(), renderer.camera, renderer.area, context);
    }

    public static boolean tryStartFilm(UIFilmController controller, UIContext context)
    {
        if (controller.panel.isFlying() || MinecraftClient.getInstance().mouse.isCursorLocked())
        {
            return false;
        }

        if (!tryStartWith(
            controller,
            controller.getGizmoStencil(),
            controller.panel.getCamera(),
            controller.panel.preview.getViewport(),
            context
        ))
        {
            return false;
        }

        filmKeyframes = resolveFilmKeyframes(controller);

        if (filmKeyframes == null)
        {
            stop();

            return false;
        }

        return true;
    }

    private static SpotGuideKeyframes resolveFilmKeyframes(UIFilmController controller)
    {
        Replay replay = selectedReplay();

        if (replay == null || dragForm == null || dragHandle == null)
        {
            return null;
        }

        ValueFloat property = switch (dragHandle)
        {
            case HANDLE_RANGE -> dragForm.range;
            case HANDLE_INNER -> dragForm.innerRadius;
            default -> dragForm.radius;
        };

        return SpotGuideKeyframes.begin(replay.properties, property,
            controller.panel.getCursor(), BBSSettings.autoKeyframe.get());
    }

    private static boolean tryStartWith(Object host, StencilFormFramebuffer stencil, Camera camera, Area viewport, UIContext context)
    {
        if (context.mouseButton != 0 || !stencil.hasPicked())
        {
            return false;
        }

        Pair<Form, String> pair = stencil.getPicked();

        if (pair == null || !(pair.a instanceof SpotlightForm spot) || pair.b == null)
        {
            return false;
        }

        if (!isHandle(pair.b) || !GUIDE_MATRICES.containsKey(spot))
        {
            return false;
        }

        dragForm = spot;
        dragHandle = pair.b;
        dragHost = host;
        dragCamera = camera;
        dragViewport = viewport;
        dragMouseX = context.mouseX;
        dragMouseY = context.mouseY;
        dragMoved = false;

        return true;
    }

    public static boolean mouseReleased()
    {
        if (dragForm == null)
        {
            return false;
        }

        stop();

        return true;
    }

    public static void stop()
    {
        if (filmKeyframes != null)
        {
            filmKeyframes.finish();
        }

        dragForm = null;
        dragHandle = null;
        dragHost = null;
        dragCamera = null;
        dragViewport = null;
        filmKeyframes = null;
    }

    public static void update(Object host, UIContext context)
    {
        if (dragForm == null || dragHost != host)
        {
            return;
        }

        if (host instanceof UIFilmController controller && controller.panel.isFlying())
        {
            return;
        }

        dragMoved |= context.mouseX != dragMouseX || context.mouseY != dragMouseY;

        if (filmKeyframes != null && !dragMoved)
        {
            return;
        }

        Matrix4f guide = GUIDE_MATRICES.get(dragForm);

        if (guide == null)
        {
            stop();

            return;
        }

        Camera camera = dragCamera;
        Area area = dragViewport;

        Matrix4f localToWorld = new Matrix4f(camera.view).invert().mul(guide);

        if (Math.abs(localToWorld.determinant()) < 1e-12F)
        {
            return;
        }

        Matrix4f worldToLocal = new Matrix4f(localToWorld).invert();

        Vector3f dirWorld = CameraUtils.getMouseDirection(
            camera.projection, camera.view,
            context.mouseX, context.mouseY,
            area.x, area.y, area.w, area.h
        );

        Vector3f o = worldToLocal.transformPosition(new Vector3f(0F, 0F, 0F));
        Vector3f d = worldToLocal.transformDirection(new Vector3f(dirWorld));

        if (d.lengthSquared() < EPSILON * EPSILON)
        {
            return;
        }

        if (HANDLE_RANGE.equals(dragHandle))
        {
            updateRange(o, d);
        }
        else
        {
            updateAngle(o, d, HANDLE_INNER.equals(dragHandle));
        }

        UISpotlightFormPanel activePanel = panel.get();

        if (activePanel != null)
        {
            activePanel.syncLightShape(dragForm);
        }
    }

    private static void updateRange(Vector3f o, Vector3f d)
    {
        float a = d.lengthSquared();
        float b = d.z;
        float denom = a - b * b;

        if (denom < EPSILON)
        {
            return;
        }

        float oDotD = o.dot(d);
        float axisZ = (a * o.z - b * oDotD) / denom;
        float capSign = Math.signum(LightGuideRenderer.spotRingZ(1F));
        float range = clamp(capSign * axisZ, 0.1F, 128F);

        writeValue(range, dragForm.range);
    }

    private static void updateAngle(Vector3f o, Vector3f d, boolean inner)
    {
        float range = Math.max(dragForm.range.get(), 0.05F);
        float capZ = LightGuideRenderer.spotRingZ(range);

        if (Math.abs(d.z) < EPSILON)
        {
            return;
        }

        float t = (capZ - o.z) / d.z;

        if (t <= 0F)
        {
            return;
        }

        float hx = o.x + d.x * t;
        float hy = o.y + d.y * t;
        float radial = (float) Math.sqrt(hx * hx + hy * hy);
        float angle = (float) Math.toDegrees(2D * Math.atan2(radial, Math.abs(capZ)));

        if (inner)
        {
            writeValue(clamp(angle, 1F, dragForm.radius.get()), dragForm.innerRadius);
        }
        else
        {
            writeValue(clamp(angle, 1F, 179F), dragForm.radius);
        }
    }

    private static void writeValue(float value, ValueFloat directTarget)
    {
        if (filmKeyframes != null)
        {
            filmKeyframes.write(value, ((UIFilmController) dragHost).panel.getCursor());
        }
        else
        {
            directTarget.set(value);
        }
    }

    private static final Map<Form, Long> FILM_SELECTED = new WeakHashMap<>();

    private static final long FILM_MARK_TTL_MS = 300L;

    public static void markFilmSelected(Form form)
    {
        Form root = FormUtils.getRoot(form);

        if (root != null)
        {
            FILM_SELECTED.put(root, System.currentTimeMillis());
        }
    }

    public static boolean isFilmSelected(Form form)
    {
        if (!isReplayEditorActive())
        {
            return false;
        }

        Form root = FormUtils.getRoot(form);
        Long mark = root == null ? null : FILM_SELECTED.get(root);

        return mark != null && System.currentTimeMillis() - mark < FILM_MARK_TTL_MS;
    }

    private static UIFilmPanel filmPanel()
    {
        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();

        if (dashboard == null || UIScreen.getCurrentMenu() != dashboard)
        {
            return null;
        }

        UIFilmPanel film = filmPanelCache.get();

        if (film == null)
        {
            film = dashboard.getPanel(UIFilmPanel.class);
            filmPanelCache = new WeakReference<>(film);
        }

        return film;
    }

    private static Replay selectedReplay()
    {
        UIFilmPanel film = filmPanel();

        return film == null ? null : film.replayEditor.getReplay();
    }

    public static boolean isReplayEditorActive()
    {
        UIFilmPanel film = filmPanel();

        return film != null
            && film.replayEditor != null
            && film.replayEditor.isVisible()
            && !film.replayEditor.isActionsMode();
    }

    public static boolean isHandle(String bone)
    {
        return HANDLE_RADIUS.equals(bone) || HANDLE_INNER.equals(bone) || HANDLE_RANGE.equals(bone);
    }

    private static float clamp(float value, float min, float max)
    {
        return Math.max(min, Math.min(max, value));
    }
}

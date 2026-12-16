package mchorse.bbs_mod.ui.framework.elements.utils;

import mchorse.bbs_mod.utils.LightingCompat;
import mchorse.bbs_mod.utils.InverseViewRotation;
import mchorse.bbs_mod.utils.Bufs;
import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformSpace;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.OrbitCamera;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Intersectiond;
import org.joml.Matrix3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

public abstract class UIModelRenderer extends UIElement
{
    private static Vector3d vec = new Vector3d();
    private static Matrix3d mat = new Matrix3d();

    private static final float PITCH_LIMIT = MathUtils.PI * 0.5F - 0.01F;

    private static final float MIN_DISTANCE = 0.5F;
    private static final float MAX_DISTANCE = 256F;

    private static final float ZOOM_STEP = 0.1F;
    private static final float ZOOM_STEP_FAST = 0.22F;

    protected IEntity entity = new StubEntity();

    protected int timer;
    protected int dragging;

    public Camera camera = new Camera();

    public Vector3f pos = new Vector3f();
    public boolean grid = true;

    private final Vector2f targetRotation = new Vector2f();
    private final Vector3f targetPos = new Vector3f();
    private float distance;
    private float targetDistance;

    private Vector3d cachedPlaneIntersection = new Vector3d();
    private Vector3f cachedPos = new Vector3f();
    private Camera cachedCamera = new Camera();
    private Vector3d plane = new Vector3d();
    private float lastX;
    private float lastY;

    private long tick;
    private Matrix4f transform = new Matrix4f();

    public UIModelRenderer()
    {
        super();

        this.reset();
    }

    public void setTransform(Matrix4f transform)
    {
        this.transform = transform;
    }

    public Matrix3f getSceneAxes()
    {
        return MatrixStackUtils.stripScale(this.transform).get3x3(new Matrix3f());
    }

    public Matrix4f toSceneMatrix(Matrix4f matrix)
    {
        return new Matrix4f(this.transform).mul(matrix);
    }

    public void setRotation(float yaw, float pitch)
    {
        this.targetRotation.set(MathUtils.clamp(MathUtils.toRad(pitch), -PITCH_LIMIT, PITCH_LIMIT), MathUtils.toRad(yaw));
        this.camera.rotation.x = this.targetRotation.x;
        this.camera.rotation.y = this.targetRotation.y;
    }

    public void setPosition(float x, float y, float z)
    {
        this.pos.set(x, y, z);
        this.targetPos.set(x, y, z);
    }

    public void focus(float x, float y, float z)
    {
        this.targetPos.set(x, y, z);
    }

    public void setDistance(float distance)
    {
        this.distance = MathUtils.clamp(distance, MIN_DISTANCE, MAX_DISTANCE);
        this.targetDistance = this.distance;
    }

    public IEntity getEntity()
    {
        return this.entity;
    }

    public void reset()
    {
        this.setDistance(2.25F);
        this.setPosition(0, 1, 0);
        this.setRotation(0, 0);
    }

    public boolean isDragging()
    {
        return this.dragging != 0;
    }

    public boolean isDraggingPosition()
    {
        return this.dragging == 2;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (!this.isDragging() && this.area.isInside(context) && (context.mouseButton == 0 || context.mouseButton == 2))
        {
            this.dragging = Window.isShiftPressed() || context.mouseButton == 2 ? 2 : 1;
            this.lastX = context.mouseX;
            this.lastY = context.mouseY;

            this.cachedPos.set(this.targetPos);
            this.cachedCamera.copy(this.camera);
            this.plane.set(0, 0, 1);
            this.rotateVector(this.plane);

            this.cachedPlaneIntersection = this.calculateOnPlane(context);
        }

        return false;
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        if (this.area.isInside(context) && !this.isDragging() && context.mouseWheel != 0)
        {
            float step = Window.isCtrlPressed() ? ZOOM_STEP_FAST : ZOOM_STEP;
            float factor = (float) Math.pow(1F - step, context.mouseWheel);

            this.targetDistance = MathUtils.clamp(this.targetDistance * factor, MIN_DISTANCE, MAX_DISTANCE);

            return true;
        }

        return super.subMouseScrolled(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        this.dragging = 0;

        return super.subMouseReleased(context);
    }

    @Override
    public void render(UIContext context)
    {
        this.updateLogic(context);

        context.batcher.clip(this.area, context);
        this.renderBackdrop(context);
        this.renderModel(context);
        context.batcher.unclip(context);

        super.render(context);
    }

    private void applySmoothing()
    {
        float smoothness = BBSSettings.editorCameraSmoothness.get();

        if (smoothness <= 0F)
        {
            this.camera.rotation.x = this.targetRotation.x;
            this.camera.rotation.y = this.targetRotation.y;
            this.pos.set(this.targetPos);
            this.distance = this.targetDistance;

            return;
        }

        float dt = MinecraftClient.getInstance()./*$ gfd*/getRenderTickCounter().getLastFrameDuration()/**/;
        float factor = MathUtils.clamp(1F - (float) Math.pow(Math.min(smoothness, 0.99F), dt), 0F, 1F);

        this.camera.rotation.x = Lerps.lerp(this.camera.rotation.x, this.targetRotation.x, factor);
        this.camera.rotation.y = Lerps.lerp(this.camera.rotation.y, this.targetRotation.y, factor);
        this.pos.lerp(this.targetPos, factor);
        this.distance = Lerps.lerp(this.distance, this.targetDistance, factor);
    }

    private void updateLogic(UIContext context)
    {
        this.applySmoothing();

        long tick = context.getTick();
        long i = tick - this.tick;

        if (i > 10)
        {
            i = 10;
        }

        while (i > 0)
        {
            this.update();
            i --;
        }

        this.tick = tick;
    }

    protected void update()
    {
        this.timer += 1;
        this.entity.setAge(this.timer);
    }

    protected boolean usesBackdrop()
    {
        return true;
    }

    private void renderBackdrop(UIContext context)
    {
        if (!this.usesBackdrop())
        {
            return;
        }

        Texture texture = ViewportBackdrop.current();

        if (texture == null || this.area.w < 4 || this.area.h < 4)
        {
            return;
        }

        float zoom = 1.3F;
        float textureAspect = texture.width / (float) texture.height;
        float areaAspect = this.area.w / (float) this.area.h;
        float fw = areaAspect > textureAspect ? 1F / zoom : areaAspect / textureAspect / zoom;
        float fh = areaAspect > textureAspect ? textureAspect / areaAspect / zoom : 1F / zoom;
        double yaw = Math.toRadians(this.camera.rotation.y);
        float shiftU = (float) Math.sin(yaw) * (0.5F - fw / 2F) * 0.9F;
        float shiftV = (float) Math.sin(Math.toRadians(this.camera.rotation.x)) * (0.5F - fh / 2F) * 0.9F;
        float u1 = (0.5F + shiftU - fw / 2F) * texture.width;
        float v1 = (0.5F + shiftV - fh / 2F) * texture.height;

        context.batcher.texturedBox(texture, Colors.WHITE, this.area.x, this.area.y, this.area.w, this.area.h, u1, v1, u1 + fw * texture.width, v1 + fh * texture.height);
    }

    private void renderModel(UIContext context)
    {
        RenderSystem.depthFunc(GL11.GL_LEQUAL);

        MatrixStack stack = context.render.batcher.getContext().getMatrices();
        Matrix4f ui = stack.peek().getPositionMatrix();
        float scaleX = ui.m00();
        float scaleY = ui.m11();
        boolean moved = scaleX != 1F || scaleY != 1F || ui.m30() != 0F || ui.m31() != 0F;
        int x = this.area.x;
        int y = this.area.y;
        int w = this.area.w;
        int h = this.area.h;

        if (moved)
        {
            this.area.set(
                Math.round(x * scaleX + ui.m30()),
                Math.round(y * scaleY + ui.m31()),
                Math.max(1, Math.round(w * scaleX)),
                Math.max(1, Math.round(h * scaleY))
            );
        }

        this.setupPosition();
        this.setupViewport(context);
        this.area.set(x, y, w, h);

        MatrixStackUtils.cacheMatrices();

        RenderSystem.setProjectionMatrix(this.camera.projection, VertexSorter.BY_Z);
        InverseViewRotation.setOverride(new Matrix3f(this.camera.view).invert());

        stack.push();
        stack.loadIdentity();
        MatrixStackUtils.multiply(stack, this.camera.view);
        stack.translate(-this.camera.position.x, -this.camera.position.y, -this.camera.position.z);
        MatrixStackUtils.multiply(stack, this.transform);

        LightingCompat.setupLevel(
            new Vector3f(0, 0.85F, -1).normalize(),
            new Vector3f(0, 0.85F, 1).normalize(),
            this.camera.view
        );

        if (this.grid)
        {
            this.renderGrid(context);
        }

        this.renderUserModel(context);
        this.renderUserModelOverlay(context);

        DiffuseLighting.disableGuiDepthLighting();

        stack.pop();

        MinecraftClient mc = MinecraftClient.getInstance();

        RenderSystem.viewport(0, 0, mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight());
        MatrixStackUtils.restoreMatrices();

        RenderSystem.depthFunc(GL11.GL_ALWAYS);

        this.processInputs(context);
    }

    protected void processInputs(UIContext context)
    {
        int mouseX = context.mouseX;
        int mouseY = context.mouseY;

        if (this.isDragging())
        {
            if (this.isDraggingPosition())
            {
                if (this.lastX != context.mouseX || this.lastY != context.mouseY)
                {
                    Vector3d newPoint = this.calculateOnPlane(context);

                    this.targetPos.set(this.cachedPos);
                    this.targetPos.sub((float) newPoint.x, (float) newPoint.y, (float) newPoint.z);
                    this.targetPos.add((float) this.cachedPlaneIntersection.x, (float) this.cachedPlaneIntersection.y, (float) this.cachedPlaneIntersection.z);

                    this.lastX = mouseX;
                    this.lastY = mouseY;
                }
            }
            else
            {
                float angle = OrbitCamera.dragAngleSpeed() * 4F;

                this.targetRotation.y += (mouseX - this.lastX) * angle;
                this.targetRotation.x = MathUtils.clamp(this.targetRotation.x + (mouseY - this.lastY) * angle, -PITCH_LIMIT, PITCH_LIMIT);

                this.lastX = mouseX;
                this.lastY = mouseY;
            }
        }
    }

    public void setupPosition()
    {
        this.camera.position.set(this.pos);

        vec.set(0, 0, -this.distance);
        this.rotateVector(vec);

        this.camera.position.x += vec.x;
        this.camera.position.y += vec.y;
        this.camera.position.z += vec.z;
    }

    private Vector3d calculateOnPlane(UIContext context)
    {
        Vector3d vector = new Vector3d();
        Vector3d origin = new Vector3d(this.cachedCamera.position).sub(this.cachedPos);
        Vector3d destination = new Vector3d(this.cachedCamera.getMouseDirection(context.mouseX, context.mouseY, this.area.x, this.area.y, this.area.w, this.area.h)).mul(this.distance * 2D).add(origin);
        Intersectiond.intersectLineSegmentPlane(origin.x, origin.y, origin.z, destination.x, destination.y, destination.z, this.plane.x, this.plane.y, this.plane.z, 0, vector);

        return vector;
    }

    private void rotateVector(Vector3d vec)
    {
        mat.identity().rotateX(this.camera.rotation.x);
        mat.transform(vec);
        mat.identity().rotateY(MathUtils.PI - this.camera.rotation.y);
        mat.transform(vec);
    }

    protected void setupViewport(UIContext context)
    {
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);

        int[] viewport = UIUtils.viewportArea(this.area);

        this.camera.updatePerspectiveProjection(viewport[2], viewport[3]);
        this.camera.updateView();
    }

    protected abstract void renderUserModel(UIContext context);

    protected void renderUserModelOverlay(UIContext context)
    {}

    protected void renderGrid(UIContext context)
    {
        Matrix4f matrix4f = context.batcher.getContext().getMatrices().peek().getPositionMatrix();
        BufferBuilder builder;

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        builder = Bufs.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);

        for (int x = 0; x <= 10; x ++)
        {
            if (x == 0)
            {
                builder.vertex(matrix4f, x - 5, 0, -5).color(0F, 0F, 1F, 1F)/*$ nx*//*-*//**/;
                builder.vertex(matrix4f, x - 5, 0, 5).color(0F, 0F, 1F, 1F)/*$ nx*//*-*//**/;
            }
            else
            {
                builder.vertex(matrix4f, x - 5, 0, -5).color(0.25F, 0.25F, 0.25F, 1F)/*$ nx*//*-*//**/;
                builder.vertex(matrix4f, x - 5, 0, 5).color(0.25F, 0.25F, 0.25F, 1F)/*$ nx*//*-*//**/;
            }
        }

        for (int x = 0; x <= 10; x ++)
        {
            if (x == 0)
            {
                builder.vertex(matrix4f, -5, 0, x - 5).color(1F, 0F, 0F, 1F)/*$ nx*//*-*//**/;
                builder.vertex(matrix4f, 5, 0, x - 5).color(1F, 0F, 0F, 1F)/*$ nx*//*-*//**/;
            }
            else
            {
                builder.vertex(matrix4f, -5, 0, x - 5).color(0.25F, 0.25F, 0.25F, 1F)/*$ nx*//*-*//**/;
                builder.vertex(matrix4f, 5, 0, x - 5).color(0.25F, 0.25F, 0.25F, 1F)/*$ nx*//*-*//**/;
            }
        }

        Bufs.draw(builder);
    }
}
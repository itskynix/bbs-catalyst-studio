package mchorse.bbs_mod.cubic;

import mchorse.bbs_mod.utils.Bufs;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.bobj.BOBJBone;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.cubic.data.animation.Animations;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelMesh;
import mchorse.bbs_mod.cubic.jem.CemAnimation;
import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.cubic.model.View;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.cubic.model.config.ModelConfig;
import mchorse.bbs_mod.cubic.render.CubicCubeRenderer;
import mchorse.bbs_mod.cubic.render.LatticeDeform;
import mchorse.bbs_mod.cubic.render.CubicMatrixRenderer;
import mchorse.bbs_mod.cubic.render.CubicRenderer;
import mchorse.bbs_mod.cubic.model.ModelSetupQueue;
import mchorse.bbs_mod.cubic.render.CubicVAOBuilderRenderer;
import mchorse.bbs_mod.cubic.render.CubicVAORenderer;
import mchorse.bbs_mod.cubic.render.WeldGeometryCache;
import mchorse.bbs_mod.cubic.render.vao.BOBJModelVAO;
import mchorse.bbs_mod.cubic.render.vao.ModelVAO;
import mchorse.bbs_mod.cubic.render.vao.ModelVAORenderer;
import mchorse.bbs_mod.cubic.weld.ModelWeld;
import mchorse.bbs_mod.cubic.weld.WeldBinding;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormMasking;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.FormFxValues;
import mchorse.bbs_mod.forms.renderers.utils.ShatterField;
import mchorse.bbs_mod.forms.renderers.utils.FormOverlay;
import mchorse.bbs_mod.forms.renderers.utils.FormPbr;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.FormMaterialLevels;
import mchorse.bbs_mod.forms.renderers.utils.RenderFrame;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.pose.BoneMask;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.Transform;
import mchorse.bbs_mod.utils.profiler.BBSProfiler;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

public class ModelInstance implements IModelInstance
{
    public final String id;
    public IModel model;
    public Animations animations;

    public CemAnimation cemAnimation;

    public FormFxValues shatterFx;

    private float[] heightRange;

    public float[] getHeightRange()
    {
        if (this.heightRange == null)
        {
            float min = 0F;
            float height = 2F;

            if (this.model instanceof Model cubic)
            {
                Vector3f lo = new Vector3f(Float.POSITIVE_INFINITY);
                Vector3f hi = new Vector3f(Float.NEGATIVE_INFINITY);
                Vector3f a = new Vector3f();
                Vector3f b = new Vector3f();

                for (ModelGroup group : cubic.getAllGroups())
                {
                    if (group.getGeometryBounds(a, b))
                    {
                        lo.min(a);
                        hi.max(b);
                    }
                }

                if (hi.y > lo.y)
                {
                    min = lo.y / 16F;
                    height = (hi.y - lo.y) / 16F;
                }
            }

            this.heightRange = new float[] {min, height};
        }

        return this.heightRange;
    }

    private Object channelsForm;
    private Object channelsEntity;
    private float channelsTransition;
    private long channelsEpoch;
    private int channelsPoseVersion;
    private boolean channelsValid;

    public boolean matchesChannels(Object form, Object entity, float transition, long epoch, int poseVersion)
    {
        return this.channelsValid
            && this.channelsForm == form
            && this.channelsEntity == entity
            && Float.compare(this.channelsTransition, transition) == 0
            && this.channelsEpoch == epoch
            && this.channelsPoseVersion == poseVersion;
    }

    public void stampChannels(Object form, Object entity, float transition, long epoch, int poseVersion)
    {
        this.channelsForm = form;
        this.channelsEntity = entity;
        this.channelsTransition = transition;
        this.channelsEpoch = epoch;
        this.channelsPoseVersion = poseVersion;
        this.channelsValid = true;
    }

    public void clearChannels()
    {
        this.channelsValid = false;
        this.channelsForm = null;
        this.channelsEntity = null;
    }

    public Link baseTexture;

    public final List<String> warnings = new ArrayList<>();

    private Link modelFile;

    public Map<String, Link> materialTextures = new HashMap<>();

    public List<String> materials = new ArrayList<>();

    public final ModelConfig config;

    private List<WeldBinding> weldBindings;

    private Set<ModelGroup> weldedGroups;

    private final WeldGeometryCache weldCache = new WeldGeometryCache();

    private static final MatrixStack ROOT = new MatrixStack();

    private boolean partialVaos;

    private Map<ModelGroup, Map<String, ModelVAO>> vaos = new HashMap<>();

    public transient Matrix4f lastBaseTransform;
    public transient Form form;

    public transient LatticeDeform lattice;

    public transient Map<ModelGroup, Map<String, ModelVAO>> bakedVaos;

    public ModelInstance(String id, IModel model, Animations animations, Link texture)
    {
        this.id = id;
        this.model = model;
        this.animations = animations;
        this.baseTexture = texture;
        this.config = new ModelConfig(id);
    }

    @Override
    public IModel getModel()
    {
        return this.model;
    }

    public Link getModelFile()
    {
        return this.modelFile;
    }

    public void setModelFile(Link modelFile)
    {
        this.modelFile = modelFile;
    }

    public boolean isEditable()
    {
        return this.modelFile != null;
    }

    @Override
    public java.util.Map<String, String> getProceduralBones()
    {
        return this.config.proceduralBones.get();
    }

    @Override
    public Pose getSneakingPose()
    {
        return this.config.getSneakingPose();
    }

    public Pose getDefaultPose()
    {
        return this.config.getDefaultPose();
    }

    @Override
    public Animations getAnimations()
    {
        return this.animations;
    }

    public Map<ModelGroup, Map<String, ModelVAO>> getVaos()
    {
        return this.vaos;
    }

    public Map<String, ModelVAO> getGroupVaos(ModelGroup group)
    {
        Map<String, ModelVAO> baked = this.bakedVaos == null ? null : this.bakedVaos.get(group);

        return baked != null ? baked : this.vaos.get(group);
    }

    public boolean canBake()
    {
        return this.model instanceof Model && !this.vaos.isEmpty() && !this.partialVaos && this.getWeldBindings().isEmpty();
    }

    public List<WeldBinding> getWeldBindings()
    {
        if (this.weldBindings == null)
        {
            this.weldBindings = new ArrayList<>();
            this.weldedGroups = new HashSet<>();

            if (this.model instanceof Model model)
            {
                for (ModelWeld weld : this.config.getWelds())
                {
                    WeldBinding binding = WeldBinding.resolve(model, weld);

                    if (binding != null)
                    {
                        this.weldBindings.add(binding);
                        this.weldedGroups.add(binding.sourceGroup);
                        this.weldedGroups.add(binding.targetGroup);
                    }
                }
            }
        }

        return this.weldBindings;
    }

    public void invalidateWelds()
    {
        this.weldBindings = null;
        this.weldedGroups = null;
        this.weldCache.invalidate();
        this.config.rebuild();
    }

    public Link getMaterialTexture(String material, Link fallback)
    {
        Link link = this.materialTextures.get(material);

        return link != null ? link : fallback;
    }

    public String getAnchor()
    {
        String anchor = this.model.getAnchor();
        String anchorGroup = this.config.anchor.get();

        if (anchorGroup.isEmpty() && !anchor.isEmpty())
        {
            return anchor;
        }

        return anchorGroup;
    }

    public void applyConfig(MapType data)
    {
        if (data == null)
        {
            return;
        }

        this.config.fromData(data);
    }

    public Link getTexture()
    {
        Link texture = this.config.getTexture();

        return texture != null ? texture : this.baseTexture;
    }

    public Vector3f getScale()
    {
        return this.config.scale.get();
    }

    public float getUiScale()
    {
        return this.config.uiScale.get();
    }

    public boolean isProcedural()
    {
        return this.config.procedural.get();
    }

    public boolean isCulling()
    {
        return this.config.culling.get();
    }

    public String getPoseGroup()
    {
        String group = this.config.poseGroup.get();

        return group.isEmpty() ? this.id : group;
    }

    public View getView()
    {
        return this.config.getView();
    }

    public Set<String> getDisabledBones()
    {
        return this.config.disabledBones.get();
    }

    public Map<String, String> getFlippedParts()
    {
        return this.config.getFlippedParts();
    }

    public Map<ArmorType, ArmorSlot> getArmorSlots()
    {
        return this.config.getArmorSlots();
    }

    public List<ArmorSlot> getItemsMain()
    {
        List<ArmorSlot> slots = this.config.getItemsMain();

        return slots.isEmpty() ? this.fallbackItems(true) : slots;
    }

    public List<ArmorSlot> getItemsOff()
    {
        List<ArmorSlot> slots = this.config.getItemsOff();

        return slots.isEmpty() ? this.fallbackItems(false) : slots;
    }

    public ArmorSlot getFpMain()
    {
        ArmorSlot slot = this.config.getFpMain();

        return slot != null ? slot : this.fallbackFp(true);
    }

    public ArmorSlot getFpOffhand()
    {
        ArmorSlot slot = this.config.getFpOffhand();

        return slot != null ? slot : this.fallbackFp(false);
    }

    private transient List<ArmorSlot> fallbackItemsMain;
    private transient List<ArmorSlot> fallbackItemsOff;

    private List<ArmorSlot> fallbackItems(boolean main)
    {
        if (this.model == null)
        {
            return Collections.emptyList();
        }

        if (this.fallbackItemsMain == null)
        {
            this.fallbackItemsMain = this.findItemSlots(true);
            this.fallbackItemsOff = this.findItemSlots(false);
        }

        return main ? this.fallbackItemsMain : this.fallbackItemsOff;
    }

    private List<ArmorSlot> findItemSlots(boolean right)
    {
        String side = right ? "right" : "left";
        String[] names = {side + "armitem", side + "handitem", side + "item", "item" + side};

        for (String name : names)
        {
            for (ModelGroup group : this.model.getAllGroups())
            {
                if (normalize(group.id).equals(name))
                {
                    ArmorSlot slot = new ArmorSlot();

                    slot.group = group.id;

                    return Collections.singletonList(slot);
                }
            }
        }

        return Collections.emptyList();
    }

    private transient ArmorSlot fallbackFpMain;
    private transient ArmorSlot fallbackFpOffhand;
    private transient boolean fallbackFpChecked;

    private ArmorSlot fallbackFp(boolean main)
    {
        if (!this.fallbackFpChecked)
        {
            this.fallbackFpChecked = true;

            String right = this.findArmGroup(true);
            String left = this.findArmGroup(false);

            if (right != null)
            {
                this.fallbackFpMain = defaultFp(right, 1F);
            }

            if (left != null)
            {
                this.fallbackFpOffhand = defaultFp(left, -1F);
            }
        }

        return main ? this.fallbackFpMain : this.fallbackFpOffhand;
    }

    private String findArmGroup(boolean right)
    {
        if (this.model == null)
        {
            return null;
        }

        String side = right ? "right" : "left";
        String[] names = {side + "arm", "arm" + side, side.charAt(0) + "arm", "arm" + side.charAt(0)};

        for (String name : names)
        {
            for (ModelGroup group : this.model.getAllGroups())
            {
                if (normalize(group.id).equals(name))
                {
                    return group.id;
                }
            }
        }

        List<ArmorSlot> items = right ? this.config.getItemsMain() : this.config.getItemsOff();
        String found = null;

        if (!items.isEmpty())
        {
            for (ModelGroup group : this.model.getAllGroups())
            {
                if (!group.id.equals(items.get(0).group))
                {
                    continue;
                }

                for (ModelGroup g = group.parent; g != null; g = g.parent)
                {
                    if (normalize(g.id).contains("arm"))
                    {
                        found = g.id;
                    }
                }

                break;
            }
        }

        return found;
    }

    private static String normalize(String id)
    {
        return id.toLowerCase(java.util.Locale.ROOT).replace("_", "").replace(" ", "").replace("-", "").replace(".", "");
    }

    private static ArmorSlot defaultFp(String group, float side)
    {
        ArmorSlot slot = new ArmorSlot();

        slot.group = group;
        slot.transform.translate.set(side * 0.13875F, 1.525F, 0F);
        slot.transform.rotate.set(180F, 0F, side * -5.729F);
        slot.transform.toRad();

        return slot;
    }

    public boolean hasFirstPersonArms()
    {
        return this.getFpMain() != null || this.getFpOffhand() != null;
    }

    public void setup()
    {
        if (this.model instanceof BOBJModel bobjModel)
        {
            ModelSetupQueue.add(bobjModel::setup);
        }

        if (this.model instanceof Model cubicModel)
        {
            boolean bake = !this.config.onCpu.get();

            this.partialVaos = bake && this.hasShapeKeyedGroups(cubicModel);

            if (bake)
            {
                ModelSetupQueue.add(() -> CubicRenderer.processRenderModel(new CubicVAOBuilderRenderer(this.vaos), null, new MatrixStack(), cubicModel));
            }
        }
    }

    public void rebakeGroups(Collection<ModelGroup> groups)
    {
        if (this.vaos.isEmpty() || !(this.model instanceof Model cubicModel))
        {
            return;
        }

        List<ModelGroup> rebaked = new ArrayList<>(groups);

        ModelSetupQueue.add(() ->
        {
            CubicVAOBuilderRenderer builder = new CubicVAOBuilderRenderer(this.vaos);
            MatrixStack stack = new MatrixStack();

            for (ModelGroup group : rebaked)
            {
                Map<String, ModelVAO> groupVaos = this.vaos.remove(group);

                if (groupVaos != null)
                {
                    for (ModelVAO vao : groupVaos.values())
                    {
                        vao.delete();
                    }
                }

                builder.renderGroup(null, stack, group, cubicModel);
            }
        });
    }

    private boolean hasShapeKeyedGroups(Model model)
    {
        for (ModelGroup group : model.getAllGroups())
        {
            for (ModelMesh mesh : group.meshes)
            {
                if (!mesh.data.isEmpty())
                {
                    return true;
                }
            }
        }

        return false;
    }

    public boolean isVAORendered()
    {
        if (!this.getWeldBindings().isEmpty() || this.partialVaos)
        {
            return false;
        }

        return !this.vaos.isEmpty() || this.model instanceof BOBJModel;
    }

    public void delete()
    {
        for (Map<String, ModelVAO> groupVaos : this.vaos.values())
        {
            for (ModelVAO value : groupVaos.values())
            {
                value.delete();
            }
        }

        this.vaos.clear();
        this.weldCache.delete();
    }

    public void fillStencilMap(StencilMap stencilMap, ModelForm form)
    {
        for (RigBone bone : this.model.getRigBones())
        {
            stencilMap.addPicking(form, this.getPickingBone(bone.getBoneName()));
        }
    }

    private String getPickingBone(String bone)
    {
        return this.config.getPickingOverrides().getOrDefault(bone, bone);
    }

    public void captureMatrices(MatrixCache bones)
    {
        BBSProfiler.count(BBSProfiler.Section.CAPTURE_MATRICES);

        if (this.model instanceof Model model)
        {
            MatrixStack stack = new MatrixStack();
            CubicMatrixRenderer renderer = new CubicMatrixRenderer(model);

            CubicRenderer.processRenderModel(renderer, null, stack, model);

            for (ModelGroup group : model.getAllGroups())
            {
                Matrix4f matrix = new Matrix4f(renderer.matrices.get(group.index));
                Matrix4f origin = new Matrix4f(renderer.origins.get(group.index));

                matrix.translate(
                    group.initial.translate.x / 16,
                    group.initial.translate.y / 16,
                    group.initial.translate.z / 16
                );
                matrix.rotateY(MathUtils.PI);
                origin.translate(
                    group.initial.translate.x / 16,
                    group.initial.translate.y / 16,
                    group.initial.translate.z / 16
                );
                origin.rotateY(MathUtils.PI);

                bones.put(group.id, matrix, origin, evaluatedChannelRotation(group.current, group.orient, true));
            }
        }
        else if (this.model instanceof BOBJModel model)
        {
            model.getArmature().setupMatrices();

            for (BOBJBone orderedBone : model.getArmature().orderedBones)
            {
                Matrix4f matrix = new Matrix4f();
                Matrix4f origin = new Matrix4f();

                matrix.rotateY(MathUtils.PI).mul(orderedBone.mat);
                origin.rotateY(MathUtils.PI).mul(orderedBone.originMat);

                bones.put(orderedBone.name, matrix, origin, evaluatedChannelRotation(orderedBone.transform, orderedBone.orient, false));
            }
        }
    }

    private static Vector3f evaluatedChannelRotation(Transform current, Quaternionf orient, boolean degrees)
    {
        if (current.rotationMode == Transform.RotationMode.QUATERNION)
        {
            return null;
        }

        Vector3f radians = degrees
            ? new Vector3f(
                MathUtils.toRad(current.rotate.x),
                MathUtils.toRad(current.rotate.y),
                MathUtils.toRad(current.rotate.z)
            )
            : new Vector3f(current.rotate);

        if (orient != null)
        {
            Quaternionf channels = Matrices.toQuaternionZYXRadians(radians.x, radians.y, radians.z);

            if (Math.abs(channels.dot(orient)) < 0.9999F)
            {
                return null;
            }
        }

        return radians;
    }

    private void captureWelds(List<WeldBinding> bindings, MatrixStack stack, Model model, int light, int overlay, StencilMap stencilMap, ShapeKeys keys)
    {
        for (WeldBinding binding : bindings)
        {
            for (WeldBinding.Layer layer : binding.layers)
            {
                layer.resetCapture();
            }
        }

        CubicCubeRenderer capture = new CubicCubeRenderer(light, overlay, stencilMap, keys);

        capture.setWelds(bindings);
        capture.setCaptureOnly(true);
        CubicRenderer.processRenderModel(capture, null, stack, model);

        for (WeldBinding binding : bindings)
        {
            for (WeldBinding.Layer layer : binding.layers)
            {
                layer.computeSeam();
            }
        }
    }

    private void renderHybrid(MatrixStack stack, ShaderProgram shader, Color color, int light, int overlay, StencilMap stencilMap, ShapeKeys keys, Function<String, Link> textureResolver, Model model, List<WeldBinding> bindings)
    {
        Set<ModelGroup> weldedGroups = this.weldedGroups;

        boolean explicitWeld = stencilMap == null && !(BBSRendering.isIrisShadersEnabled() && BBSRendering.isRenderingWorld());
        ShaderProgram drawShader = explicitWeld ? BBSShaders.getModel() : shader;
        Color cpuOverlay = this.getCpuOverlay(stencilMap, overlay);

        Vector4f slice = this.cpuSlicePlane(drawShader, new Matrix4f(RenderSystem.getModelViewMatrix()).mul(stack.peek().getPositionMatrix()), true);
        boolean cacheable = RenderFrame.isEnabled() && slice == null;
        long key = cacheable ? this.weldKey(model, keys, light, overlay, color, cpuOverlay != null, stencilMap) : 0L;
        WeldGeometryCache.Entry entry = cacheable ? this.weldCache.find(key) : null;
        Set<ModelGroup> cpuGroups;
        BufferBuilder builder = null;

        if (entry == null)
        {
            BBSProfiler.begin(BBSProfiler.Timer.WELDS);

            if (!bindings.isEmpty())
            {
                this.captureWelds(bindings, ROOT, model, light, overlay, stencilMap, keys);
            }

            cpuGroups = slice != null ? this.collectGeometryGroups(model) : this.collectCpuGroups(model, bindings, weldedGroups);

            if (!cpuGroups.isEmpty())
            {
                CubicVAORenderer bake = new CubicVAORenderer(drawShader, this, light, overlay, stencilMap, keys, textureResolver);

                bake.setSlicePlane(slice, this.cpuSliceMask());
                bake.setCpuOverlayActive(cpuOverlay != null);
                bake.setColor(color.r, color.g, color.b, color.a);
                bake.setWelds(bindings);
                bake.setWeldedGroups(weldedGroups);
                bake.setCpuGroups(cpuGroups);
                bake.setHybridPasses(false, true);

                builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
                CubicRenderer.processRenderModel(bake, builder, ROOT, model);
                bake.finish(builder);
                bake.endSlice();
            }

            if (cacheable)
            {
                entry = this.weldCache.acquire(RenderFrame.getEpoch());

                if (entry != null)
                {
                    entry.key = key;
                    entry.valid = true;
                    entry.cpuGroups = cpuGroups;
                    entry.hasGeometry = builder != null;

                    if (builder != null)
                    {
                        entry.vbo.bind();
                        entry.hasGeometry = Bufs.upload(entry.vbo, builder);
                        VertexBuffer.unbind();
                        builder = null;
                    }
                }
            }

            BBSProfiler.end(BBSProfiler.Timer.WELDS);
        }
        else
        {
            cpuGroups = entry.cpuGroups;
        }

        CubicVAORenderer renderProcessor = new CubicVAORenderer(drawShader, this, light, overlay, stencilMap, keys, textureResolver);

        renderProcessor.setCpuOverlayActive(cpuOverlay != null);
        renderProcessor.setColor(color.r, color.g, color.b, color.a);
        renderProcessor.setWelds(bindings);
        renderProcessor.setWeldedGroups(weldedGroups);
        renderProcessor.setCpuGroups(cpuGroups);
        renderProcessor.setHybridPasses(true, false);

        RenderSystem.setShader(() -> drawShader);

        int defaultTexture = RenderSystem.getShaderTexture(0);
        Texture defaultTextureObject = BBSModClient.getTextures().getLastBound();

        CubicRenderer.processRenderModel(renderProcessor, null, stack, model);

        boolean hasGeometry = entry != null ? entry.hasGeometry : builder != null;

        if (!hasGeometry)
        {
            return;
        }

        RenderSystem.setShaderTexture(0, defaultTexture);

        Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(stack.peek().getPositionMatrix());
        Matrix3f normalMat = new Matrix3f(stack.peek().getNormalMatrix());
        GlUniform normalUniform = drawShader.getUniform("NormalMat");

        if (normalUniform != null)
        {
            normalUniform.set(normalMat);
        }

        int previousOverlay = cpuOverlay != null ? FormOverlay.bind(cpuOverlay) : 0;

        this.drawImmediate(builder, entry, drawShader, modelView, normalMat, stencilMap, defaultTextureObject, color.a);

        if (cpuOverlay != null)
        {
            FormOverlay.unbind(previousOverlay);
        }
    }

    private long weldKey(Model model, ShapeKeys keys, int light, int overlay, Color color, boolean cpuOverlayActive, StencilMap stencilMap)
    {
        long hash = 1125899906842597L;

        for (String material : this.materials)
        {
            hash = hash * 31 + (FormMaterialLevels.materialVisible(this.form instanceof ModelForm form ? form : null, material) ? 1 : 0);
        }

        for (ModelGroup group : model.getAllGroups())
        {
            hash = hash * 31 + (group.isVisible() ? 1 : 0);
            hash = hash * 31 + group.current.contentHash();
            hash = hash * 31 + (group.orient == null ? 0 : group.orient.hashCode());
            hash = hash * 31 + (group.offset == null ? 0 : group.offset.hashCode());
            hash = hash * 31 + group.color.getARGBColor();
            hash = hash * 31 + group.overlay.getARGBColor();
            hash = hash * 31 + Float.floatToIntBits(group.lighting);
        }

        hash = hash * 31 + light;
        hash = hash * 31 + overlay;
        hash = hash * 31 + Float.floatToIntBits(color.r);
        hash = hash * 31 + Float.floatToIntBits(color.g);
        hash = hash * 31 + Float.floatToIntBits(color.b);
        hash = hash * 31 + Float.floatToIntBits(color.a);
        hash = hash * 31 + (cpuOverlayActive ? 1 : 0);
        hash = hash * 31 + (stencilMap == null ? 0 : (stencilMap.increment ? 2 : 1));
        hash = hash * 31 + (keys == null ? 0 : keys.shapeKeys.hashCode());

        return hash;
    }

    private void drawImmediate(BufferBuilder builder, WeldGeometryCache.Entry cached, ShaderProgram shader, Matrix4f modelView, Matrix3f normalMat, StencilMap stencilMap, Texture texture, float alpha)
    {
        boolean split = FormTranslucentQueue.needsSplit(shader, stencilMap, texture, alpha);
        boolean whole = !split && FormTranslucentQueue.needsWholeDefer(shader, stencilMap, alpha);
        boolean owned = cached == null;
        VertexBuffer buffer;

        if (owned)
        {
            buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
            buffer.bind();

            if (!Bufs.upload(buffer, builder))
            {
                VertexBuffer.unbind();
                buffer.close();

                return;
            }
        }
        else
        {
            buffer = cached.vbo;
            buffer.bind();
        }

        if (!split && !whole)
        {
            buffer.draw(modelView, RenderSystem.getProjectionMatrix(), shader);
            VertexBuffer.unbind();

            if (owned)
            {
                buffer.close();
            }

            return;
        }

        if (split)
        {
            FormTranslucentQueue.setPassMode(shader, FormTranslucentQueue.PASS_OPAQUE);
            buffer.draw(modelView, RenderSystem.getProjectionMatrix(), shader);
            FormTranslucentQueue.setPassMode(shader, FormTranslucentQueue.PASS_SINGLE);
        }

        VertexBuffer.unbind();

        if (!owned)
        {
            cached.lentEpoch = RenderFrame.getEpoch();
        }

        Vector3f origin = modelView.transformPosition(new Vector3f());

        if (split)
        {
            FormTranslucentQueue.add(new FormTranslucentQueue.VertexBufferCommand(buffer, owned, () -> shader, FormTranslucentQueue.PASS_TRANSLUCENT, true, texture, modelView, normalMat, origin, null, this.isCulling(), null, null));
        }
        else
        {
            FormTranslucentQueue.add(new FormTranslucentQueue.VertexBufferCommand(buffer, owned, () -> shader, FormTranslucentQueue.PASS_SINGLE, true, texture, modelView, normalMat, origin, null, this.isCulling(), null, null));
        }
    }

    private Color getCpuOverlay(StencilMap stencilMap, int overlay)
    {
        if (stencilMap != null || overlay != OverlayTexture.DEFAULT_UV)
        {
            return null;
        }

        Color combined = FormOverlay.combine(this.form instanceof ModelForm form ? form : null, null, null);

        return combined == null ? null : combined.copy();
    }

    private Vector4f cpuSlicePlane(ShaderProgram shader, Matrix4f toEye, boolean hybrid)
    {
        Vector4f eye = FormMasking.getBoneSlicePlane(this.form);
        boolean shaderCuts = shader == BBSShaders.getModel() && !(hybrid && eye != null);

        if (eye == null)
        {
            eye = FormMasking.getSlicePlane();
        }

        if (eye == null || shader == null || shaderCuts)
        {
            return null;
        }

        return new Matrix4f(toEye).transpose().transform(eye);
    }

    private BoneMask cpuSliceMask()
    {
        return FormMasking.getBoneSlicePlane(this.form) == null ? null : FormMasking.getBoneSliceMask();
    }

    private Set<ModelGroup> collectGeometryGroups(Model model)
    {
        Set<ModelGroup> groups = new HashSet<>();

        for (ModelGroup group : model.getAllGroups())
        {
            if (group.isVisible() && (!group.cubes.isEmpty() || !group.meshes.isEmpty()))
            {
                groups.add(group);
            }
        }

        return groups;
    }

    private Set<ModelGroup> collectCpuGroups(Model model, List<WeldBinding> bindings, Set<ModelGroup> weldedGroups)
    {
        Set<ModelGroup> groups = null;

        for (ModelGroup group : model.getAllGroups())
        {
            if (!group.isVisible() || (group.cubes.isEmpty() && group.meshes.isEmpty()))
            {
                continue;
            }

            Map<String, ModelVAO> groupVaos = this.vaos.get(group);

            if ((weldedGroups.contains(group) && WeldBinding.hasActiveSeam(bindings, group)) || groupVaos == null || groupVaos.isEmpty())
            {
                if (groups == null)
                {
                    groups = new HashSet<>();
                }

                groups.add(group);
            }
        }

        return groups == null ? Set.of() : groups;
    }

    public void render(MatrixStack stack, Supplier<ShaderProgram> program, Color color, int light, int overlay, StencilMap stencilMap, ShapeKeys keys, Function<String, Link> textureResolver)
    {
        ShaderProgram shader = program.get();

        if (this.model instanceof Model model)
        {
            List<WeldBinding> bindings = this.getWeldBindings();

            Vector4f slice = this.cpuSlicePlane(shader, RenderSystem.getModelViewMatrix(), false);

            if (this.lattice == null && (!bindings.isEmpty() || (this.partialVaos && !this.vaos.isEmpty())))
            {
                this.renderHybrid(stack, shader, color, light, overlay, stencilMap, keys, textureResolver, model, bindings);
                FormMasking.endGroupSlice(BBSShaders.getModel());
            }
            else if (this.lattice == null && slice == null && this.isVAORendered())
            {
                CubicVAORenderer renderProcessor = new CubicVAORenderer(shader, this, light, overlay, stencilMap, keys, textureResolver);

                renderProcessor.setColor(color.r, color.g, color.b, color.a);
                renderProcessor.setShatter(this.shatterFx == null ? null : ShatterField.forBones(this.shatterFx, stack.peek().getPositionMatrix()));
                CubicRenderer.processRenderModel(renderProcessor, null, stack, model);
                FormMasking.endGroupSlice(shader);
            }
            else
            {
                CubicCubeRenderer renderProcessor = new CubicCubeRenderer(light, overlay, stencilMap, keys);
                renderProcessor.setMaterialVisibility((material) -> FormMaterialLevels.materialVisible(this.form instanceof ModelForm form ? form : null, material));
                Color cpuOverlay = this.getCpuOverlay(stencilMap, overlay);

                renderProcessor.setCpuOverlayActive(cpuOverlay != null);
                renderProcessor.setColor(color.r, color.g, color.b, color.a);
                renderProcessor.setShatter(this.shatterFx == null ? null : ShatterField.forBones(this.shatterFx, stack.peek().getPositionMatrix()));
                renderProcessor.setLattice(this.lattice);
                renderProcessor.setSlicePlane(slice, this.cpuSliceMask());
                RenderSystem.setShader(() -> shader);

                BufferBuilder builder;

                builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
                CubicRenderer.processRenderModel(renderProcessor, builder, stack, model);
                renderProcessor.endSlice();

                int previousOverlay = cpuOverlay != null ? FormOverlay.bind(cpuOverlay) : 0;

                this.drawImmediate(builder, null, shader, new Matrix4f(RenderSystem.getModelViewMatrix()), null, stencilMap, BBSModClient.getTextures().getLastBound(), color.a);

                if (cpuOverlay != null)
                {
                    FormOverlay.unbind(previousOverlay);
                }
            }
        }
        else if (this.model instanceof BOBJModel model)
        {
            List<BOBJModelVAO> vaos = model.getVaos();

            if (!vaos.isEmpty())
            {
                stack.push();
                stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180F));

                model.getArmature().setupMatrices();

                long armatureKey = RenderFrame.isEnabled() ? BOBJModelVAO.armatureKey(model.getArmature()) : Long.MIN_VALUE;

                ModelForm modelForm = this.form instanceof ModelForm form ? form : null;
                boolean hurtFlash = overlay != OverlayTexture.DEFAULT_UV;

                for (BOBJModelVAO vao : vaos)
                {
                    if (!FormMaterialLevels.materialVisible(modelForm, vao.data.mesh.name))
                    {
                        continue;
                    }

                    Texture texture = null;

                    if (textureResolver != null)
                    {
                        Link link = textureResolver.apply(vao.data.mesh.name);

                        if (link != null)
                        {
                            texture = BBSModClient.getTextures().getTexture(link);
                            texture = FormPbr.resolveAlbedo(modelForm, vao.data.mesh.name, link, texture);
                            BBSModClient.getTextures().bindTexture(texture);
                        }
                    }

                    if (texture == null)
                    {
                        texture = BBSModClient.getTextures().getLastBound();
                    }

                    vao.updateMesh(stencilMap, armatureKey);

                    Color overlayColor = stencilMap == null && !hurtFlash
                        ? FormOverlay.combine(modelForm, vao.data.mesh.name, null)
                        : null;
                    int meshOverlay = overlayColor != null ? 0 : overlay;
                    int previousOverlay = overlayColor != null ? FormOverlay.bind(overlayColor) : 0;

                    if (FormTranslucentQueue.needsSplit(shader, stencilMap, texture, color.a))
                    {
                        Matrix4f modelView = ModelVAORenderer.captureModelView(stack);
                        Matrix3f normalMat = new Matrix3f(stack.peek().getNormalMatrix());

                        FormTranslucentQueue.setPassMode(shader, FormTranslucentQueue.PASS_OPAQUE);
                        vao.render(shader, modelView, normalMat, color.r, color.g, color.b, color.a, stencilMap, light, meshOverlay);
                        FormTranslucentQueue.setPassMode(shader, FormTranslucentQueue.PASS_SINGLE);

                        FormTranslucentQueue.add(new FormTranslucentQueue.BOBJCommand(vao, vao.snapshotArmature(), vao.getUploadCount(), texture, modelView, normalMat, color.r, color.g, color.b, color.a, light, meshOverlay, this.isCulling())
                            .overlayColor(overlayColor));
                    }
                    else if (FormTranslucentQueue.needsWholeDefer(shader, stencilMap, color.a))
                    {
                        Matrix4f modelView = ModelVAORenderer.captureModelView(stack);
                        Matrix3f normalMat = new Matrix3f(stack.peek().getNormalMatrix());

                        FormTranslucentQueue.add(new FormTranslucentQueue.BOBJCommand(vao, () -> shader, FormTranslucentQueue.PASS_SINGLE, true, vao.snapshotArmature(), vao.getUploadCount(), texture, modelView, normalMat, color.r, color.g, color.b, color.a, light, meshOverlay, this.isCulling())
                            .overlayColor(overlayColor));
                    }
                    else
                    {
                        vao.render(shader, stack, color.r, color.g, color.b, color.a, stencilMap, light, meshOverlay);
                    }

                    if (overlayColor != null)
                    {
                        FormOverlay.unbind(previousOverlay);
                    }
                }

                stack.pop();
            }
        }
    }
}

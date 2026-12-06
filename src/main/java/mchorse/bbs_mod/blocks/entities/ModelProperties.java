package mchorse.bbs_mod.blocks.entities;

import mchorse.bbs_mod.cubic.animation.ActionConfig;
import mchorse.bbs_mod.cubic.animation.ActionsConfig;
import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.render.model.json.ModelTransformationMode;

public class ModelProperties implements IMapSerializable
{
    private Form form;
    private Form formThirdPerson;
    private Form formInventory;
    private Form formFirstPerson;

    private final Transform transform = new Transform();
    private final Transform transformThirdPerson = new Transform();
    private final Transform transformInventory = new Transform();
    private final Transform transformFirstPerson = new Transform();

    private final ModelBody body = new ModelBody();
    private final ModelEquipment equipment = new ModelEquipment();

    private boolean enabled = true;
    private boolean global;
    private boolean shadow;
    private boolean lookAt;

    private String animationName = "";
    private ActionConfig.PlaybackMode animationMode = ActionConfig.PlaybackMode.LOOP;
    private float animationSpeed = 1F;
    private boolean redstoneTrigger;

    public Form getForm()
    {
        return this.form;
    }

    protected Form processForm(Form form)
    {
        if (form != null)
        {
            form.playMain();
        }

        return form;
    }

    public void setForm(Form form)
    {
        this.form = this.processForm(form);
        this.applyAnimationToForm(false);
    }

    public String getAnimationName()
    {
        return this.animationName;
    }

    public void setAnimationName(String animationName)
    {
        String next = animationName == null ? "" : animationName;

        if (next.equals(this.animationName))
        {
            return;
        }

        this.animationName = next;

        if (this.animationName.isEmpty())
        {
            if (this.form instanceof ModelForm modelForm)
            {
                modelForm.actions.get().actions.remove("idle");
                modelForm.restartActions();
            }
        }
        else
        {
            this.applyAnimationToForm(false);

            if (this.form instanceof ModelForm modelForm)
            {
                modelForm.restartActions();
            }
        }
    }

    public ActionConfig.PlaybackMode getAnimationMode()
    {
        return this.animationMode;
    }

    public void setAnimationMode(ActionConfig.PlaybackMode animationMode)
    {
        this.animationMode = animationMode == null ? ActionConfig.PlaybackMode.LOOP : animationMode;
        this.applyAnimationToForm(false);

        if (this.form instanceof ModelForm modelForm)
        {
            modelForm.restartActions();
        }
    }

    public float getAnimationSpeed()
    {
        return this.animationSpeed;
    }

    public void setAnimationSpeed(float animationSpeed)
    {
        this.animationSpeed = Float.isFinite(animationSpeed) ? Math.max(-10F, Math.min(10F, animationSpeed)) : 1F;
        this.applyAnimationToForm(false);
    }

    public boolean isRedstoneTrigger()
    {
        return this.redstoneTrigger;
    }

    public void setRedstoneTrigger(boolean redstoneTrigger)
    {
        this.redstoneTrigger = redstoneTrigger;
        this.applyAnimationToForm(false);
    }

    public void applyAnimationToForm(boolean pausedByRedstone)
    {
        if (!(this.form instanceof ModelForm modelForm) || this.animationName == null || this.animationName.isEmpty())
        {
            return;
        }

        ActionsConfig actions = modelForm.actions.get();
        ActionConfig idle = actions.getConfig("idle");

        if (idle == null)
        {
            idle = new ActionConfig("idle");
            actions.actions.put("idle", idle);
        }

        idle.name = this.animationName;
        idle.mode = this.animationMode;
        idle.loop = this.animationMode != ActionConfig.PlaybackMode.ONE_SHOT;
        idle.speed = pausedByRedstone ? 0F : this.animationSpeed;
    }

    public Form getFormThirdPerson()
    {
        return this.formThirdPerson;
    }

    public void setFormThirdPerson(Form form)
    {
        this.formThirdPerson = this.processForm(form);
    }

    public Form getFormInventory()
    {
        return this.formInventory;
    }

    public void setFormInventory(Form form)
    {
        this.formInventory = this.processForm(form);
    }

    public Form getFormFirstPerson()
    {
        return this.formFirstPerson;
    }

    public void setFormFirstPerson(Form form)
    {
        this.formFirstPerson = this.processForm(form);
    }

    public Transform getTransform()
    {
        return this.transform;
    }

    public Transform getTransformThirdPerson()
    {
        return this.transformThirdPerson;
    }

    public Transform getTransformInventory()
    {
        return this.transformInventory;
    }

    public Transform getTransformFirstPerson()
    {
        return this.transformFirstPerson;
    }

    public ModelBody getBody()
    {
        return this.body;
    }

    public ModelEquipment getEquipment()
    {
        return this.equipment;
    }

    public boolean isEnabled()
    {
        return this.enabled;
    }

    public void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
    }

    public boolean isGlobal()
    {
        return this.global;
    }

    public void setGlobal(boolean global)
    {
        this.global = global;
    }

    public boolean isShadow()
    {
        return this.shadow;
    }

    public void setShadow(boolean shadow)
    {
        this.shadow = shadow;
    }

    public boolean isLookAt()
    {
        return this.lookAt;
    }

    public void setLookAt(boolean lookAt)
    {
        this.lookAt = lookAt;
    }

    public Form getForm(ModelTransformationMode mode)
    {
        Form form = this.form;

        if (mode == ModelTransformationMode.GUI && this.formInventory != null)
        {
            form = this.formInventory;
        }
        else if ((mode == ModelTransformationMode.THIRD_PERSON_LEFT_HAND || mode == ModelTransformationMode.THIRD_PERSON_RIGHT_HAND) && this.formThirdPerson != null)
        {
            form = this.formThirdPerson;
        }
        else if ((mode == ModelTransformationMode.FIRST_PERSON_LEFT_HAND || mode == ModelTransformationMode.FIRST_PERSON_RIGHT_HAND) && this.formFirstPerson != null)
        {
            form = this.formFirstPerson;
        }

        return form;
    }

    public Transform getTransform(ModelTransformationMode mode)
    {
        Transform transform = this.transformThirdPerson;

        if (mode == ModelTransformationMode.GUI)
        {
            transform = this.transformInventory;
        }
        else if (mode == ModelTransformationMode.FIRST_PERSON_LEFT_HAND || mode == ModelTransformationMode.FIRST_PERSON_RIGHT_HAND)
        {
            transform = this.transformFirstPerson;
        }
        else if (mode == ModelTransformationMode.GROUND)
        {
            transform = this.transform;
        }

        return transform;
    }

    @Override
    public void fromData(MapType data)
    {
        this.form = this.processForm(FormUtils.fromData(data.getMap("form")));
        this.formThirdPerson = this.processForm(FormUtils.fromData(data.getMap("formThirdPerson")));
        this.formInventory = this.processForm(FormUtils.fromData(data.getMap("formInventory")));
        this.formFirstPerson = this.processForm(FormUtils.fromData(data.getMap("formFirstPerson")));

        this.transform.fromData(data.getMap("transform"));
        this.transformThirdPerson.fromData(data.getMap("transformThirdPerson"));
        this.transformInventory.fromData(data.getMap("transformInventory"));
        this.transformFirstPerson.fromData(data.getMap("transformFirstPerson"));

        this.body.fromData(data.getMap("body"));
        this.equipment.fromData(data.getMap("equipment"));

        if (data.has("enabled")) this.enabled = data.getBool("enabled");
        this.shadow = data.getBool("shadow");
        this.global = data.getBool("global");
        this.lookAt = data.getBool("look_at");

        this.animationName = data.has("animation_name") ? data.getString("animation_name") : "";
        this.animationMode = data.has("animation_mode") ? ActionConfig.PlaybackMode.parse(data.getString("animation_mode")) : ActionConfig.PlaybackMode.LOOP;
        this.animationSpeed = data.has("animation_speed") ? data.getFloat("animation_speed") : 1F;
        this.redstoneTrigger = data.has("redstone_trigger") && data.getBool("redstone_trigger");

        this.applyAnimationToForm(this.redstoneTrigger);
    }

    @Override
    public void toData(MapType data)
    {
        data.put("form", FormUtils.toData(this.form));
        data.put("formThirdPerson", FormUtils.toData(this.formThirdPerson));
        data.put("formInventory", FormUtils.toData(this.formInventory));
        data.put("formFirstPerson", FormUtils.toData(this.formFirstPerson));

        data.put("transform", this.transform.toData());
        data.put("transformThirdPerson", this.transformThirdPerson.toData());
        data.put("transformInventory", this.transformInventory.toData());
        data.put("transformFirstPerson", this.transformFirstPerson.toData());

        data.put("body", this.body.toData());
        data.put("equipment", this.equipment.toData());

        data.putBool("enabled", this.enabled);
        data.putBool("shadow", this.shadow);
        data.putBool("global", this.global);
        data.putBool("look_at", this.lookAt);

        data.putString("animation_name", this.animationName);
        data.putString("animation_mode", this.animationMode.name());
        data.putFloat("animation_speed", this.animationSpeed);
        data.putBool("redstone_trigger", this.redstoneTrigger);
    }

    public void update(IEntity entity)
    {
        if (this.form != null)
        {
            this.form.update(entity);
        }

        if (this.formThirdPerson != null)
        {
            this.formThirdPerson.update(entity);
        }

        if (this.formInventory != null)
        {
            this.formInventory.update(entity);
        }

        if (this.formFirstPerson != null)
        {
            this.formFirstPerson.update(entity);
        }
    }
}
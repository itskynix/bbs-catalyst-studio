package mchorse.bbs_mod.cinebar;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mchorse.bbs_mod.utils.VersionCompat;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.AnchorForm;
import mchorse.bbs_mod.forms.forms.BillboardForm;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ItemForm;
import mchorse.bbs_mod.forms.forms.LabelForm;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.ParticleForm;
import mchorse.bbs_mod.forms.states.AnimationState;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class CineBlockbusterImporter
{
    private static final String[] INTERPS = {
        "linear", "quad_in", "quad_out", "quad_inout", "cubic_in", "cubic_out", "cubic_inout",
        "exp_in", "exp_out", "exp_inout", "back_in", "back_out", "back_inout",
        "elastic_in", "elastic_out", "elastic_inout", "bounce_in", "bounce_out", "bounce_inout",
        "sine_in", "sine_out", "sine_inout", "quart_in", "quart_out", "quart_inout",
        "quint_in", "quint_out", "quint_inout", "circle_in", "circle_out", "circle_inout"
    };

    public record Result(Form form, String summary, List<String> warnings)
    {}

    private final List<String> warnings = new ArrayList<>();
    private final List<String> notes = new ArrayList<>();

    private CineBlockbusterImporter()
    {}

    public static boolean looksLikeMorph(String text)
    {
        String t = text == null ? "" : text.trim();

        return t.startsWith("{") && t.endsWith("}") && t.contains("Name:") && !t.contains("@tick") && !t.contains("animate(");
    }

    public static Result convert(String snbt)
    {
        NbtCompound tag;

        try
        {
            tag = StringNbtReader.parse(snbt.trim());
        }
        catch (Exception e)
        {
            throw new IllegalArgumentException("Blockbuster kodu okunamadi (SNBT hatasi): " + e.getMessage());
        }

        CineBlockbusterImporter importer = new CineBlockbusterImporter();
        Form form = importer.morph(tag, 0);

        if (form == null)
        {
            throw new IllegalArgumentException("Bu kodda morph bulunamadi.");
        }

        StringBuilder summary = new StringBuilder();

        summary.append("Donusturulen: ").append(describe(form));

        for (String note : importer.notes) summary.append("\n - ").append(note);

        return new Result(form, summary.toString(), importer.warnings);
    }

    public record MotionKey(float tick, Pose pose, float[] scale, IInterp interp)
    {}

    public record Motion(List<MotionKey> keys, int duration, String summary, List<String> warnings)
    {}

    public static Motion motion(String snbt)
    {
        NbtCompound tag;

        try
        {
            tag = StringNbtReader.parse(snbt.trim());
        }
        catch (Exception e)
        {
            throw new IllegalArgumentException("Blockbuster kodu okunamadi (SNBT hatasi): " + e.getMessage());
        }

        CineBlockbusterImporter importer = new CineBlockbusterImporter();
        List<NbtCompound> morphs = new ArrayList<>();
        List<Float> durations = new ArrayList<>();
        boolean sequencer = tag.getString("Name").equals("sequencer");

        if (sequencer)
        {
            NbtList list = tag.getList("List", NbtElement.COMPOUND_TYPE);

            for (int i = 0; i < list.size(); i++)
            {
                NbtCompound entry = list.getCompound(i);

                morphs.add(entry.getCompound("Morph"));
                durations.add(Math.max(1F, entry.contains("Duration") ? entry.getFloat("Duration") : 10F));
            }

            if (tag.getBoolean("Random") || tag.getBoolean("TrulyRandom") || tag.getBoolean("Reverse"))
            {
                importer.warnings.add("Sequencer rastgele/ters sira kullaniyordu; sirayla aktarildi.");
            }
        }
        else
        {
            morphs.add(tag);
            durations.add(Math.max(1F, (float) tag.getCompound("Animation").getInt("Duration")));
        }

        if (morphs.isEmpty()) throw new IllegalArgumentException("Bu kodda animasyon adimi bulunamadi.");

        List<MotionKey> keys = new ArrayList<>();
        Pose previousPose = new Pose();
        float[] previousScale = {1F, 1F, 1F};
        float tick = 0F;
        int parts = 0;

        for (int i = 0; i < morphs.size(); i++)
        {
            NbtCompound morph = morphs.get(i);
            float[] scale = {1F, 1F, 1F};
            Pose pose = importer.motionPose(morph, scale, i + 1);
            NbtCompound animation = morph.getCompound("Animation");
            float duration = durations.get(i);
            float blend = animation.getBoolean("Animates") ? Math.min(Math.max(0, animation.getInt("Duration")), duration) : 0F;
            IInterp interp = interp(animation.getInt("Interp"));

            if (morph.contains("BodyParts", NbtElement.LIST_TYPE)) parts += morph.getList("BodyParts", NbtElement.COMPOUND_TYPE).size();

            if (blend > 0F)
            {
                keys.add(new MotionKey(tick, previousPose.copy(), previousScale.clone(), interp));
            }

            keys.add(new MotionKey(tick + blend, pose, scale, Interpolations.STEP));
            importer.notes.add("Adim " + (i + 1) + ": tick " + Math.round(tick) + ", " + Math.round(duration) + " tick"
                + (blend > 0F ? ", gecis " + Math.round(blend) + " tick " + interpName(animation.getInt("Interp")) : ", gecissiz"));

            previousPose = pose;
            previousScale = scale;
            tick += duration;
        }

        int total = Math.max(1, Math.round(tick));
        int loop = tag.getInt("Loop");

        if (sequencer && loop != 1)
        {
            MotionKey first = keys.get(0);

            keys.add(new MotionKey(total, first.pose().copy(), first.scale().clone(), Interpolations.STEP));
            importer.notes.add("Sequencer dongulu: 1 tur (" + total + " tick) eklendi; tekrar icin oynatma cubugunu sona alip tekrar uygula.");
        }
        else
        {
            keys.add(new MotionKey(total, previousPose.copy(), previousScale.clone(), Interpolations.STEP));
        }

        if (parts > 0) importer.notes.add(parts + " govde parcasi (model/skin) atlandi: sadece animasyon aktarildi, karakterin gorunusu degismez.");

        StringBuilder summary = new StringBuilder("Animasyon: " + morphs.size() + " adim, " + total + " tick");

        for (String note : importer.notes) summary.append("\n - ").append(note);

        return new Motion(keys, total, summary.toString(), importer.warnings);
    }

    private Pose motionPose(NbtCompound morph, float[] scale, int step)
    {
        Pose pose = new Pose();
        String named = morph.getString("Pose");
        String key = morph.getString("Name");

        key = key.contains(".") ? key.substring(key.indexOf('.') + 1) : key;

        if (!named.isEmpty())
        {
            Pose fromModel = this.findNamedPose(key, named);

            if (fromModel != null)
            {
                pose = fromModel;
            }
            else if (!builtinPose(named, pose, scale))
            {
                this.warnings.add("Adim " + step + ": poz '" + named + "' tanimsiz (1.12 model.json'da). Notr poz kullanildi; gercek pozu istersen sadece "
                    + key + "/model.json dosyasini BBS assets/models/" + key + "/ icine koy.");
            }
            else
            {
                this.notes.add("Poz '" + named + "' yaklasik olarak uretildi" + (scale[1] != 1F ? " (govde ezilme/esneme olcegi)" : ""));
            }
        }

        if (morph.contains("CustomPose", NbtElement.COMPOUND_TYPE))
        {
            NbtCompound poses = morph.getCompound("CustomPose").getCompound("Poses");

            for (String limb : poses.getKeys())
            {
                NbtCompound t = poses.getCompound(limb);

                this.limb(pose.getOrCreate(limb), floats(t, "P", 0F), floats(t, "R", 0F), floats(t, "S", 1F));
            }
        }

        return pose;
    }

    private Pose findNamedPose(String key, String named)
    {
        Pose pose = this.namedPose(key, named);

        if (pose != null) return pose;

        String last = key.contains("/") ? key.substring(key.lastIndexOf('/') + 1) : key;
        File found = find(new File(BBSMod.getAssetsFolder(), "models"), "model.json", 3);

        if (found != null && found.getParentFile().getName().equalsIgnoreCase(last))
        {
            File models = new File(BBSMod.getAssetsFolder(), "models");

            return this.namedPose(models.toPath().relativize(found.getParentFile().toPath()).toString().replace('\\', '/'), named);
        }

        return null;
    }

    private static boolean builtinPose(String name, Pose pose, float[] scale)
    {
        String n = name.toLowerCase(Locale.ROOT);

        if (n.equals("default") || n.equals("standing") || n.equals("stand") || n.equals("normal") || n.equals("idle") || n.equals("none"))
        {
            return true;
        }

        if (n.contains("squish") || n.contains("squash") || n.contains("ezil"))
        {
            scale[0] = 1.3F; scale[1] = 0.65F; scale[2] = 1.3F;
            return true;
        }

        if (n.contains("stretch") || n.contains("jump") || n.contains("esne"))
        {
            scale[0] = 0.85F; scale[1] = 1.3F; scale[2] = 0.85F;
            return true;
        }

        if (n.contains("sneak") || n.contains("crouch"))
        {
            rot(pose, "body", 28, 0, 0);
            rot(pose, "head", -15, 0, 0);
            rot(pose, "right_arm", 23, 0, 0);
            rot(pose, "left_arm", 23, 0, 0);
            return true;
        }

        if (n.contains("sit") || n.contains("riding") || n.contains("ride"))
        {
            pose.getOrCreate("anchor").translate.set(0, -10, 0);
            rot(pose, "right_leg", 90, 0, 0);
            rot(pose, "left_leg", 90, 0, 0);
            return true;
        }

        if (n.contains("sleep") || n.contains("lying") || n.contains("lay"))
        {
            pose.getOrCreate("anchor").translate.set(0, -10, 0);
            rot(pose, "anchor", -90, 0, 0);
            return true;
        }

        if (n.contains("fly") || n.contains("swim"))
        {
            rot(pose, "anchor", -80, 0, 0);
            rot(pose, "head", 60, 0, 0);
            return true;
        }

        if (n.contains("dab"))
        {
            rot(pose, "head", 30, 30, 0);
            rot(pose, "right_arm", -120, 0, 40);
            rot(pose, "left_arm", -120, 0, -60);
            return true;
        }

        if (n.contains("wave"))
        {
            rot(pose, "right_arm", -160, 0, 0);
            return true;
        }

        return false;
    }

    private static void rot(Pose pose, String bone, float x, float y, float z)
    {
        pose.getOrCreate(bone).rotate.set((float) Math.toRadians(x), (float) Math.toRadians(y), (float) Math.toRadians(z));
    }

    private static String interpName(int index)
    {
        return index >= 0 && index < INTERPS.length ? INTERPS[index] : "linear";
    }

    private Form morph(NbtCompound tag, int depth)
    {
        if (tag == null || depth > 16) return null;

        String name = tag.getString("Name");
        Form form;

        if (name.equals("sequencer"))
        {
            form = this.sequencer(tag, depth);
        }
        else if (name.startsWith("blockbuster.") || name.startsWith("chameleon."))
        {
            form = this.model(tag, name, depth);
        }
        else if (name.equals("item"))
        {
            ItemForm item = new ItemForm();

            if (tag.contains("Stack", NbtElement.COMPOUND_TYPE)) item.stack.set(VersionCompat.stackFromNbt(tag.getCompound("Stack")));
            else if (tag.contains("Item", NbtElement.COMPOUND_TYPE)) item.stack.set(VersionCompat.stackFromNbt(tag.getCompound("Item")));

            form = item;
        }
        else if (name.equals("block"))
        {
            BlockForm block = new BlockForm();
            String id = tag.contains("Block", NbtElement.STRING_TYPE) ? tag.getString("Block") : "minecraft:stone";
            Identifier identifier = Ids.of(id.contains(":") ? id : "minecraft:" + id);

            if (Registries.BLOCK.containsId(identifier)) block.blockState.set(Registries.BLOCK.get(identifier).getDefaultState());
            else this.warnings.add("Blok bulunamadi: " + id + " (1.12 blok idleri 1.20'de degismis olabilir)");

            form = block;
        }
        else if (name.equals("label"))
        {
            LabelForm label = new LabelForm();

            label.text.set(tag.contains("Label") ? tag.getString("Label") : tag.getString("Text"));
            form = label;
        }
        else if (name.equals("image"))
        {
            BillboardForm billboard = new BillboardForm();
            Link link = this.texture(tag.get("Texture"), "");

            if (link != null) billboard.texture.set(link);

            form = billboard;
        }
        else if (name.equals("snowstorm") || name.equals("particle"))
        {
            ParticleForm particle = new ParticleForm();
            String scheme = tag.getString("Scheme");

            particle.effect.set(scheme.isEmpty() ? "default_placeholder" : scheme);

            if (!scheme.isEmpty() && !new File(CineParticleLibrary.particlesFolder(), scheme + ".json").exists())
            {
                this.warnings.add("Partikel '" + scheme + "' BBS'te yok: config/blockbuster/snowstorm/" + scheme + ".json dosyasini BBS assets/particles klasorune kopyala.");
            }

            form = particle;
        }
        else if (name.contains(":") || name.equals("player"))
        {
            MobForm mob = new MobForm();

            mob.mobID.set(name.equals("player") ? "minecraft:player" : name);

            if (tag.contains("EntityData", NbtElement.COMPOUND_TYPE)) mob.mobNBT.set(tag.getCompound("EntityData").toString());

            form = mob;
        }
        else
        {
            form = new AnchorForm();
            this.warnings.add("Desteklenmeyen morph '" + name + "' bos bir anchor olarak eklendi.");
        }

        if (tag.contains("BodyParts", NbtElement.LIST_TYPE))
        {
            this.bodyParts(form, tag.getList("BodyParts", NbtElement.COMPOUND_TYPE), depth);
        }

        return form;
    }

    private Form model(NbtCompound tag, String name, int depth)
    {
        boolean chameleon = name.startsWith("chameleon.");
        String key = name.substring(name.indexOf('.') + 1);
        ModelForm form = new ModelForm();
        String model = this.modelId(key);

        form.model.set(model);

        if (tag.contains("Skin"))
        {
            Link texture = this.texture(tag.get("Skin"), key);

            if (texture != null) form.texture.set(texture);
        }

        Pose pose = this.pose(tag, model);

        if (pose != null)
        {
            form.pose.set(pose);
        }

        if (tag.contains("Scale"))
        {
            float scale = tag.getFloat("Scale");

            form.transform.get().scale.set(scale, scale, scale);
        }

        this.notes.add((chameleon ? "Chameleon" : "Blockbuster") + " model '" + key + "' -> BBS model '" + model + "'");

        return form;
    }

    private Pose pose(NbtCompound tag, String model)
    {
        Pose pose = null;
        String named = tag.getString("Pose");

        if (!named.isEmpty())
        {
            pose = this.namedPose(model, named);

            if (pose == null) this.warnings.add("Poz '" + named + "' bulunamadi (" + model + "/model.json yok veya pozu icermiyor), varsayilan poz kullanildi.");
        }

        if (tag.contains("CustomPose", NbtElement.COMPOUND_TYPE))
        {
            NbtCompound custom = tag.getCompound("CustomPose");

            if (custom.contains("Poses", NbtElement.COMPOUND_TYPE))
            {
                NbtCompound poses = custom.getCompound("Poses");

                if (pose == null) pose = new Pose();

                for (String limb : poses.getKeys())
                {
                    NbtCompound t = poses.getCompound(limb);

                    this.limb(pose.getOrCreate(limb), floats(t, "P", 0F), floats(t, "R", 0F), floats(t, "S", 1F));
                }
            }
        }

        return pose;
    }

    private Pose namedPose(String model, String named)
    {
        File json = new File(BBSMod.getAssetsFolder(), "models/" + model + "/model.json");

        if (!json.exists()) return null;

        try
        {
            JsonObject root = JsonParser.parseString(Files.readString(json.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();

            if (!root.has("poses") || !root.getAsJsonObject("poses").has(named)) return null;

            JsonObject limbs = root.getAsJsonObject("poses").getAsJsonObject(named).getAsJsonObject("limbs");
            Pose pose = new Pose();

            for (String limb : limbs.keySet())
            {
                JsonObject t = limbs.getAsJsonObject(limb);

                this.limb(pose.getOrCreate(limb), json(t, "translate", 0F), json(t, "rotate", 0F), json(t, "scale", 1F));
            }

            this.notes.add("Blockbuster pozu '" + named + "' model.json'dan okundu");

            return pose;
        }
        catch (Exception e)
        {
            return null;
        }
    }

    private void limb(PoseTransform transform, float[] p, float[] r, float[] s)
    {
        transform.translate.set(p[0], -p[1], -p[2]);
        transform.rotate.set((float) Math.toRadians(r[0]), (float) Math.toRadians(-r[1]), (float) Math.toRadians(-r[2]));
        transform.scale.set(s[0], s[1], s[2]);
    }

    private void bodyParts(Form parent, NbtList list, int depth)
    {
        for (int i = 0; i < list.size(); i++)
        {
            NbtCompound part = list.getCompound(i);

            if (part.contains("Enabled") && !part.getBoolean("Enabled")) continue;

            Form child = this.morph(part.getCompound("Morph"), depth + 1);

            if (child == null) continue;

            BodyPart bodyPart = new BodyPart("bb_" + i);
            float[] t = floats(part, "T", 0F);
            float[] s = floats(part, "S", 1F);
            float[] r = part.contains("R") ? floats(part, "R", 0F) : new float[] {180F, 0F, 0F};

            Matrix3f matrix = new Matrix3f().rotateX((float) Math.PI)
                .rotateZ((float) Math.toRadians(r[2])).rotateY((float) Math.toRadians(r[1])).rotateX((float) Math.toRadians(r[0]));
            Vector3f euler = matrix.getEulerAnglesZYX(new Vector3f());

            child.transform.get().translate.set(t[0], -t[1], -t[2]);
            child.transform.get().rotate.set(clean(euler.x), clean(euler.y), clean(euler.z));
            child.transform.get().scale.set(s[0], s[1], s[2]);

            bodyPart.setForm(child);
            bodyPart.bone.set(part.getString("Limb"));
            bodyPart.useTarget.set(part.getBoolean("Target"));
            parent.parts.addBodyPart(bodyPart);
        }
    }

    private Form sequencer(NbtCompound tag, int depth)
    {
        NbtList list = tag.getList("List", NbtElement.COMPOUND_TYPE);
        List<Form> forms = new ArrayList<>();
        List<Float> durations = new ArrayList<>();
        List<NbtCompound> morphs = new ArrayList<>();

        for (int i = 0; i < list.size(); i++)
        {
            NbtCompound entry = list.getCompound(i);
            NbtCompound morph = entry.getCompound("Morph");
            Form form = this.morph(morph, depth + 1);

            if (form == null) continue;

            forms.add(form);
            morphs.add(morph);
            durations.add(Math.max(1F, entry.contains("Duration") ? entry.getFloat("Duration") : 10F));

            if (entry.getFloat("Random") > 0F)
            {
                this.warnings.add("Sequencer adim " + (i + 1) + ": rastgele sure (Random) sabit sureye cevrildi.");
            }
        }

        if (forms.isEmpty())
        {
            this.warnings.add("Sequencer bos.");

            return new AnchorForm();
        }

        if (tag.getBoolean("Random") || tag.getBoolean("TrulyRandom") || tag.getBoolean("Reverse"))
        {
            this.warnings.add("Sequencer rastgele/ters sira kullaniyordu; BBS'te sirayla oynatiliyor.");
        }

        int loop = tag.getInt("Loop");
        int total = 0;

        for (float duration : durations) total += Math.round(duration);

        boolean sameModel = true;

        for (Form form : forms)
        {
            if (!(form instanceof ModelForm m) || !m.model.get().equals(((ModelForm) forms.get(0)).model.get()))
            {
                sameModel = false;
            }
        }

        if (sameModel)
        {
            ModelForm base = (ModelForm) FormUtils.copy(forms.get(0));
            AnimationState state = new AnimationState("blockbuster_sequence");

            state.customId.set("blockbuster_sequence");
            state.main.set(true);
            state.looping.set(loop != 1);
            state.duration.set(Math.max(1, total));
            base.states.add(state);

            @SuppressWarnings("unchecked")
            KeyframeChannel<Pose> channel = (KeyframeChannel<Pose>) state.properties.getOrCreate(base, TrackId.property("", "pose"));
            float tick = 0F;

            if (channel != null)
            {
                for (int i = 0; i < forms.size(); i++)
                {
                    ModelForm step = (ModelForm) forms.get(i);
                    NbtCompound animation = morphs.get(i).getCompound("Animation");
                    int blend = animation.getBoolean("Animates") ? Math.max(0, animation.getInt("Duration")) : 0;
                    IInterp interp = interp(animation.getInt("Interp"));
                    float at = i == 0 ? 0F : tick + Math.min(blend, durations.get(i));

                    if (i > 0 && blend > 0)
                    {
                        int hold = channel.insert(tick, ((ModelForm) forms.get(i - 1)).pose.get().copy());
                        channel.get(hold).getInterpolation().setInterp(interp);
                    }

                    int index = channel.insert(at, step.pose.get().copy());

                    channel.get(index).getInterpolation().setInterp(blend > 0 ? interp : Interpolations.STEP);
                    tick += durations.get(i);
                }

                int end = channel.insert(total, forms.get(0) instanceof ModelForm first ? first.pose.get().copy() : new Pose());

                channel.get(end).getInterpolation().setInterp(Interpolations.STEP);
            }

            this.notes.add("Sequencer (" + forms.size() + " adim, " + total + " tick" + (loop == 1 ? ", bir kez" : ", dongu") + ") -> BBS animasyon durumu 'blockbuster_sequence' (otomatik oynar)");

            return base;
        }

        AnchorForm root = new AnchorForm();
        AnimationState state = new AnimationState("blockbuster_sequence");

        state.customId.set("blockbuster_sequence");
        state.main.set(true);
        state.looping.set(loop != 1);
        state.duration.set(Math.max(1, total));
        root.states.add(state);

        for (int i = 0; i < forms.size(); i++)
        {
            BodyPart part = new BodyPart("bb_seq_" + i);

            part.setForm(forms.get(i));
            root.parts.addBodyPart(part);
        }

        float tick = 0F;

        for (int i = 0; i < forms.size(); i++)
        {
            Form step = forms.get(i);
            @SuppressWarnings("unchecked")
            KeyframeChannel<Boolean> visible = (KeyframeChannel<Boolean>) state.properties.getOrCreate(root, TrackId.property(FormUtils.getPath(step), "visible"));

            if (visible == null) continue;

            if (i > 0)
            {
                int hidden = visible.insert(0F, false);
                visible.get(hidden).getInterpolation().setInterp(Interpolations.STEP);
            }

            int on = visible.insert(tick, true);
            visible.get(on).getInterpolation().setInterp(Interpolations.STEP);

            int off = visible.insert(tick + durations.get(i), false);
            visible.get(off).getInterpolation().setInterp(Interpolations.STEP);

            tick += durations.get(i);
        }

        this.notes.add("Sequencer farkli morphlar iceriyor: her adim ayri bir govde parcasi, sirayla gorunur (" + total + " tick)");

        return root;
    }

    private String modelId(String key)
    {
        List<String> available = new ArrayList<>();

        try
        {
            available = BBSModClient.getModels().getAvailableKeys();
        }
        catch (Throwable e)
        {}

        for (String id : available) if (id.equals(key)) return id;
        for (String id : available) if (id.equalsIgnoreCase(key)) return id;

        String last = key.contains("/") ? key.substring(key.lastIndexOf('/') + 1) : key;

        for (String id : available)
        {
            String idLast = id.contains("/") ? id.substring(id.lastIndexOf('/') + 1) : id;

            if (idLast.equalsIgnoreCase(last)) return id;
        }

        File folder = new File(BBSMod.getAssetsFolder(), "models/" + key);

        if (new File(folder, "model.json").exists() && !hasLoadableModel(folder))
        {
            this.warnings.add("'" + key + "' Blockbuster model.json formatinda: BBS bunu dogrudan acamaz. Blockbench'te acip .bbs.json veya .geo.json olarak ayni klasore kaydet.");
        }
        else
        {
            this.warnings.add("Model '" + key + "' BBS'te yok: 1.12'deki model klasorunu (config/blockbuster/models/" + key + " veya config/chameleon/models/" + key + ") BBS assets/models/" + key + " klasorune kopyala.");
        }

        return key;
    }

    private static boolean hasLoadableModel(File folder)
    {
        File[] files = folder.listFiles();

        if (files == null) return false;

        for (File file : files)
        {
            String n = file.getName().toLowerCase(Locale.ROOT);

            if (n.endsWith(".bbs.json") || n.endsWith(".bobj") || n.endsWith(".geo.json") || n.endsWith(".jem") || n.endsWith(".vox")) return true;
        }

        return false;
    }

    private Link texture(NbtElement element, String model)
    {
        String rl = null;

        if (element instanceof NbtCompound compound)
        {
            if (compound.contains("Path", NbtElement.STRING_TYPE)) rl = compound.getString("Path");
            else if (compound.contains("Path", NbtElement.LIST_TYPE))
            {
                NbtList paths = compound.getList("Path", NbtElement.STRING_TYPE);

                if (!paths.isEmpty()) rl = paths.getString(0);
                if (paths.size() > 1) this.warnings.add("Coklu skin (katmanli) sadece ilk katmanla alindi.");
            }
        }
        else if (element != null)
        {
            rl = element.asString();
        }

        if (rl == null || rl.isEmpty()) return null;

        int colon = rl.indexOf(':');
        String domain = colon < 0 ? "minecraft" : rl.substring(0, colon);
        String path = colon < 0 ? rl : rl.substring(colon + 1);

        if (domain.equals("minecraft"))
        {
            return Link.create("minecraft:" + path);
        }

        String file = path.contains("/") ? path.substring(path.lastIndexOf('/') + 1) : path;
        String folder = path.contains("/") ? path.substring(0, path.lastIndexOf('/')) : model;
        File assets = new File(BBSMod.getAssetsFolder(), "models");
        String[] candidates = {
            folder + "/skins/" + file, folder + "/" + file, folder + "/textures/" + file,
            folder.toLowerCase(Locale.ROOT) + "/skins/" + file, folder.toLowerCase(Locale.ROOT) + "/" + file
        };

        for (String candidate : candidates)
        {
            if (new File(assets, candidate).exists()) return Link.assets("models/" + candidate);
        }

        File found = find(new File(assets, folder), file, 4);

        if (found != null)
        {
            return Link.assets("models/" + assets.toPath().relativize(found.toPath()).toString().replace('\\', '/'));
        }

        this.warnings.add("Skin '" + rl + "' bulunamadi: dosyayi BBS assets/models/" + folder + "/skins/" + file + " olarak kopyala.");

        return Link.assets("models/" + folder + "/skins/" + file);
    }

    private static File find(File folder, String name, int depth)
    {
        if (depth < 0 || folder == null || !folder.isDirectory()) return null;

        File[] files = folder.listFiles();

        if (files == null) return null;

        for (File file : files) if (file.isFile() && file.getName().equalsIgnoreCase(name)) return file;

        for (File file : files)
        {
            if (file.isDirectory())
            {
                File found = find(file, name, depth - 1);

                if (found != null) return found;
            }
        }

        return null;
    }

    private static IInterp interp(int index)
    {
        String name = index >= 0 && index < INTERPS.length ? INTERPS[index] : "linear";
        IInterp interp = Interpolations.MAP.get(name);

        return interp == null ? Interpolations.LINEAR : interp;
    }

    private static float[] floats(NbtCompound tag, String key, float fallback)
    {
        float[] out = {fallback, fallback, fallback};

        if (tag.contains(key, NbtElement.LIST_TYPE))
        {
            NbtList list = tag.getList(key, NbtElement.FLOAT_TYPE);

            for (int i = 0; i < Math.min(3, list.size()); i++) out[i] = list.getFloat(i);
        }

        return out;
    }

    private static float[] json(JsonObject object, String key, float fallback)
    {
        float[] out = {fallback, fallback, fallback};

        if (object.has(key) && object.get(key).isJsonArray())
        {
            JsonArray array = object.getAsJsonArray(key);

            for (int i = 0; i < Math.min(3, array.size()); i++)
            {
                JsonElement element = array.get(i);

                if (element.isJsonPrimitive()) out[i] = element.getAsFloat();
            }
        }

        return out;
    }

    private static float clean(float radians)
    {
        return Math.abs(radians) < 1.0E-5F ? 0F : radians;
    }

    private static String describe(Form form)
    {
        String type = form.getClass().getSimpleName().replace("Form", "");
        String extra = form instanceof ModelForm model ? " '" + model.model.get() + "'" : "";
        int parts = form.parts.getAllTyped().size();
        int states = form.states.getAllTyped().size();

        return type + extra + (parts > 0 ? ", " + parts + " govde parcasi" : "") + (states > 0 ? ", " + states + " animasyon durumu" : "");
    }
}

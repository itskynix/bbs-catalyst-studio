package mchorse.bbs_mod.forms.forms.utils;

import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

public class Anchor implements IMapSerializable {
    public static final String NO_ATTACHMENT = "";

    public String replay = NO_ATTACHMENT;
    public String attachment = "";

    public boolean inheritPosition = true;
    public boolean inheritRotation = true;
    public boolean inheritScale = true;

    public boolean gravityLock = false;
    public boolean lockYaw = false;
    public boolean lockPitch = false;
    public boolean lockRoll = false;

    public final Transform transform = new Transform();

    public Anchor previous;
    public float x;

    public Anchor() {
    }

    public Anchor(String replay, String attachment, boolean inheritPosition, boolean inheritRotation,
            boolean inheritScale) {
        this.replay = replay;
        this.attachment = attachment;
        this.inheritPosition = inheritPosition;
        this.inheritRotation = inheritRotation;
        this.inheritScale = inheritScale;
    }

    public boolean hasTarget() {
        return !this.replay.isEmpty();
    }

    public boolean inheritsWholeTarget() {
        return this.inheritPosition && this.inheritRotation && this.inheritScale && !this.hasRotationConstraints();
    }

    public boolean hasRotationConstraints() {
        return this.gravityLock || this.lockYaw || this.lockPitch || this.lockRoll;
    }

    public Matrix4f filterMatrix(Matrix4f matrix, Matrix4f fallback) {
        if (matrix == null || fallback == null) {
            return matrix;
        }

        Matrix4f result = matrix;

        if (!this.inheritsWholeTarget()) {
            result = Matrices.compose(
                    this.inheritPosition ? matrix : fallback,
                    this.inheritRotation ? matrix : fallback,
                    this.inheritScale ? matrix : fallback);
        }

        if (this.hasRotationConstraints()) {
            result = this.applyRotationConstraints(result);
        }

        return result;
    }

    public Matrix4f applyRotationConstraints(Matrix4f matrix) {
        Vector3f translation = new Vector3f();
        Vector3f scale = new Vector3f();
        matrix.getTranslation(translation);
        matrix.getScale(scale);

        Matrix3f rot = new Matrix3f();
        matrix.get3x3(rot);

        Vector3f col0 = new Vector3f();
        Vector3f col1 = new Vector3f();
        Vector3f col2 = new Vector3f();
        rot.getColumn(0, col0).normalize();
        rot.getColumn(1, col1).normalize();
        rot.getColumn(2, col2).normalize();

        if (this.gravityLock) {
            col1.set(0F, 1F, 0F);

            if (this.lockYaw) {
                col2.set(0F, 0F, 1F);
                col0.set(1F, 0F, 0F);
            } else {
                col2.y = 0F;
                if (col2.lengthSquared() < 1E-6F) {
                    col2.set(0F, 0F, 1F);
                } else {
                    col2.normalize();
                }
                col0.set(col1).cross(col2).normalize();
            }
        } else {
            Transform t = new Transform();
            t.fromMatrix(matrix);
            Vector3f euler = t.getEulerRotation(new Vector3f());

            if (this.lockYaw)
                euler.y = 0F;
            if (this.lockPitch)
                euler.x = 0F;
            if (this.lockRoll)
                euler.z = 0F;

            t.rotationMode = Transform.RotationMode.EULER;
            t.rotate.set(euler);
            return t.createMatrix();
        }

        col0.mul(scale.x);
        col1.mul(scale.y);
        col2.mul(scale.z);

        Matrix4f out = new Matrix4f();
        out.setColumn(0, new Vector4f(col0, 0F));
        out.setColumn(1, new Vector4f(col1, 0F));
        out.setColumn(2, new Vector4f(col2, 0F));
        out.setColumn(3, new Vector4f(translation, 1F));

        return out;
    }

    public boolean isFadeIn() {
        return this.previous != null && this.hasTarget() && !this.previous.hasTarget();
    }

    public boolean isFadeOut() {
        return this.previous != null && !this.hasTarget() && this.previous.hasTarget();
    }

    public boolean hasSameTarget(Anchor anchor) {
        return anchor != null
                && this.replay.equals(anchor.replay)
                && this.attachment.equals(anchor.attachment)
                && this.inheritPosition == anchor.inheritPosition
                && this.inheritRotation == anchor.inheritRotation
                && this.inheritScale == anchor.inheritScale
                && this.gravityLock == anchor.gravityLock
                && this.lockYaw == anchor.lockYaw
                && this.lockPitch == anchor.lockPitch
                && this.lockRoll == anchor.lockRoll;
    }

    public Anchor copy() {
        Anchor anchor = new Anchor(this.replay, this.attachment, this.inheritPosition, this.inheritRotation,
                this.inheritScale);

        anchor.gravityLock = this.gravityLock;
        anchor.lockYaw = this.lockYaw;
        anchor.lockPitch = this.lockPitch;
        anchor.lockRoll = this.lockRoll;
        anchor.transform.copy(this.transform);

        return anchor;
    }

    @Override
    public boolean equals(Object obj) {
        if (super.equals(obj)) {
            return true;
        }

        if (obj instanceof Anchor anchor) {
            return this.hasSameTarget(anchor)
                    && this.transform.equals(anchor.transform);
        }

        return false;
    }

    @Override
    public void fromData(MapType data) {
        this.replay = data.getString("actor");
        this.attachment = data.getString("attachment");

        if (data.has("inheritPosition") || data.has("inheritRotation") || data.has("inheritScale")) {
            this.inheritPosition = data.getBool("inheritPosition", true);
            this.inheritRotation = data.getBool("inheritRotation", true);
            this.inheritScale = data.getBool("inheritScale", true);
        } else {
            boolean translate = data.getBool("translate", false);
            boolean scale = data.getBool("scale", false);

            this.inheritPosition = true;
            this.inheritRotation = !translate;
            this.inheritScale = !translate && !scale;
        }

        this.gravityLock = data.getBool("gravityLock", false);
        this.lockYaw = data.getBool("lockYaw", false);
        this.lockPitch = data.getBool("lockPitch", false);
        this.lockRoll = data.getBool("lockRoll", false);

        if (data.has("transform")) {
            this.transform.fromData(data.getMap("transform"));
        } else {
            this.transform.identity();
        }
    }

    @Override
    public void toData(MapType data) {
        data.putString("actor", this.replay);
        data.putString("attachment", this.attachment);
        data.putBool("inheritPosition", this.inheritPosition);
        data.putBool("inheritRotation", this.inheritRotation);
        data.putBool("inheritScale", this.inheritScale);

        if (this.gravityLock)
            data.putBool("gravityLock", true);
        if (this.lockYaw)
            data.putBool("lockYaw", true);
        if (this.lockPitch)
            data.putBool("lockPitch", true);
        if (this.lockRoll)
            data.putBool("lockRoll", true);

        if (!this.transform.isDefault()) {
            data.put("transform", this.transform.toData());
        }
    }
}

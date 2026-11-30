package mchorse.bbs_mod.forms.renderers.utils;

import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.forms.utils.FormFxValues;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

public class ShatterField
{
    public static final float CELL = 0.2F;

    private static final Matrix4f GONE = new Matrix4f();

    private final float progress;
    private final float spread;
    private final int seed;
    private final float cell;
    private final boolean flat;

    private final Matrix4f forward = new Matrix4f();
    private final Matrix4f inverse = new Matrix4f();
    private final Map<Long, Matrix4f> chunks = new HashMap<>();
    private final Matrix4f temp = new Matrix4f();
    private final Vector3f point = new Vector3f();

    private Matrix4f rootInverse;

    public ShatterField(FormFxValues fx, Matrix4f forward, float cell, boolean flat)
    {
        this.progress = fx.shatterProgress.get();
        this.spread = fx.shatterSpread.get();
        this.seed = 0x5A17;
        this.cell = Math.max(0.01F, cell);
        this.flat = flat;

        this.forward.set(forward);
        this.inverse.set(forward).invert();
    }

    public static ShatterField forBones(FormFxValues fx, Matrix4f root)
    {
        ShatterField field = new ShatterField(fx, new Matrix4f(), CELL, false);

        field.rootInverse = new Matrix4f(root).invert();

        return field;
    }

    public float getCell()
    {
        return this.cell;
    }

    public Vector3f toLocal(float x, float y, float z)
    {
        return this.inverse.transformPosition(x, y, z, this.point);
    }

    private static int hash(int a, int b, int c)
    {
        int h = a * 0x27d4eb2d ^ b * 0x165667b1 ^ c * 0x9e3779b1;

        h ^= h >>> 15;
        h *= 0x85ebca6b;
        h ^= h >>> 13;
        h *= 0xc2b2ae35;
        h ^= h >>> 16;

        return h;
    }

    private float random(int x, int y, int z, int slot)
    {
        return (hash(this.seed + slot * 7919, x * 73856093 ^ z * 83492791, y) & 0xFFFFFF) / (float) 0x1000000;
    }

    private float local(int x, int y, int z)
    {
        float delay = this.random(x, y, z, 4) * 0.35F;

        return Math.max(0F, Math.min(1F, (this.progress - delay) / 0.65F));
    }

    public Matrix4f at(float x, float y, float z)
    {
        Vector3f local = this.toLocal(x, y, z);
        int cx = (int) Math.floor(local.x / this.cell);
        int cy = (int) Math.floor(local.y / this.cell);
        int cz = this.flat ? 0 : (int) Math.floor(local.z / this.cell);
        long key = ((long) cx & 0x1FFFFF) | ((long) cy & 0x1FFFFF) << 21 | ((long) cz & 0x1FFFFF) << 42;
        Matrix4f cached = this.chunks.get(key);

        if (cached == null)
        {
            cached = this.build(cx, cy, cz);

            this.chunks.put(key, cached);
        }

        return cached == GONE ? null : cached;
    }

    private Matrix4f build(int cx, int cy, int cz)
    {
        float local = this.local(cx, cy, cz);
        float scale = 1F - local * local;

        if (scale <= 0.001F)
        {
            return GONE;
        }

        float fx = this.random(cx, cy, cz, 0) * 2F - 1F;
        float fy = this.random(cx, cy, cz, 1) * 2F - 1F + 0.3F;
        float fz = this.random(cx, cy, cz, 2) * 2F - 1F;
        float centerX = (cx + 0.5F) * this.cell;
        float centerY = (cy + 0.5F) * this.cell;
        float centerZ = this.flat ? 0F : (cz + 0.5F) * this.cell;

        this.temp.identity().translate(
            centerX + fx * this.spread * local,
            centerY + fy * this.spread * local - this.spread * 1.2F * local * local,
            centerZ + fz * this.spread * local
        );
        this.temp.rotateZ((this.random(cx, cy, cz, 3) * 2F - 1F) * 3.5F * local);
        this.temp.rotateX((this.random(cx, cy, cz, 5) * 2F - 1F) * 3.5F * local);
        this.temp.scale(scale);
        this.temp.translate(-centerX, -centerY, -centerZ);

        return new Matrix4f(this.forward).mul(this.temp).mul(this.inverse);
    }

    public void applyBone(MatrixStack stack, ModelGroup group)
    {
        int id = group.id == null ? 0 : group.id.hashCode();
        float local = this.local(id, 0, 0);

        if (local <= 0F)
        {
            return;
        }

        float scale = Math.max(0.0001F, 1F - local * local);
        Vector3f move = new Vector3f(
            this.random(id, 0, 0, 0) * 2F - 1F,
            this.random(id, 0, 0, 1) * 2F - 1F + 0.3F,
            this.random(id, 0, 0, 2) * 2F - 1F
        ).mul(this.spread * local);

        move.y -= this.spread * 1.2F * local * local;

        Matrix4f chain = new Matrix4f(this.rootInverse).mul(stack.peek().getPositionMatrix());

        chain.invert().transformDirection(move);
        stack.translate(move.x, move.y, move.z);

        Vector3f pivot = group.initial.translate;

        stack.translate(pivot.x / 16F, pivot.y / 16F, pivot.z / 16F);
        stack.multiply(new org.joml.Quaternionf().rotationZYX(
            (this.random(id, 0, 0, 3) * 2F - 1F) * 3.5F * local,
            (this.random(id, 0, 0, 6) * 2F - 1F) * 3.5F * local,
            (this.random(id, 0, 0, 5) * 2F - 1F) * 3.5F * local
        ));
        stack.scale(scale, scale, scale);
        stack.translate(-pivot.x / 16F, -pivot.y / 16F, -pivot.z / 16F);
    }
}

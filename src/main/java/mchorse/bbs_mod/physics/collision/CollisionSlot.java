package mchorse.bbs_mod.physics.collision;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record CollisionSlot(CollisionMode mode, CollisionThickness thickness, float plate, List<CollisionShape> shapes)
{
    public static final float DEFAULT_PLATE = 0.25F;

    public static final float MIN_PLATE = 0.0625F;
    public static final float MAX_PLATE = 4F;

    public static final CollisionSlot NONE = new CollisionSlot(CollisionMode.NONE, Collections.emptyList());
    public static final CollisionSlot AUTO = new CollisionSlot(CollisionMode.AUTO, Collections.emptyList());
    public static final CollisionSlot PIXELS = new CollisionSlot(CollisionMode.PIXELS, Collections.emptyList());

    public CollisionSlot
    {
        mode = mode == null ? CollisionMode.NONE : mode;
        thickness = thickness == null ? CollisionThickness.OUTWARD : thickness;
        plate = Float.isNaN(plate) || plate <= 0F ? DEFAULT_PLATE : Math.min(Math.max(plate, MIN_PLATE), MAX_PLATE);
        shapes = shapes == null ? Collections.emptyList() : List.copyOf(shapes);
    }

    public CollisionSlot(CollisionMode mode, List<CollisionShape> shapes)
    {
        this(mode, CollisionThickness.OUTWARD, DEFAULT_PLATE, shapes);
    }

    public boolean isEmpty()
    {
        return this.mode == CollisionMode.NONE || (this.mode == CollisionMode.SHAPES && this.shapes.isEmpty());
    }

    public CollisionSlot withMode(CollisionMode mode)
    {
        return new CollisionSlot(mode, this.thickness, this.plate, this.shapes);
    }

    public CollisionSlot withThickness(CollisionThickness thickness)
    {
        return new CollisionSlot(this.mode, thickness, this.plate, this.shapes);
    }

    public CollisionSlot withPlate(float plate)
    {
        return new CollisionSlot(this.mode, this.thickness, plate, this.shapes);
    }

    public CollisionSlot withShapes(List<CollisionShape> shapes)
    {
        return new CollisionSlot(this.mode, this.thickness, this.plate, shapes);
    }

    public CollisionSlot plus(CollisionShape shape)
    {
        List<CollisionShape> shapes = new ArrayList<>(this.shapes);

        shapes.add(shape);

        return new CollisionSlot(CollisionMode.SHAPES, this.thickness, this.plate, shapes);
    }
}

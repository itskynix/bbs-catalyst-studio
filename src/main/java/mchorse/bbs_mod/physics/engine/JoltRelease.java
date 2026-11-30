package mchorse.bbs_mod.physics.engine;

import com.github.stephengold.joltjni.JoltPhysicsObject;
import com.github.stephengold.joltjni.ShapeRefC;
import com.github.stephengold.joltjni.ShapeResult;
import com.github.stephengold.joltjni.readonly.ConstShape;

public final class JoltRelease
{
    private JoltRelease()
    {}

    public static ConstShape take(ShapeResult result)
    {
        ShapeRefC reference = result.get();
        ConstShape shape = reference.getPtr();

        release(reference, result);

        return shape;
    }

    public static void release(Object... objects)
    {
        for (Object object : objects)
        {
            if (object instanceof JoltPhysicsObject jolt)
            {
                jolt.close();
            }
        }
    }
}

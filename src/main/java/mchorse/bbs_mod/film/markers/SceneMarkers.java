package mchorse.bbs_mod.film.markers;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueStableList;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import org.joml.Vector3d;

public final class SceneMarkers extends ValueStableList<SceneMarkers.Marker>
{
    public SceneMarkers()
    {
        super("scene_markers");
    }

    @Override
    protected Marker create(String id)
    {
        return new Marker(id);
    }

    public static final class Marker extends ValueGroup
    {
        public final ValueString title = new ValueString("title", "");
        public final ValueInt color = new ValueInt("color", 0x65f9ff).color();
        public final ValueDouble x = new ValueDouble("x", 0D);
        public final ValueDouble y = new ValueDouble("y", 0D);
        public final ValueDouble z = new ValueDouble("z", 0D);

        public Marker(String id)
        {
            super(id);
            this.add(this.title);
            this.add(this.color);
            this.add(this.x);
            this.add(this.y);
            this.add(this.z);
        }

        public Vector3d position()
        {
            return new Vector3d(this.x.get(), this.y.get(), this.z.get());
        }

        public void place(Vector3d point)
        {
            this.x.set(point.x);
            this.y.set(point.y);
            this.z.set(point.z);
        }
    }
}

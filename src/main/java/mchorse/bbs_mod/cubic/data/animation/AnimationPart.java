package mchorse.bbs_mod.cubic.data.animation;

import mchorse.bbs_mod.cubic.CubicModelAnimator;
import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.math.Constant;
import mchorse.bbs_mod.math.molang.MolangParser;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.math.molang.expressions.MolangValue;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import org.joml.Vector3d;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public class AnimationPart implements IMapSerializable
{
    public final KeyframeChannel<MolangExpression> x = new KeyframeChannel<>("x", null);
    public final KeyframeChannel<MolangExpression> y = new KeyframeChannel<>("y", null);
    public final KeyframeChannel<MolangExpression> z = new KeyframeChannel<>("z", null);

    public final KeyframeChannel<MolangExpression> sx = new KeyframeChannel<>("sx", null);
    public final KeyframeChannel<MolangExpression> sy = new KeyframeChannel<>("sy", null);
    public final KeyframeChannel<MolangExpression> sz = new KeyframeChannel<>("sz", null);

    public final KeyframeChannel<MolangExpression> rx = new KeyframeChannel<>("rx", null);
    public final KeyframeChannel<MolangExpression> ry = new KeyframeChannel<>("ry", null);
    public final KeyframeChannel<MolangExpression> rz = new KeyframeChannel<>("rz", null);

    public final List<KeyframeChannel<MolangExpression>> channels = List.of(this.x, this.y, this.z, this.sx, this.sy, this.sz, this.rx, this.ry, this.rz);

    private MolangParser parser;

    public AnimationPart(MolangParser parser)
    {
        this.parser = parser;
    }

    @Override
    public void fromData(MapType data)
    {
        if (data.has("translate")) parseChannel(this.x, this.y, this.z, data.get("translate"), MolangParser.ZERO);
        if (data.has("scale")) parseChannel(this.sx, this.sy, this.sz, data.get("scale"), MolangParser.ONE);
        if (data.has("rotate")) parseChannel(this.rx, this.ry, this.rz, data.get("rotate"), MolangParser.ZERO);
    }

    private void parseChannel(KeyframeChannel<MolangExpression> x, KeyframeChannel<MolangExpression> y, KeyframeChannel<MolangExpression> z, BaseType data, MolangExpression defaultValue)
    {
        if (BaseType.isList(data))
        {
            for (BaseType keyframe : (ListType) data)
            {
                this.parseAnimationVector(x, y, z, keyframe, defaultValue);
            }
        }

        x.sort();
        y.sort();
        z.sort();
    }

    private void parseAnimationVector(KeyframeChannel<MolangExpression> x, KeyframeChannel<MolangExpression> y, KeyframeChannel<MolangExpression> z, BaseType data, MolangExpression defaultValue)
    {
        ListType values = (ListType) data;

        if (values.size() >= 5)
        {
            double time = values.getDouble(0) * 20F;
            IInterp interp = AnimationInterpolation.byName(values.getString(1));

            int xIndex = x.insert((float) time, this.parseValue(this.parser, values.get(2), defaultValue));
            int yIndex = y.insert((float) time, this.parseValue(this.parser, values.get(3), defaultValue));
            int zIndex = z.insert((float) time, this.parseValue(this.parser, values.get(4), defaultValue));

            x.get(xIndex).getInterpolation().setInterp(interp);
            y.get(yIndex).getInterpolation().setInterp(interp);
            z.get(zIndex).getInterpolation().setInterp(interp);
        }
    }

    private MolangExpression parseValue(MolangParser parser, BaseType element, MolangExpression defaultValue)
    {
        if (element.isNumeric())
        {
            return new MolangValue(parser, new Constant(element.asNumeric().doubleValue()));
        }

        try
        {
            return parser.parseExpression(((StringType) element).value);
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }

        return defaultValue;
    }

    @Override
    public void toData(MapType data)
    {
        ListType translate = this.serializeChannel(this.x, this.y, this.z, 0D);
        ListType scale = this.serializeChannel(this.sx, this.sy, this.sz, 1D);
        ListType rotate = this.serializeChannel(this.rx, this.ry, this.rz, 0D);

        if (!translate.isEmpty())
        {
            data.put("translate", translate);
        }

        if (!scale.isEmpty())
        {
            data.put("scale", scale);
        }

        if (!rotate.isEmpty())
        {
            data.put("rotate", rotate);
        }
    }

    private ListType serializeChannel(KeyframeChannel<MolangExpression> x, KeyframeChannel<MolangExpression> y, KeyframeChannel<MolangExpression> z, double defaultValue)
    {
        ListType list = new ListType();
        Set<Float> ticks = new TreeSet<>();

        for (Keyframe<MolangExpression> kf : x.getKeyframes())
        {
            ticks.add(kf.getTick());
        }

        for (Keyframe<MolangExpression> kf : y.getKeyframes())
        {
            ticks.add(kf.getTick());
        }

        for (Keyframe<MolangExpression> kf : z.getKeyframes())
        {
            ticks.add(kf.getTick());
        }

        Vector3d interpValues = new Vector3d();

        for (float tick : ticks)
        {
            Keyframe<MolangExpression> kx = this.findKeyframeAt(x, tick);
            Keyframe<MolangExpression> ky = this.findKeyframeAt(y, tick);
            Keyframe<MolangExpression> kz = this.findKeyframeAt(z, tick);
            Keyframe<MolangExpression> ref = kx != null ? kx : (ky != null ? ky : kz);
            String interpName = ref != null ? AnimationInterpolation.toName(ref.getInterpolation().getInterp()) : null;

            if (interpName == null)
            {
                interpName = "linear";
            }

            CubicModelAnimator.interpolateList(interpValues, x, y, z, tick, defaultValue);

            ListType entry = new ListType();

            entry.addDouble(tick / 20D);
            entry.addString(interpName);
            this.writeExpressionValue(entry, kx, interpValues.x);
            this.writeExpressionValue(entry, ky, interpValues.y);
            this.writeExpressionValue(entry, kz, interpValues.z);

            list.add(entry);
        }

        return list;
    }

    private Keyframe<MolangExpression> findKeyframeAt(KeyframeChannel<MolangExpression> channel, float tick)
    {
        for (Keyframe<MolangExpression> kf : channel.getKeyframes())
        {
            if (Math.abs(kf.getTick() - tick) < 1E-4F)
            {
                return kf;
            }
        }

        return null;
    }

    private void writeExpressionValue(ListType entry, Keyframe<MolangExpression> kf, double fallback)
    {
        if (kf == null || kf.getValue() == null)
        {
            entry.addDouble(fallback);

            return;
        }

        MolangExpression expr = kf.getValue();

        if (expr instanceof MolangValue mv && mv.expression instanceof Constant)
        {
            entry.addDouble(mv.get());
        }
        else
        {
            entry.add(expr.toData());
        }
    }
}

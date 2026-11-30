package mchorse.bbs_mod.settings.values.ui;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ValueOrder extends BaseValueBasic<List<String>>
{
    private final List<String> tokens;
    private List<IKey> labels;
    private int[] colors;

    public ValueOrder(String id, String... tokens)
    {
        super(id, new ArrayList<>(Arrays.asList(tokens)));

        this.tokens = Collections.unmodifiableList(Arrays.asList(tokens));
    }

    public ValueOrder labels(IKey... labels)
    {
        this.labels = Arrays.asList(labels);

        return this;
    }

    public ValueOrder colors(int... colors)
    {
        this.colors = colors;

        return this;
    }

    public IKey getLabel(String token)
    {
        int index = this.tokens.indexOf(token);

        return this.labels != null && index >= 0 && index < this.labels.size() ? this.labels.get(index) : IKey.constant(token);
    }

    public int getColor(String token)
    {
        int index = this.tokens.indexOf(token);

        return this.colors != null && index >= 0 && index < this.colors.length ? this.colors[index] : 0;
    }

    @Override
    protected List<String> copyValue(List<String> value)
    {
        return value == null ? null : new ArrayList<>(value);
    }

    @Override
    public BaseType toData()
    {
        ListType list = new ListType();

        for (String token : this.value)
        {
            list.addString(token);
        }

        return list;
    }

    @Override
    public void fromData(BaseType data)
    {
        List<String> order = new ArrayList<>();

        if (data.isList())
        {
            for (BaseType type : data.asList())
            {
                if (type.isString() && this.tokens.contains(type.asString()) && !order.contains(type.asString()))
                {
                    order.add(type.asString());
                }
            }
        }

        for (int i = 0; i < this.tokens.size(); i++)
        {
            String token = this.tokens.get(i);

            if (!order.contains(token))
            {
                order.add(Math.min(i, order.size()), token);
            }
        }

        this.value = order;
    }
}

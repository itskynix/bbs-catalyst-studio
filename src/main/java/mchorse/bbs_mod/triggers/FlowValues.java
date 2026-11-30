package mchorse.bbs_mod.triggers;

public class FlowValues
{
    public static boolean compare(String a, String operator, String b)
    {
        Double x = number(a);
        Double y = number(b);

        if (x != null && y != null)
        {
            return switch (operator)
            {
                case "!=" -> !x.equals(y);
                case ">" -> x > y;
                case "<" -> x < y;
                case ">=" -> x >= y;
                case "<=" -> x <= y;
                default -> x.equals(y);
            };
        }

        int c = a.compareTo(b);

        return switch (operator)
        {
            case "!=" -> c != 0;
            case ">" -> c > 0;
            case "<" -> c < 0;
            case ">=" -> c >= 0;
            case "<=" -> c <= 0;
            default -> c == 0;
        };
    }

    private static Double number(String text)
    {
        if (text == null)
        {
            return null;
        }

        String t = text.trim();

        if (t.equals("true")) return 1D;
        if (t.equals("false")) return 0D;

        try
        {
            return Double.parseDouble(t);
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    public static double parse(String text, double fallback)
    {
        Double value = number(text);

        return value == null ? fallback : value;
    }

    public static boolean truthy(String value)
    {
        if (value == null)
        {
            return false;
        }

        Double number = number(value);

        return number != null ? number != 0D : value.trim().equalsIgnoreCase("true");
    }

    public static boolean check(String operator, java.util.List<String> values)
    {
        if (operator.equals("&&"))
        {
            for (String value : values)
            {
                if (!truthy(value))
                {
                    return false;
                }
            }

            return true;
        }

        for (int i = 1; i < values.size(); i++)
        {
            if (!compare(values.get(i - 1), operator, values.get(i)))
            {
                return false;
            }
        }

        return true;
    }

    public static boolean logic(String operator, java.util.List<String> values)
    {
        int count = 0;

        for (String value : values)
        {
            count += truthy(value) ? 1 : 0;
        }

        return switch (operator)
        {
            case "or" -> count > 0;
            case "nand" -> count < values.size();
            case "nor" -> count == 0;
            case "xor" -> count % 2 == 1;
            case "xnor" -> count % 2 == 0;
            default -> count == values.size();
        };
    }

    public static double[] vec(String value)
    {
        String[] split = value == null ? new String[0] : value.trim().split("[ ,]+");
        double[] xyz = new double[3];

        for (int i = 0; i < 3 && i < split.length; i++)
        {
            xyz[i] = parse(split[i], 0);
        }

        return xyz;
    }

    public static java.util.List<String> list(String value)
    {
        java.util.List<String> list = new java.util.ArrayList<>();

        if (value == null || value.isBlank())
        {
            return list;
        }

        for (String item : value.split(","))
        {
            list.add(item.trim());
        }

        return list;
    }

    public static String join(java.util.List<String> items)
    {
        java.util.List<String> clean = new java.util.ArrayList<>();

        for (String item : items)
        {
            clean.add(item == null ? "" : item.replace(",", " ").trim());
        }

        return String.join(",", clean);
    }

    public static String item(String list, int index)
    {
        java.util.List<String> items = list(list);

        return index >= 0 && index < items.size() ? items.get(index) : "";
    }

    public static String setItem(String list, int index, String value, int max)
    {
        java.util.List<String> items = list(list);

        if (index < 0 || index >= max)
        {
            return join(items);
        }

        while (items.size() <= index)
        {
            items.add("");
        }

        items.set(index, value);

        return join(items);
    }

    public static String format(double value)
    {
        return value == Math.rint(value) && Math.abs(value) < 1E15 ? String.valueOf((long) value) : String.valueOf(value);
    }
}

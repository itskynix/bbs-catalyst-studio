package mchorse.bbs.compat.mtr;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class MtrReflect
{
    private static final Map<String, Method> METHODS = new ConcurrentHashMap<>();
    private static final Map<String, Field> FIELDS = new ConcurrentHashMap<>();

    private MtrReflect()
    {}

    static Class<?> type(String name) throws Exception
    {
        return Class.forName("org.mtr." + name);
    }

    static Object call(Object target, String name, Object... args) throws Exception
    {
        return method(target.getClass(), name, args).invoke(target, args);
    }

    static Object callStatic(Class<?> type, String name, Object... args) throws Exception
    {
        return method(type, name, args).invoke(null, args);
    }

    static Object get(Object target, String name) throws Exception
    {
        String key = target.getClass().getName() + "#" + name;
        Field field = FIELDS.get(key);

        if (field == null)
        {
            field = target.getClass().getField(name);
            FIELDS.put(key, field);
        }

        return field.get(target);
    }

    static Object create(Class<?> type, Object... args) throws Exception
    {
        for (Constructor<?> constructor : type.getConstructors())
        {
            if (accepts(constructor.getParameterTypes(), args))
            {
                return constructor.newInstance(args);
            }
        }

        throw new NoSuchMethodException(type.getName());
    }

    static double number(Object value)
    {
        return ((Number) value).doubleValue();
    }

    private static Method method(Class<?> type, String name, Object[] args) throws Exception
    {
        StringBuilder key = new StringBuilder(type.getName()).append('#').append(name);

        for (Object arg : args)
        {
            key.append(',').append(arg == null ? "" : arg.getClass().getName());
        }

        String id = key.toString();
        Method method = METHODS.get(id);

        if (method != null)
        {
            return method;
        }

        for (Method candidate : type.getMethods())
        {
            if (candidate.getName().equals(name) && accepts(candidate.getParameterTypes(), args))
            {
                candidate.setAccessible(true);
                METHODS.put(id, candidate);

                return candidate;
            }
        }

        throw new NoSuchMethodException(id);
    }

    private static boolean accepts(Class<?>[] types, Object[] args)
    {
        if (types.length != args.length)
        {
            return false;
        }

        for (int i = 0; i < types.length; i++)
        {
            if (args[i] == null ? types[i].isPrimitive() : !box(types[i]).isInstance(args[i]))
            {
                return false;
            }
        }

        return true;
    }

    private static Class<?> box(Class<?> type)
    {
        if (type == long.class)
        {
            return Long.class;
        }
        else if (type == int.class)
        {
            return Integer.class;
        }
        else if (type == double.class)
        {
            return Double.class;
        }
        else if (type == boolean.class)
        {
            return Boolean.class;
        }

        return type;
    }
}

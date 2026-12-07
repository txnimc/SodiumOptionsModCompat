package toni.sodiumoptionsmodcompat.integration;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import toni.sodiumoptionsmodcompat.SodiumOptionsModCompat;

/**
 * One setting of another mod, read and written by reflection. Nothing here is compiled against the other mod, so a
 * setting that was renamed or removed in an update is a setting that can't be found (the page then leaves it out and
 * says so), never a crash. A setting that stops working while the game runs keeps its last value and logs once.
 */
public final class Access {
    /** Something that may fail because the other mod changed. */
    public interface Source<T> {
        T get() throws Throwable;
    }

    public interface Sink {
        void set(Object value) throws Throwable;
    }

    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    public final String label;
    public final Class<?> type;
    public final Object defaultValue;
    private final Source<Object> getter;
    private final Sink setter;
    private Object last;

    private Access(String label, Class<?> type, Source<Object> getter, Sink setter, Object defaultValue) {
        this.label = label;
        this.type = type;
        this.getter = getter;
        this.setter = setter;
        this.defaultValue = defaultValue;
        this.last = defaultValue;
    }

    /** A setting with its own read and write code. Reads once, so a broken getter is found while the page is built. */
    public static Access of(String label, Class<?> type, Source<Object> getter, Sink setter, Object defaultValue) throws Throwable {
        Object now = getter.get();
        if (now == null) throw new IllegalStateException(label + " has no value");
        Access access = new Access(label, type, getter, setter, defaultValue != null ? defaultValue : now);
        access.last = now;
        return access;
    }

    /** A field of the object {@code owner} returns, e.g. a public field of a config object. */
    public static Access field(Source<Object> owner, Object defaults, String name) throws Throwable {
        Object now = owner.get();
        if (now == null) throw new IllegalStateException("no config object");
        Field field = findField(now.getClass(), name);
        Object defaultValue = null;
        if (defaults != null && field.getDeclaringClass().isInstance(defaults)) defaultValue = field.get(defaults);
        return of(name, field.getType(), () -> field.get(owner.get()), value -> field.set(owner.get(), value), defaultValue);
    }

    /** A getter and setter pair of the object {@code owner} returns. */
    public static Access methods(Source<Object> owner, Object defaults, String getterName, String setterName) throws Throwable {
        Object now = owner.get();
        if (now == null) throw new IllegalStateException("no config object");
        Method getter = findMethod(now.getClass(), getterName, 0);
        Method setter = findMethod(now.getClass(), setterName, 1);
        Object defaultValue = null;
        if (defaults != null && getter.getDeclaringClass().isInstance(defaults)) defaultValue = getter.invoke(defaults);
        return of(getterName, getter.getReturnType(), () -> getter.invoke(owner.get()), value -> setter.invoke(owner.get(), value), defaultValue);
    }

    public static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                Field field = c.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                // look in the superclass
            }
        }
        throw new NoSuchFieldException(type.getSimpleName() + "." + name);
    }

    /** The first method with this name and number of parameters, also in superclasses and when it is not public. */
    public static Method findMethod(Class<?> type, String name, int parameters) throws NoSuchMethodException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (Method method : c.getDeclaredMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == parameters && !method.isSynthetic()) {
                    method.setAccessible(true);
                    return method;
                }
            }
        }
        throw new NoSuchMethodException(type.getSimpleName() + "." + name + "(" + parameters + " arguments)");
    }

    public static Object callStatic(String className, String method) throws Throwable {
        return unwrap(() -> findMethod(Class.forName(className), method, 0).invoke(null));
    }

    public static Object call(Object target, String method, Object... arguments) throws Throwable {
        return unwrap(() -> findMethod(target.getClass(), method, arguments.length).invoke(target, arguments));
    }

    public static Object staticField(String className, String name) throws Throwable {
        return findField(Class.forName(className), name).get(null);
    }

    /** Reflection wraps what the called code threw: the cause is what the player should read. */
    public static <T> T unwrap(Source<T> source) throws Throwable {
        try {
            return source.get();
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw e.getCause() != null ? e.getCause() : e;
        }
    }

    /** A short line for a tooltip or the log: "NoSuchFieldException: ETFConfig.enableBlinking". */
    public static String brief(Throwable t) {
        if (t instanceof java.lang.reflect.InvocationTargetException && t.getCause() != null) t = t.getCause();
        String message = t.getMessage();
        return t.getClass().getSimpleName() + (message == null || message.isBlank() ? "" : ": " + message);
    }

    /** How many different problems were logged so far. */
    public static int problemCount() {
        return LOGGED.size();
    }

    public static void logOnce(String message, Throwable t) {
        if (LOGGED.add(message)) SodiumOptionsModCompat.LOG.warn("{} ({})", message, brief(t));
    }

    public Object read() {
        try {
            Object value = getter.get();
            if (value != null) last = value;
        } catch (Throwable t) {
            logOnce("Could not read the setting " + label, t);
        }
        return last;
    }

    public void write(Object value) {
        try {
            setter.set(value);
            last = value;
        } catch (Throwable t) {
            logOnce("Could not change the setting " + label, t);
        }
    }
}

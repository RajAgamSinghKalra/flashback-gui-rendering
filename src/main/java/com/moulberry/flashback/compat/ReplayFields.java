package com.moulberry.flashback.compat;

import java.lang.reflect.Field;

final class ReplayFields {
    private ReplayFields() {}

    static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    static Field[] fields(Class<?> owner, String... names) throws ReflectiveOperationException {
        var result = new Field[names.length];
        for (int i = 0; i < names.length; i++) result[i] = field(owner, names[i]);
        return result;
    }
}

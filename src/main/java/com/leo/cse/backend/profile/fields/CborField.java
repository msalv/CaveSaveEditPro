package com.leo.cse.backend.profile.fields;

import com.leo.cse.backend.profile.model.Profile;

/**
 * A profile field backed by a structured model (for example a CBOR tree)
 * instead of byte offsets.
 */
public class CborField extends ProfileField {
    public interface Getter {
        Object get(int index);
    }

    public interface Setter {
        void set(int index, Object value);
    }

    private final Class<?> type;
    private final int length;
    private final boolean indexed;
    private final Getter getter;
    private final Setter setter;

    public CborField(Class<?> type, Getter getter, Setter setter) {
        this(type, Profile.NO_INDEX, false, getter, setter);
    }

    public CborField(Class<?> type, int length, Getter getter, Setter setter) {
        this(type, length, true, getter, setter);
    }

    private CborField(Class<?> type, int length, boolean indexed, Getter getter, Setter setter) {
        this.type = type;
        this.length = length;
        this.indexed = indexed;
        this.getter = getter;
        this.setter = setter;
    }

    @Override
    public Class<?> getType() {
        return type;
    }

    @Override
    public boolean acceptsValue(int index, Object value) {
        if (value == null) {
            return false;
        }
        if (type == Integer.class) {
            return value instanceof Integer;
        }
        if (type == Short.class) {
            return value instanceof Short;
        }
        if (type == Long.class) {
            return value instanceof Long;
        }
        if (type == Boolean.class) {
            return value instanceof Boolean;
        }
        if (type == String.class) {
            return value instanceof String;
        }
        return type.isInstance(value);
    }

    @Override
    public Object getValue(int index) {
        return getter.get(indexed ? index : Profile.NO_INDEX);
    }

    @Override
    public void setValue(int index, Object value) {
        setter.set(indexed ? index : Profile.NO_INDEX, value);
    }

    @Override
    public boolean hasIndexes() {
        return indexed;
    }

    @Override
    public int getMinimumIndex() {
        return indexed ? 0 : Profile.NO_INDEX;
    }

    @Override
    public int getMaximumIndex() {
        return indexed ? length - 1 : Profile.NO_INDEX;
    }
}

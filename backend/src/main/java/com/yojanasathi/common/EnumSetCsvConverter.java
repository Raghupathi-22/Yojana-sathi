package com.yojanasathi.common;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Stores an enum set as a comma-separated column; null/empty means "no restriction". */
public abstract class EnumSetCsvConverter<E extends Enum<E>> implements AttributeConverter<Set<E>, String> {

    private final Class<E> type;

    protected EnumSetCsvConverter(Class<E> type) {
        this.type = type;
    }

    @Override
    public String convertToDatabaseColumn(Set<E> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        return values.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
    }

    @Override
    public Set<E> convertToEntityAttribute(String column) {
        EnumSet<E> result = EnumSet.noneOf(type);
        if (column == null || column.isBlank()) {
            return result;
        }
        Arrays.stream(column.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .forEach(s -> result.add(Enum.valueOf(type, s)));
        return result;
    }

    @Converter
    public static class OccupationSet extends EnumSetCsvConverter<Occupation> {
        public OccupationSet() {
            super(Occupation.class);
        }
    }

    @Converter
    public static class SocialCategorySet extends EnumSetCsvConverter<SocialCategory> {
        public SocialCategorySet() {
            super(SocialCategory.class);
        }
    }
}

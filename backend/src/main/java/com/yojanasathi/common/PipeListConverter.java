package com.yojanasathi.common;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Stores a list of short strings (e.g. required documents) separated by '|'. */
@Converter
public class PipeListConverter implements AttributeConverter<List<String>, String> {

    @Override
    public String convertToDatabaseColumn(List<String> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        return String.join("|", values.stream().map(v -> v.replace("|", "/").trim()).filter(v -> !v.isEmpty()).toList());
    }

    @Override
    public List<String> convertToEntityAttribute(String column) {
        if (column == null || column.isBlank()) {
            return new ArrayList<>();
        }
        return new ArrayList<>(Arrays.stream(column.split("\\|")).map(String::trim).filter(s -> !s.isEmpty()).toList());
    }
}

package com.jwebmp.plugins.aggrid.options.enums;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Enum for row selection modes in AG Grid
 *
 * @author Junie
 * @since 2025-08-09
 */
public enum RowSelectionMode {
    /**
     * Single row selection mode
     */
    SINGLE("single"),

    /**
     * Multiple row selection mode
     */
    MULTIPLE("multiple");

    private final String value;

    RowSelectionMode(String value) {
        this.value = value;
    }

    /**
     * Gets the string value for JSON serialization
     *
     * @return The string value
     */
    @JsonValue
    public String getValue() {
        return value;
    }

    /**
     * Gets the value AG Grid 32.2 and later expect for `rowSelection.mode`. The bare strings
     * `single` / `multiple` returned by {@link #getValue()} are the deprecated form of the option
     * (AG Grid warning #306).
     *
     * @return `singleRow` or `multiRow`
     */
    public String getGridValue() {
        return this == SINGLE ? "singleRow" : "multiRow";
    }

    /**
     * The {@code rowSelection} object that behaves like the deprecated bare string did: clicking a row
     * selects it (ctrl/cmd-click extends a multiple selection) and no checkbox column is added, which
     * is the migration AG Grid documents for {@code 'single'} and {@code 'multiple'}.
     *
     * @return the ordered option entries
     */
    public Map<String, Object> toGridOption() {
        Map<String, Object> option = new LinkedHashMap<>();
        option.put("mode", getGridValue());
        option.put("enableClickSelection", true);
        option.put("checkboxes", false);
        if (this == MULTIPLE) {
            option.put("headerCheckbox", false);
        }
        return option;
    }

    /**
     * {@link #toGridOption()} as a TypeScript / Angular template object literal.
     *
     * @return for example {@code {mode: 'multiRow', enableClickSelection: true, checkboxes: false, headerCheckbox: false}}
     */
    public String toGridOptionLiteral() {
        StringBuilder literal = new StringBuilder("{");
        toGridOption().forEach((key, value) -> {
            if (literal.length() > 1) {
                literal.append(", ");
            }
            literal.append(key).append(": ").append(value instanceof String ? "'" + value + "'" : value);
        });
        return literal.append('}').toString();
    }

    /**
     * Converts a string value to the enum
     *
     * @param value The string value
     * @return The enum value, or null if not found
     */
    public static RowSelectionMode fromString(String value) {
        for (RowSelectionMode mode : RowSelectionMode.values()) {
            if (mode.value.equalsIgnoreCase(value)) {
                return mode;
            }
        }
        return null;
    }

    @Override
    public String toString() {
        return value;
    }
}

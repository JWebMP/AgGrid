package com.jwebmp.plugins.aggrid.options;

import com.jwebmp.core.htmlbuilder.javascript.JavaScriptPart;
import com.jwebmp.plugins.aggrid.AgGridPageConfigurator;
import com.jwebmp.plugins.aggrid.options.enums.AutoSizeStrategy;
import com.jwebmp.plugins.aggrid.options.enums.RowSelectionMode;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class AgGridOptionsSerializationSweepTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void everyConcreteOptionsClassSerialisesWhenDefaultConstructed() throws Exception {
        Path classes = Path.of(AgGridPageConfigurator.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        List<String> failures = new ArrayList<>();
        int checked = 0;
        try (Stream<Path> files = Files.walk(classes.resolve("com/jwebmp/plugins/aggrid/options"))) {
            for (Path file : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".class"))::iterator) {
                String rel = classes.relativize(file).toString().replace(java.io.File.separatorChar, '.');
                String name = rel.substring(0, rel.length() - ".class".length());
                Class<?> type = Class.forName(name);
                if (type.isEnum()
                        || type.isInterface()
                        || type.isMemberClass()
                        || Modifier.isAbstract(type.getModifiers())
                        || !Modifier.isPublic(type.getModifiers())) {
                    continue;
                }
                try {
                    Object instance = type.getConstructor().newInstance();
                    String json = instance instanceof JavaScriptPart<?> part
                            ? part.toJson()
                            : MAPPER.writeValueAsString(instance);
                    assertTrue(MAPPER.readTree(json).isObject(), name + " -> " + json);
                    checked++;
                } catch (NoSuchMethodException skip) {
                    // needs constructor arguments
                } catch (Exception e) {
                    Throwable root = e;
                    while (root.getCause() != null) {
                        root = root.getCause();
                    }
                    failures.add(name + ": " + root.getMessage());
                }
            }
        }
        assertTrue(checked > 20, "expected to sweep the options model, only checked " + checked);
        assertTrue(failures.isEmpty(), "classes that cannot be serialised:\n" + String.join("\n", failures));
    }

    @Test
    void emptyGridOptionsSerialiseToAnEmptyObjectAndOmitUnsetFeatures() {
        JsonNode json = MAPPER.readTree(new AgGridOptions<>().toJson());
        assertTrue(json.isObject());
        assertEquals(0, json.size(), json.toString());
    }

    @Test
    void columnDefsAndRowDataAreBoundAsComponentFieldsNotSerialisedIntoGridOptions() {
        AgGridOptions<?> options = new AgGridOptions<>();
        assertTrue(options.getColumnDefs().isEmpty());
        options.getColumnDefs().add(new AgGridColumnDef<>());
        options.setRowData(List.of());
        JsonNode json = MAPPER.readTree(options.toJson());
        assertFalse(json.has("columnDefs"), json.toString());
        assertFalse(json.has("rowData"), json.toString());
    }

    @Test
    void emptyAndConfiguredColumnDefsSerialise() {
        JsonNode empty = MAPPER.readTree(new AgGridColumnDef<>().toJson());
        assertEquals(0, empty.size(), "an unconfigured column must serialise as {}");

        JsonNode age = MAPPER.readTree(
                new AgGridColumnDef<>("age", "Age").setSortable(true).setFilter("agNumberColumnFilter").toJson());
        assertEquals("age", age.path("field").stringValue(null));
        assertEquals("Age", age.path("headerName").stringValue(null));
        assertTrue(age.path("sortable").asBoolean());
        assertEquals("agNumberColumnFilter", age.path("filter").stringValue(null));
    }

    @Test
    void representativeColumnGroupingAndGridOptionsSerialise() {
        AgGridOptions<?> options = new AgGridOptions<>();
        options.configureSelection().setRowSelection(RowSelectionMode.SINGLE);
        options.setAutoSizeStrategy(AutoSizeStrategy.FIT_GRID_WIDTH);
        options.setPaginationPageSize(25);

        JsonNode json = MAPPER.readTree(options.toJson());
        assertEquals("singleRow", json.path("rowSelection").path("mode").stringValue(null));
        assertEquals("fitGridWidth", json.path("autoSizeStrategy").stringValue(null));
        assertEquals(25, json.path("paginationPageSize").asInt());

        JsonNode group = MAPPER.readTree(new AgGridColumnDef<>("athlete").setRowGroup(true).setHide(true).toJson());
        assertTrue(group.path("rowGroup").asBoolean());
        assertTrue(group.path("hide").asBoolean());
        assertEquals("sum", MAPPER.readTree(new AgGridColumnDef<>("gold").setAggFunc("sum").toJson())
                .path("aggFunc").stringValue(null));
    }

    @Test
    void rawJavaScriptValuesAreEmbeddedUnquotedAndQuotedStringsStayStrings() {
        AgGridColumnDef<?> column = new AgGridColumnDef<>("price");
        column.setValueParserRaw("params => '$' + params.value.toFixed(2)");
        String json = column.toJson();
        assertTrue(json.contains("params => '$' + params.value.toFixed(2)"), json);
        assertFalse(json.contains("\"params =>"), "raw functions must not be quoted: " + json);

        String text = new AgGridColumnDef<>("note").setHeaderName("a \"quoted\" header").toJson();
        assertEquals("a \"quoted\" header", MAPPER.readTree(text).path("headerName").stringValue(null));
    }
}

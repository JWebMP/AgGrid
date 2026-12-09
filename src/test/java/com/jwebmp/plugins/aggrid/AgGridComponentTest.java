package com.jwebmp.plugins.aggrid;

import com.guicedee.modules.services.jsonrepresentation.IJsonRepresentation;
import com.jwebmp.plugins.aggrid.options.AgGridColumnDef;
import com.jwebmp.plugins.aggrid.options.enums.RowSelectionMode;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AgGridComponentTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    static class PeopleGrid extends AgGrid<PeopleGrid> {
        private final String rowId;

        PeopleGrid(String rowId) {
            this.rowId = rowId;
        }

        @Override
        public <T extends Collection<T> & IJsonRepresentation<T>> T fetchData() {
            return null;
        }

        @Override
        public String getRowIdFieldName() {
            return rowId;
        }
    }

    private static Map<String, Object> row(int id, String name) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("name", name);
        return row;
    }

    private static String field(List<String> fields, String prefix) {
        return fields.stream().filter(f -> f.startsWith(prefix)).findFirst()
                .orElseThrow(() -> new AssertionError("no field starting with " + prefix + " in " + fields));
    }

    @Test
    void rendersAgGridAngularElementBoundToGeneratedFields() {
        PeopleGrid grid = new PeopleGrid("id");
        grid.addColumnDef(new AgGridColumnDef<>("name", "Name"));
        grid.getOptions().setRowData(new ArrayList<>(List.of(row(1, "Ann"))));
        grid.enableRowSelection(RowSelectionMode.MULTIPLE);

        String html = grid.toString(true);
        assertTrue(html.startsWith("<ag-grid-angular"), html);
        assertTrue(html.contains("[gridOptions]=\"options\""), html);
        assertTrue(html.contains("[columnDefs]=\"columnDefs\""), html);
        assertTrue(html.contains("[rowData]=\"rowData\""), html);
        assertTrue(html.contains("[getRowId]=\"getRowId\""), html);
        assertTrue(html.contains("[rowSelection]=\"{mode: 'multiRow', enableClickSelection: true, checkboxes: false, headerCheckbox: false}\""), html);
        assertTrue(html.contains("(rowSelected)=\"rowSelected($event)\""), html);
        assertTrue(html.contains("(gridReady)=\"onGridReady($event)\""), html);
    }

    @Test
    void emitsTypeScriptFieldsWithJsonRowDataAndRowIdAccessor() {
        PeopleGrid grid = new PeopleGrid("id");
        grid.addColumnDef(new AgGridColumnDef<>("name", "Name"));
        grid.getOptions().setRowData(new ArrayList<>(List.of(row(1, "Ann"), row(2, "O'Brien \"Bob\""))));
        grid.toString(true);

        List<String> fields = grid.fields();
        String rowData = field(fields, "rowData: any[] = ");
        String json = rowData.substring("rowData: any[] = ".length(), rowData.lastIndexOf(';'));
        JsonNode parsed = MAPPER.readTree(json); // must be valid JSON, not Java Map.toString() output
        assertEquals(2, parsed.size());
        assertEquals("Ann", parsed.get(0).path("name").stringValue(null));
        assertEquals("O'Brien \"Bob\"", parsed.get(1).path("name").stringValue(null));

        assertEquals(
                "getRowId: GetRowIdFunc = (params: GetRowIdParams) => String(params.data.id);",
                field(fields, "getRowId:"));
        assertTrue(field(fields, "columnDefs:").contains("\"headerName\" : \"Name\""));
        assertTrue(field(fields, "defaultColDef:").contains("sortable: true"));
        assertTrue(field(fields, "options:").startsWith("options: GridOptions = {"));
    }

    @Test
    void gridWithoutRowIdOrDataOmitsTheBindingsInsteadOfEmittingBrokenOnes() {
        PeopleGrid grid = new PeopleGrid(null);
        String html = grid.toString(true);
        assertFalse(html.contains("[getRowId]"), html);
        assertFalse(html.contains("[columnDefs]"), html);
        assertFalse(html.contains("[rowData]"), html);
        assertFalse(html.contains("[rowSelection]"), html);

        List<String> fields = grid.fields();
        assertTrue(fields.stream().noneMatch(f -> f.startsWith("getRowId")), "params.data.null must never be emitted: " + fields);
        assertTrue(fields.stream().noneMatch(f -> f.startsWith("columnDefs")), fields.toString());
        assertTrue(fields.stream().noneMatch(f -> f.startsWith("rowData")), fields.toString());
        assertEquals("options:GridOptions={};", field(fields, "options:").replaceAll("\\s", ""));
    }

    @Test
    void rowsAddedBeforeAnyRowDataWasSetAreKept() {
        PeopleGrid grid = new PeopleGrid("id");
        grid.addRowData(row(1, "Ann"));
        grid.addRowData(List.of(row(2, "Bob"), row(3, "Cy")));
        grid.addRowData((List<Object>) null); // tolerated

        assertEquals(3, ((List<?>) grid.getOptions().getRowData()).size());
        grid.toString(true);
        assertTrue(field(grid.fields(), "rowData:").contains("\"Cy\""));
    }

    @Test
    void rawRowDataBindingWinsOverInlineRows() {
        PeopleGrid grid = new PeopleGrid("id");
        grid.getOptions().setRowDataRaw("this.people");
        grid.getOptions().setRowData(new ArrayList<>(List.of(row(1, "ignored"))));
        String html = grid.toString(true);
        assertTrue(html.contains("[rowData]=\"this.people\""), html);
        assertTrue(grid.fields().stream().noneMatch(f -> f.startsWith("rowData: any[]")), grid.fields().toString());
    }

    @Test
    void fluentSizingAndThemeSettersApplyStyleAndClass() {
        PeopleGrid grid = new PeopleGrid("id").setHeight("320px").setWidth("50%").setTheme("ag-theme-balham");
        String html = grid.toString(true);
        assertTrue(html.contains("ag-theme-balham"), html);
        assertTrue(html.contains("height:320px") || html.contains("height: 320px"), html);
        assertTrue(html.contains("width:50%") || html.contains("width: 50%"), html);
    }
}

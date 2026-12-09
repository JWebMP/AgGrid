package com.jwebmp.plugins.aggrid;

import com.guicedee.modules.services.jsonrepresentation.IJsonRepresentation;
import com.jwebmp.core.Page;
import com.jwebmp.core.base.angular.client.annotations.boot.NgBootConstructorBody;
import com.jwebmp.core.base.angular.client.annotations.boot.NgBootImportReference;
import com.jwebmp.core.base.angular.client.annotations.typescript.TsDependency;
import com.jwebmp.core.base.html.DivSimple;
import com.jwebmp.core.base.html.Script;
import com.jwebmp.plugins.aggrid.options.AgGridColumnDef;
import com.jwebmp.plugins.aggrid.options.enums.RowSelectionMode;
import com.jwebmp.testing.BrowserFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Writes the page the headless-browser specs in {@code src/test/browser} drive in Chrome (run them with
 * {@code node ../../testlib/browser/run.mjs .} after this test).
 * <p>
 * The AG Grid plugin only exists as a generated Angular component, {@code <ag-grid-angular>}, whose inputs are the TypeScript
 * fields {@link AgGrid#fields()} renders ({@code options}, {@code columnDefs}, {@code rowData}, {@code defaultColDef}) and whose
 * module registration is declared on {@link AgGridPageConfigurator}. The fixture contains, for every grid, a host element and exactly
 * those field values as the plugin renders them, plus the boot imports and boot statement of the page configurator as one
 * {@code <script type="module">}. The spec resolves the module names from the packages the plugin declares and creates the grids
 * with {@code createGrid}, which is what {@code ag-grid-angular} does with the same inputs.
 */
class AgGridBrowserFixtureTest {

    /** A grid declared the way an application declares one. */
    static class PeopleGrid extends AgGrid<PeopleGrid> {
        private final String rowId;

        PeopleGrid(String id, String rowId) {
            this.rowId = rowId;
            setID(id);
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

    private static Map<String, Object> person(int id, String name, int age, String city) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("name", name);
        row.put("age", age);
        row.put("city", city);
        return row;
    }

    private static PeopleGrid people(String id) {
        PeopleGrid grid = new PeopleGrid(id, "id");
        grid.addColumnDef(new AgGridColumnDef<>("name", "Name").setSortable(true).setFilter(true));
        grid.addColumnDef(new AgGridColumnDef<>("age", "Age").setSortable(true).setFilter("agNumberColumnFilter"));
        grid.addColumnDef(new AgGridColumnDef<>("city", "City"));
        grid.addRowData(person(1, "Ann", 31, "Oslo"));
        grid.addRowData(person(2, "Bob", 25, "Rome"));
        grid.addRowData(person(3, "Cy", 47, "Lima"));
        grid.addRowData(person(4, "Di", 19, "Oslo"));
        return grid;
    }

    /** The literal of a field {@link AgGrid#fields()} renders, without its TypeScript type and the closing semicolon. */
    private static String literal(List<String> fields, String prefix) {
        for (String field : fields) {
            if (field.startsWith(prefix)) {
                String value = field.substring(prefix.length()).trim();
                return value.endsWith(";") ? value.substring(0, value.length() - 1) : value;
            }
        }
        return "undefined";
    }

    @Test
    @DisplayName("Grids with rows, without rows, selectable and paged, for the browser")
    void gridsFixture() throws Exception {
        Map<String, PeopleGrid> grids = new LinkedHashMap<>();
        grids.put("people", people("people"));
        PeopleGrid empty = new PeopleGrid("empty", "id");
        empty.addColumnDef(new AgGridColumnDef<>("name", "Name"));
        empty.addColumnDef(new AgGridColumnDef<>("age", "Age"));
        grids.put("empty", empty);
        PeopleGrid selectable = people("selectable");
        selectable.enableRowSelection(RowSelectionMode.MULTIPLE);
        grids.put("selectable", selectable);
        PeopleGrid paged = people("paged");
        paged.getOptions().setPagination(true).setPaginationPageSize(2).setPaginationPageSizeSelector(List.of(2, 4));
        grids.put("paged", paged);

        Page<?> page = new Page<>();
        page.getOptions().setDynamicRender(false);
        page.getOptions().setTitle("AG Grid");
        DivSimple<?> body = new DivSimple<>();
        StringBuilder script = new StringBuilder("window.gridConfigs = {");
        boolean first = true;
        for (Map.Entry<String, PeopleGrid> e : grids.entrySet()) {
            PeopleGrid grid = e.getValue();
            String html = grid.toString(true);
            List<String> fields = grid.fields();
            Matcher selection = Pattern.compile("\\[rowSelection]=\"(\\{[^\"]*})\"").matcher(html);
            script.append(first ? "" : ",").append('"').append(e.getKey()).append("\":{")
                    .append("\"options\":").append(literal(fields, "options: GridOptions = ")).append(',')
                    .append("\"columnDefs\":").append(literal(fields, "columnDefs: (ColDef | ColGroupDef)[] = ")).append(',')
                    .append("\"rowData\":").append(literal(fields, "rowData: any[] = ")).append(',')
                    .append("\"defaultColDef\":").append(literal(fields, "defaultColDef: ColDef = ")).append(',')
                    .append("\"rowSelection\":").append(selection.find() ? selection.group(1) : "null").append(',')
                    .append("\"rowIdField\":\"").append(grid.getRowIdFieldName()).append("\"}");
            first = false;
            body.add(new DivSimple<>().setID(e.getKey()).addStyle("height", "260px").addStyle("width", "600px"));
        }
        script.append("};");
        page.getBody().add(body);
        page.getBody().add(new Script<>().setText(script.toString()));

        Map<String, String> dependencies = new TreeMap<>();
        for (TsDependency d : AgGridPageConfigurator.class.getAnnotationsByType(TsDependency.class)) {
            dependencies.put(d.value(), d.version());
        }
        assertEquals("^36.3.0", dependencies.get("ag-grid-community"));

        // the page configurator's boot imports and boot statement, which register the community modules
        StringBuilder module = new StringBuilder("<script type=\"module\" id=\"plugin-imports\">\n");
        for (NgBootImportReference ref : AgGridPageConfigurator.class.getAnnotationsByType(NgBootImportReference.class)) {
            module.append("import { ").append(ref.value()).append(" } from '").append(ref.reference()).append("';\n");
        }
        for (NgBootConstructorBody body1 : AgGridPageConfigurator.class.getAnnotationsByType(NgBootConstructorBody.class)) {
            module.append(body1.value()).append('\n');
        }
        module.append("import { createGrid } from 'ag-grid-community';\nwindow.agGrid = { createGrid };\nwindow.agGridReady = true;\n</script>\n");
        assertTrue(module.toString().contains("ModuleRegistry.registerModules([AllCommunityModule]);"), module.toString());

        String html = page.toString(true);
        assertTrue(html.indexOf("</head>") > 0 && html.indexOf("</head>") < html.indexOf("<body"), "head must precede the body: " + html);
        html = html.replace("</body>", module + "</body>");
        BrowserFixture.write("aggrid-grids", html, dependencies);
    }
}

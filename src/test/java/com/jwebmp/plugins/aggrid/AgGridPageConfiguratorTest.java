package com.jwebmp.plugins.aggrid;

import com.jwebmp.core.Page;
import com.jwebmp.core.base.angular.client.annotations.boot.NgBootConstructorBody;
import com.jwebmp.core.base.angular.client.annotations.boot.NgBootImportReference;
import com.jwebmp.core.base.angular.client.annotations.typescript.TsDependency;
import com.jwebmp.core.plugins.PluginInformation;
import com.jwebmp.core.services.IPageConfigurator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AgGridPageConfiguratorTest {

    @AfterEach
    void restore() {
        AgGridPageConfigurator.setEnabled(true);
    }

    @Test
    void contributesOnlyCommunityPackagesAtTheTargetedMajor() {
        Map<String, String> deps = new HashMap<>();
        for (TsDependency d : AgGridPageConfigurator.class.getAnnotationsByType(TsDependency.class)) {
            deps.put(d.value(), d.version());
        }
        assertEquals(Map.of("ag-grid-community", "^36.3.0", "ag-grid-angular", "^36.3.0"), deps);
        assertFalse(deps.containsKey("ag-grid-enterprise"), "enterprise is contributed by aggrid-enterprise only");
    }

    @Test
    void registersAllCommunityModulesAtBoot() {
        Map<String, String> refs = new HashMap<>();
        for (NgBootImportReference r : AgGridPageConfigurator.class.getAnnotationsByType(NgBootImportReference.class)) {
            refs.put(r.value(), r.reference());
        }
        assertEquals("ag-grid-community", refs.get("AllCommunityModule"));
        assertEquals("ag-grid-community", refs.get("ModuleRegistry"));
        assertEquals(
                "ModuleRegistry.registerModules([AllCommunityModule]);",
                AgGridPageConfigurator.class.getAnnotation(NgBootConstructorBody.class).value());
    }

    @Test
    void isServiceRegisteredEnabledByDefaultAndTogglable() throws Exception {
        try (var in = AgGridPageConfigurator.class.getResourceAsStream(
                "/META-INF/services/" + IPageConfigurator.class.getName())) {
            assertNotNull(in);
            assertTrue(new String(in.readAllBytes()).contains(AgGridPageConfigurator.class.getName()));
        }
        AgGridPageConfigurator configurator = new AgGridPageConfigurator();
        assertTrue(configurator.enabled());
        AgGridPageConfigurator.setEnabled(false);
        assertFalse(configurator.enabled());
        assertFalse(AgGridPageConfigurator.isEnabled());
    }

    @Test
    void configureReturnsTheSamePage() {
        Page<?> page = new Page<>();
        assertSame(page, new AgGridPageConfigurator().configure(page));
    }

    @Test
    void declaredPluginVersionMatchesNpmMajor() {
        String version = AgGridPageConfigurator.class.getAnnotation(PluginInformation.class).pluginVersion();
        assertTrue(version.startsWith("36."), version);
    }
}

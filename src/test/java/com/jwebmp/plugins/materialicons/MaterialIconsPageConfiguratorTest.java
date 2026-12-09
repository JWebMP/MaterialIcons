package com.jwebmp.plugins.materialicons;

import com.jwebmp.core.Page;
import com.jwebmp.core.base.angular.client.annotations.angularconfig.NgScript;
import com.jwebmp.core.base.angular.client.annotations.angularconfig.NgStyleSheet;
import com.jwebmp.core.base.angular.client.annotations.typescript.TsDependency;
import com.jwebmp.core.services.IPageConfigurator;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;

import static org.junit.jupiter.api.Assertions.*;

class MaterialIconsPageConfiguratorTest {

    @Test
    void declaresTheMdiFontNpmPackage() {
        TsDependency dependency = MaterialIconsPageConfigurator.class.getAnnotation(TsDependency.class);
        assertNotNull(dependency);
        assertEquals("@mdi/font", dependency.value());
        assertEquals("^7.4.47", dependency.version());
    }

    @Test
    void contributesTheStylesheetThatShipsInThePackageAndNoScripts() {
        NgStyleSheet css = MaterialIconsPageConfigurator.class.getAnnotation(NgStyleSheet.class);
        assertNotNull(css);
        assertEquals("node_modules/@mdi/font/css/materialdesignicons.min.css", css.value());
        assertEquals(0, MaterialIconsPageConfigurator.class.getAnnotationsByType(NgScript.class).length,
                "the web font needs no script");
    }

    @Test
    void isDiscoveredThroughTheServiceLoader() {
        var descriptor = MaterialIconsPageConfigurator.class.getModule().getDescriptor();
        assertNotNull(descriptor, "the plugin must run as a named JPMS module");
        assertEquals("com.jwebmp.plugins.materialicons", descriptor.name());
        boolean provided = descriptor.provides().stream()
                .filter(p -> p.service().equals(IPageConfigurator.class.getName()))
                .anyMatch(p -> p.providers().contains(MaterialIconsPageConfigurator.class.getName()));
        assertTrue(provided, "module-info must provide MaterialIconsPageConfigurator as an IPageConfigurator");
        try (var in = MaterialIconsPageConfigurator.class.getResourceAsStream(
                "/META-INF/services/" + IPageConfigurator.class.getName())) {
            assertNotNull(in);
            assertEquals(MaterialIconsPageConfigurator.class.getName(), new String(in.readAllBytes()).trim());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void leavesThePageItIsGivenUntouched() {
        MaterialIconsPageConfigurator configurator = new MaterialIconsPageConfigurator();
        Page<?> page = new Page<>();
        String before = page.toString(true);

        assertSame(page, configurator.configure(page));
        assertTrue(configurator.enabled());
        assertEquals(before, page.toString(true), "the stylesheet is delivered by the Angular build, not injected into the page");
    }
}

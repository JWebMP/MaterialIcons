package com.jwebmp.plugins.materialicons;

import com.jwebmp.core.base.angular.client.annotations.angularconfig.NgStyleSheet;
import com.jwebmp.core.base.angular.client.annotations.typescript.TsDependency;
import com.jwebmp.core.base.interfaces.ICssClassName;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Keeps the generated enums in step with the @mdi/font release the plugin declares. The fixture
 * {@code mdi-font-classes.txt} lists every icon class of that release's stylesheet; it is produced by
 * {@code src/tools/generate_mdi_icons.py}, so a constant that drifts (or a release bumped without
 * regenerating) fails here.
 */
class MDIIconsCatalogueTest {

    private static final String PREFIX = "mdi mdi-";

    private static Set<String> classes = new HashSet<>();
    private static final List<Enum<?>> constants = new ArrayList<>();
    private static String fixtureVersion;
    private static String fixtureStylesheet;

    @BeforeAll
    static void loadFixtureAndEnums() throws Exception {
        List<String> enumNames = new ArrayList<>();
        try (var in = MDIIconsCatalogueTest.class.getResourceAsStream("/mdi-font-classes.txt")) {
            assertNotNull(in, "mdi-font-classes.txt fixture is missing; run src/tools/generate_mdi_icons.py");
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                if (line.startsWith("# package @mdi/font ")) {
                    fixtureVersion = line.substring("# package @mdi/font ".length()).trim();
                } else if (line.startsWith("# stylesheet ")) {
                    fixtureStylesheet = line.substring("# stylesheet ".length()).trim();
                } else if (line.startsWith("# enums ")) {
                    enumNames.addAll(List.of(line.substring("# enums ".length()).trim().split(" ")));
                } else if (!line.isBlank() && !line.startsWith("#")) {
                    classes.add(line.trim());
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        for (String name : enumNames) {
            Class<?> type = Class.forName(MDIIcons.class.getPackageName() + "." + name);
            assertTrue(type.isEnum() && ICssClassName.class.isAssignableFrom(type), name);
            for (Object constant : type.getEnumConstants()) {
                constants.add((Enum<?>) constant);
            }
        }
    }

    private static boolean deprecated(Enum<?> constant) {
        try {
            Field field = constant.getDeclaringClass().getField(constant.name());
            return field.isAnnotationPresent(Deprecated.class);
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String suffix(Enum<?> constant) {
        String css = constant.toString();
        assertTrue(css.startsWith(PREFIX), css);
        return css.substring(PREFIX.length());
    }

    @Test
    void fixtureDescribesTheReleaseAndStylesheetThePluginDeclares() {
        TsDependency dependency = MaterialIconsPageConfigurator.class.getAnnotation(TsDependency.class);
        NgStyleSheet css = MaterialIconsPageConfigurator.class.getAnnotation(NgStyleSheet.class);

        assertEquals("^" + fixtureVersion, dependency.version(),
                "@TsDependency and the generated icon set must be the same @mdi/font release");
        assertEquals("node_modules/@mdi/font/" + fixtureStylesheet, css.value());
        assertTrue(classes.size() > 7000, "fixture should hold the whole stylesheet, found " + classes.size());
    }

    @Test
    void everyConstantRendersAClassThatExistsInTheDeclaredPackage() {
        assertTrue(constants.size() > 7000, "enums should cover the catalogue, found " + constants.size());
        List<String> missing = new ArrayList<>();
        for (Enum<?> constant : constants) {
            if (!classes.contains(suffix(constant))) {
                missing.add(constant.getDeclaringClass().getSimpleName() + "." + constant.name() + " -> " + constant);
            }
        }
        assertTrue(missing.isEmpty(), "constants without a class in @mdi/font " + fixtureVersion + ": " + missing);
    }

    @Test
    void everyClassOfThePackageHasAConstant() {
        Set<String> covered = new HashSet<>();
        for (Enum<?> constant : constants) {
            if (!deprecated(constant)) {
                covered.add(suffix(constant));
            }
        }
        Set<String> uncovered = new HashSet<>(classes);
        uncovered.removeAll(covered);
        assertTrue(uncovered.isEmpty(), "icons without a constant (regenerate): " + uncovered);
    }

    @Test
    void constantNamesAreUniqueAcrossAllEnumsAndCurrentConstantsMapToUniqueClasses() {
        Map<String, Enum<?>> names = new HashMap<>();
        Map<String, Enum<?>> renders = new HashMap<>();
        for (Enum<?> constant : constants) {
            Enum<?> sameName = names.put(constant.name(), constant);
            assertNull(sameName, constant.name() + " is declared in both " + sameName + "'s and "
                    + constant.getDeclaringClass().getSimpleName());
            if (!deprecated(constant)) {
                Enum<?> sameClass = renders.put(constant.toString(), constant);
                assertNull(sameClass, constant + " is rendered by both " + sameClass + " and " + constant.name());
            }
        }
    }

    @Test
    @SuppressWarnings("deprecation")
    void renamedIconsAreDeprecatedAndRenderTheirReplacement() {
        assertTrue(deprecated(MDIIcons.settings));
        assertEquals("mdi mdi-cog", MDIIcons.settings.toString());
        assertEquals("mdi mdi-tooltip-account", MDIIcons.account_location.toString());
        assertEquals("mdi mdi-book-lock", MDIIcons.book_secure.toString());
        assertEquals("mdi mdi-microsoft-windows", MDIIconsExtended2.microsoft_windows.toString());

        int deprecatedCount = 0;
        for (Enum<?> constant : constants) {
            if (deprecated(constant)) {
                deprecatedCount++;
                assertNotEquals(constant.name().toLowerCase().replace('_', '-').replace("$", ""), suffix(constant),
                        constant.name() + " is deprecated but renders its own name");
            }
        }
        assertTrue(deprecatedCount > 0);
        assertFalse(deprecated(MDIIcons.home));
        assertEquals("mdi mdi-home", MDIIcons.home.toString());
    }

    @Test
    void keywordAndDigitEscapesMapBackToTheClassName() {
        // names that are not legal java identifiers carry a leading dollar sign, which toString drops
        assertEquals("mdi mdi-import", MDIIcons.$import.toString());
        assertEquals("mdi mdi-null", MDIIcons.$null.toString());
        assertEquals("mdi mdi-package", MDIIcons.$package.toString());
        for (Enum<?> constant : constants) {
            String name = constant.name();
            if (name.startsWith("$")) {
                assertTrue(classes.contains(name.substring(1).replace('_', '-')), name);
            } else {
                assertFalse(Character.isDigit(name.charAt(0)), name + " is not a legal java identifier start");
            }
            if (!deprecated(constant)) {
                assertEquals(name.replace("$", "").replace('_', '-'), suffix(constant), name);
            }
        }
    }

    @Test
    void theOriginalCatalogueIsStillAvailableToCallers() {
        // constants used by other JWebMP modules and the documentation
        assertEquals("mdi mdi-magnify", MDIIcons.magnify.toString());
        assertEquals("mdi mdi-checkbox-blank-circle-outline", MDIIcons.checkbox_blank_circle_outline.toString());
        assertEquals("mdi mdi-message-text-outline", MDIIcons.message_text_outline.toString());
        assertEquals("mdi mdi-format-list-checks", MDIIcons.format_list_checks.toString());
    }
}

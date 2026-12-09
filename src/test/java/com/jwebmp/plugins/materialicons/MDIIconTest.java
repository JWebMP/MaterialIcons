package com.jwebmp.plugins.materialicons;

import com.jwebmp.core.Page;
import com.jwebmp.core.base.html.DivSimple;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MDIIconTest {

    private static String html(MDIIcon<?> icon) {
        Page<?> page = new Page<>();
        page.getOptions().setDynamicRender(false);
        page.getBody().add(new DivSimple<>().add(icon));
        return page.toString(true);
    }

    private static boolean isDeprecated(MDIIcons icon) {
        try {
            return MDIIcons.class.getField(icon.name()).isAnnotationPresent(Deprecated.class);
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void everyIconMapsToTheMdiClassPair() {
        Map<String, MDIIcons> seen = new HashMap<>();
        for (MDIIcons icon : MDIIcons.values()) {
            String css = icon.toString();
            assertTrue(css.matches("mdi mdi-[a-z0-9]+(-[a-z0-9]+)*"), "bad class for " + icon.name() + ": '" + css + "'");
            if (isDeprecated(icon)) {
                // a renamed icon deliberately renders the same class as its replacement
                continue;
            }
            MDIIcons previous = seen.put(css, icon);
            assertNull(previous, css + " is produced by both " + previous + " and " + icon.name());
        }
        assertTrue(seen.size() > 1800, "expected the whole original catalogue, found " + seen.size());
    }

    @Test
    void underscoresBecomeDashesAndReservedWordEscapesAreDropped() {
        assertEquals("mdi mdi-account", MDIIcons.account.toString());
        assertEquals("mdi mdi-account-box-outline", MDIIcons.account_box_outline.toString());
        // enum constants cannot be java keywords, so those icons are declared with a leading dollar sign
        assertEquals("mdi mdi-import", MDIIcons.$import.toString());
        assertEquals("mdi mdi-switch", MDIIcons.$switch.toString());
    }

    @Test
    void rendersAnItalicCarryingTheIconClasses() {
        String html = html(new MDIIcon<>(MDIIcons.account_circle));

        assertTrue(html.contains("<i class=\"mdi mdi-account-circle\""), html);
    }

    @Test
    void setIconChangesWhatIsRenderedAndChains() {
        MDIIcon<?> icon = new MDIIcon<>(MDIIcons.account);
        assertSame(icon, icon.setIcon(MDIIcons.account_key));

        String html = html(icon);

        assertEquals(MDIIcons.account_key, icon.getIcon());
        assertEquals("mdi mdi-account-key", icon.getClassName());
        assertTrue(html.contains("mdi mdi-account-key"), html);
        assertFalse(html.contains("mdi-account\""), html);
    }

    @Test
    void anIconWithoutASelectionRendersWithoutMdiClasses() {
        MDIIcon<?> icon = new MDIIcon<>();

        String html = html(icon);

        assertNull(icon.getIcon());
        assertNull(icon.getClassName());
        assertTrue(html.contains("<i"), html);
        assertFalse(html.contains("mdi"), html);
    }
}

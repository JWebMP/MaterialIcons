package com.jwebmp.plugins.materialicons;

import com.jwebmp.core.Page;
import com.jwebmp.core.base.angular.client.annotations.angularconfig.NgStyleSheet;
import com.jwebmp.core.base.angular.client.annotations.typescript.TsDependency;
import com.jwebmp.core.base.html.DivSimple;
import com.jwebmp.core.base.interfaces.ICssClassName;
import com.jwebmp.testing.BrowserFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Writes the pages the headless-browser specs in {@code src/test/browser} drive in Chrome (run them with
 * {@code node ../../testlib/browser/run.mjs .} after this test). The head links the stylesheet the configurator declares
 * with {@code @NgStyleSheet} and the npm dependency is the configurator's {@code @TsDependency} package.
 */
class MaterialIconsBrowserFixtureTest {

    static String page(Page<?> page) {
        StringBuilder head = new StringBuilder();
        for (NgStyleSheet sheet : MaterialIconsPageConfigurator.class.getAnnotationsByType(NgStyleSheet.class)) {
            assertTrue(sheet.value().startsWith("node_modules/"), sheet.value());
            head.append("<link rel=\"stylesheet\" href=\"/").append(sheet.value()).append("\">\n");
        }
        return page.toString(true).replace("</head>", head + "</head>");
    }

    static Map<String, String> declaredDependencies() {
        Map<String, String> deps = new TreeMap<>();
        for (TsDependency d : MaterialIconsPageConfigurator.class.getAnnotationsByType(TsDependency.class)) {
            deps.put(d.value(), d.version());
        }
        assertFalse(deps.isEmpty(), "the configurator declares no npm package");
        return deps;
    }

    private static Page<?> newPage() {
        Page<?> page = new Page<>();
        page.getOptions().setDynamicRender(false);
        return page;
    }

    private static void addAll(DivSimple<?> into, Enum<?>[] icons) {
        for (Enum<?> constant : icons) {
            MDIIcon<?> icon = new MDIIcon<>((ICssClassName) constant);
            icon.addAttribute("data-icon", constant.getDeclaringClass().getSimpleName() + "." + constant.name());
            into.add(icon);
        }
    }

    @Test
    @DisplayName("Every MDI constant of every enum on one page")
    void everyConstant() {
        Page<?> page = newPage();
        DivSimple<?> all = new DivSimple<>();
        all.setID("all");
        addAll(all, MDIIcons.values());
        addAll(all, MDIIconsExtended1.values());
        addAll(all, MDIIconsExtended2.values());
        addAll(all, MDIIconsExtended3.values());
        page.getBody().add(all);
        BrowserFixture.write("material-icons-all", page(page), declaredDependencies());
    }

    @Test
    @DisplayName("Variants: size, colour, accessibility attributes, fallback and re-selection")
    void variants() {
        Page<?> page = newPage();
        DivSimple<?> div = new DivSimple<>();
        div.setID("variants");

        MDIIcon<?> plain = new MDIIcon<>(MDIIcons.account);
        plain.addAttribute("data-case", "plain");
        MDIIcon<?> big = new MDIIcon<>(MDIIcons.account);
        big.addAttribute("data-case", "big");
        big.addStyle("font-size", "64px");
        MDIIcon<?> red = new MDIIcon<>(MDIIcons.account_circle);
        red.addAttribute("data-case", "red");
        red.addStyle("color", "rgb(255, 0, 0)");
        MDIIcon<?> decorative = new MDIIcon<>(MDIIcons.account_key);
        decorative.addAttribute("data-case", "decorative");
        decorative.addAttribute("aria-hidden", "true");
        MDIIcon<?> labelled = new MDIIcon<>(MDIIcons.account_alert);
        labelled.addAttribute("data-case", "labelled");
        labelled.addAttribute("role", "img");
        labelled.addAttribute("aria-label", "Account alert");
        labelled.addAttribute("title", "Account alert");
        MDIIcon<?> none = new MDIIcon<>();
        none.addAttribute("data-case", "none");
        MDIIcon<?> swapped = new MDIIcon<>(MDIIcons.account);
        swapped.addAttribute("data-case", "swapped");
        swapped.setIcon(MDIIcons.account_key);
        MDIIcon<?> renamed = new MDIIcon<>(MDIIcons.youtube_play);
        renamed.addAttribute("data-case", "renamed");
        MDIIcon<?> spinning = new MDIIcon<>(MDIIcons.account);
        spinning.addAttribute("data-case", "spin");
        spinning.addClass("mdi-spin");
        MDIIcon<?> rotated = new MDIIcon<>(MDIIcons.account);
        rotated.addAttribute("data-case", "rotate");
        rotated.addClass("mdi-rotate-90");

        for (MDIIcon<?> i : List.of(plain, big, red, decorative, labelled, none, swapped, renamed, spinning, rotated)) {
            div.add(i);
        }
        page.getBody().add(div);
        BrowserFixture.write("material-icons-variants", page(page), declaredDependencies());
    }
}

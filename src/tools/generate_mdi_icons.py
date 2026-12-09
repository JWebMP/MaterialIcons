#!/usr/bin/env python3
"""
Regenerates the MDIIcons enums and the test fixture from the npm packages @mdi/font and @mdi/svg.

Inputs (both packages MUST be the same version, and that version is the one declared by
MaterialIconsPageConfigurator's @TsDependency):

  @mdi/font  - css/materialdesignicons.min.css is the declared stylesheet; every ".mdi-<name>::before"
               rule in it is an icon class that really exists, so it is the source of truth
  @mdi/svg   - meta.json lists every icon with its upstream aliases (previous names), used to map
               constants that were renamed upstream

Typical run (see README.md, "Updating the icon set"). The packages are untrusted downloads: unpack
them into a fresh empty directory and never run anything from inside it. This script only reads
the files and runs no package scripts:

  npm pack @mdi/font@<version> --ignore-scripts      (in an empty scratch directory)
  npm pack @mdi/svg@<version>  --ignore-scripts      (in another empty scratch directory)
  tar xzf mdi-font-<version>.tgz   /   tar xzf mdi-svg-<version>.tgz
  python -I src/tools/generate_mdi_icons.py --font <scratch1>/package --svg <scratch2>/package

Rules
  * An existing constant whose class still exists is kept exactly as it is (and stays in its enum).
  * An existing constant whose class is gone is kept ONLY when an upstream alias names a current
    icon. It is then marked @Deprecated, its Javadoc points at the replacement, and it renders the
    replacement's class. When an alias names several icons the shortest replacement name wins
    (ties alphabetically); those picks are printed as AMBIGUOUS so they can be reviewed.
  * An existing constant with no upstream alias is dropped (printed as DROPPED).
  * Every icon class without a constant gets a new one. MDIIcons itself is frozen to the legacy
    names (a JVM class initializer is limited to 64 KB, which caps an enum at roughly 3,000
    constants), so new icons go to MDIIconsExtended1, MDIIconsExtended2, ... of at most
    MAX_PER_ENUM constants each, filled in alphabetical order.
  * Names that are not legal Java identifiers (java keywords, leading digit) get a leading "$",
    which MDIIcons.toString() strips again.

Only the Python 3 standard library is used. Run with "python -I" so no local modules are imported.
"""
import argparse
import json
import re
import sys
from pathlib import Path

MAX_PER_ENUM = 2500
LEGACY_ENUM = "MDIIcons"
EXTENDED_PREFIX = "MDIIconsExtended"
PACKAGE = "com.jwebmp.plugins.materialicons"
DEFAULT_STYLESHEET = "css/materialdesignicons.min.css"
FIXTURE_NAME = "mdi-font-classes.txt"

JAVA_KEYWORDS = {
    "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const",
    "continue", "default", "do", "double", "else", "enum", "extends", "final", "finally", "float",
    "for", "goto", "if", "implements", "import", "instanceof", "int", "interface", "long", "native",
    "new", "package", "private", "protected", "public", "return", "short", "static", "strictfp",
    "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try", "void",
    "volatile", "while", "true", "false", "null", "_", "yield", "record", "var", "sealed", "permits",
}

CONSTANT_LINE = re.compile(r'^\s{4}(\$?[A-Za-z_][A-Za-z_0-9]*)(?:\("([a-z0-9-]+)"\))?\s*[,;]\s*$')


def css_name(ident):
    """The class suffix for a Java identifier - the same transformation as MDIIcons.toString()."""
    return ident.lower().replace("_", "-").replace("$", "")


def java_ident(css):
    ident = css.replace("-", "_")
    return "$" + ident if (ident[0].isdigit() or ident in JAVA_KEYWORDS) else ident


def read_package(path, name):
    pkg = json.loads((path / "package.json").read_text(encoding="utf-8"))
    if pkg.get("name") != name:
        sys.exit("%s is not the %s package (name=%s)" % (path, name, pkg.get("name")))
    return pkg


def read_icon_classes(stylesheet):
    css = stylesheet.read_text(encoding="utf-8")
    # an icon class is one with a ::before rule that sets the glyph; ".mdi-dark:before" and friends are modifiers
    classes = set(re.findall(r"\.mdi-([a-z0-9-]+)::before\s*\{\s*content", css))
    if len(classes) < 1000:
        sys.exit("only %d icon classes found in %s - unexpected stylesheet format" % (len(classes), stylesheet))
    return classes


def read_aliases(meta_path, classes):
    """alias -> sorted list of current icon names that list it as a previous name."""
    aliases = {}
    for icon in json.loads(meta_path.read_text(encoding="utf-8")):
        if icon["name"] not in classes:
            continue
        for alias in icon.get("aliases", []):
            aliases.setdefault(alias, []).append(icon["name"])
    return {alias: sorted(names, key=lambda n: (len(n), n)) for alias, names in aliases.items()}


def read_existing(java_dir):
    """Existing generated enums -> ordered list of (enum, identifier, explicit target class or None)."""
    found = []
    files = sorted(java_dir.glob(LEGACY_ENUM + "*.java"),
                   key=lambda p: (p.stem != LEGACY_ENUM, len(p.stem), p.stem))
    newline = "\n"
    for path in files:
        raw = path.read_bytes().decode("utf-8")
        if path.stem == LEGACY_ENUM and "\r\n" in raw:
            newline = "\r\n"
        for line in raw.splitlines():
            m = CONSTANT_LINE.match(line)
            if m and not line.strip().startswith(("private", "public", "static")):
                found.append((path.stem, m.group(1), m.group(2)))
    return found, newline


def render_enum(name, entries, version, by_class, newline):
    """entries: list of (ident, target or None, own css name, ambiguous candidates or None)."""
    out = []
    out.append("package %s;" % PACKAGE)
    out.append("")
    out.append("import com.jwebmp.core.base.interfaces.ICssClassName;")
    out.append("")
    out.append("import static com.guicedee.modules.services.jsonrepresentation.json.StaticStrings.*;")
    out.append("")
    out.append("/**")
    if name == LEGACY_ENUM:
        out.append(" * The list of icons for the mdi icon set: the original catalogue, kept source compatible.")
        out.append(" * <p>")
        out.append(" * Every constant renders a class that exists in @mdi/font %s. Icons that upstream renamed are kept" % version)
        out.append(" * as {@link Deprecated} constants that render the replacement's class. Icons added since the original")
        out.append(" * catalogue live in the {@code %s} enums (a single enum cannot hold them all)." % EXTENDED_PREFIX)
    else:
        out.append(" * Icons of @mdi/font %s that are not in {@link %s}; one enum cannot hold the whole set because a" % (version, LEGACY_ENUM))
        out.append(" * class initializer is limited to 64 KB. Constants are named after the class without the {@code mdi-} prefix,")
        out.append(" * dashes replaced by underscores; names that are not legal Java identifiers carry a leading dollar sign.")
    out.append(" * <p>")
    out.append(" * Generated by {@code src/tools/generate_mdi_icons.py}; do not edit by hand.")
    out.append(" */")
    out.append("public enum %s implements ICssClassName {" % name)
    for ident, target, own, ambiguous in entries:
        if target is not None:
            enum_name, repl_ident = by_class[target]
            out.append("    /**")
            out.append("     * Removed upstream as {@code mdi-%s}; renders {@code mdi-%s}." % (own, target))
            if ambiguous:
                out.append("     * Upstream lists several replacements (%s); the shortest was chosen." % ", ".join(ambiguous))
            out.append("     *")
            out.append("     * @deprecated use {@link %s#%s}" % (enum_name, repl_ident))
            out.append("     */")
            out.append("    @Deprecated")
            out.append('    %s("%s"),' % (ident, target))
        else:
            out.append("    %s," % ident)
    out.append("    ;")
    out.append("")
    out.append("    private static final String mdiClassPrefix = \"mdi mdi-\";")
    out.append("")
    out.append("    private final String replacementClass;")
    out.append("")
    out.append("    %s() {" % name)
    out.append("        this(null);")
    out.append("    }")
    out.append("")
    out.append("    %s(String replacementClass) {" % name)
    out.append("        this.replacementClass = replacementClass;")
    out.append("    }")
    out.append("")
    out.append("    @Override")
    out.append("    public String toString() {")
    out.append("        if (replacementClass != null) {")
    out.append("            return mdiClassPrefix + replacementClass;")
    out.append("        }")
    out.append("        return mdiClassPrefix")
    out.append("                + name().toLowerCase()")
    out.append("                        .replace(CHAR_UNDERSCORE, CHAR_DASH)")
    out.append("                        .replaceAll(STRING_DOLLAR_ESCAPED, STRING_EMPTY);")
    out.append("    }")
    out.append("}")
    return newline.join(out) + newline


def main():
    here = Path(__file__).resolve().parent
    module = here.parent.parent
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--font", required=True, type=Path, help="unpacked @mdi/font package directory (contains package.json)")
    ap.add_argument("--svg", required=True, type=Path, help="unpacked @mdi/svg package directory (contains meta.json)")
    ap.add_argument("--stylesheet", default=DEFAULT_STYLESHEET, help="stylesheet inside @mdi/font declared by the plugin")
    ap.add_argument("--java-dir", type=Path, default=module / "src/main/java" / PACKAGE.replace(".", "/"))
    ap.add_argument("--fixture-dir", type=Path, default=module / "src/test/resources")
    args = ap.parse_args()

    font_pkg = read_package(args.font, "@mdi/font")
    svg_pkg = read_package(args.svg, "@mdi/svg")
    version = font_pkg["version"]
    if svg_pkg["version"] != version:
        sys.exit("@mdi/font %s and @mdi/svg %s differ; use the same release" % (version, svg_pkg["version"]))
    stylesheet = args.font / args.stylesheet
    if not stylesheet.is_file():
        sys.exit("%s does not exist in @mdi/font %s; update --stylesheet and @NgStyleSheet" % (args.stylesheet, version))

    classes = read_icon_classes(stylesheet)
    aliases = read_aliases(args.svg / "meta.json", classes)
    existing, newline = read_existing(args.java_dir)

    # decide what happens to every existing constant: (enum, ident, own, target, ambiguous)
    entries, dropped, ambiguous_picks = [], [], []
    for enum_name, ident, target in existing:
        own = css_name(ident)
        if own in classes:
            entries.append((enum_name, ident, own, None, None))
            continue
        wanted = target if target is not None and target in classes else None
        candidates = [wanted] if wanted else None
        if candidates is None:
            for lookup in ([target] if target else []) + [own]:
                if lookup in aliases:
                    candidates = aliases[lookup]
                    break
        if not candidates:
            dropped.append((enum_name, ident, own))
            continue
        pick = candidates[0]
        # a pick made earlier from an ambiguous alias must stay flagged on later runs
        listed = aliases.get(own, candidates)
        many = listed if len(listed) > 1 and pick in listed else None
        if many:
            ambiguous_picks.append((ident, own, pick, many))
        entries.append((enum_name, ident, own, pick, many))

    present = {own for _, _, own, target, _ in entries if target is None}
    counts = {}
    for enum_name, *_ in entries:
        counts[enum_name] = counts.get(enum_name, 0) + 1
    extended = sorted((n for n in counts if n.startswith(EXTENDED_PREFIX)), key=lambda n: int(n[len(EXTENDED_PREFIX):] or 0))
    new_classes = sorted(classes - present)
    existing_idents = {ident for _, ident, *_ in entries}
    current = extended[-1] if extended else None
    for css in new_classes:
        if current is None or counts[current] >= MAX_PER_ENUM:
            current = "%s%d" % (EXTENDED_PREFIX, len(extended) + 1)
            extended.append(current)
            counts[current] = 0
        ident = java_ident(css)
        if ident in existing_idents:
            sys.exit("identifier clash for new class %s -> %s" % (css, ident))
        existing_idents.add(ident)
        entries.append((current, ident, css, None, None))
        counts[current] += 1

    by_class = {own: (enum_name, ident) for enum_name, ident, own, target, _ in entries if target is None}
    enum_order = [LEGACY_ENUM] + extended
    for enum_name in enum_order:
        mine = sorted((e for e in entries if e[0] == enum_name), key=lambda e: (e[2], e[1]))
        body = [(ident, target, own, many) for _, ident, own, target, many in mine]
        (args.java_dir / (enum_name + ".java")).write_bytes(
            render_enum(enum_name, body, version, by_class, newline).encode("utf-8"))

    args.fixture_dir.mkdir(parents=True, exist_ok=True)
    fixture = ["# Icon classes (without the mdi- prefix) found in the declared stylesheet of @mdi/font.",
               "# Generated by src/tools/generate_mdi_icons.py - do not edit by hand.",
               "# package @mdi/font %s" % version,
               "# stylesheet %s" % args.stylesheet,
               "# enums %s" % " ".join(enum_order)] + sorted(classes)
    (args.fixture_dir / FIXTURE_NAME).write_bytes(("\n".join(fixture) + "\n").encode("utf-8"))

    deprecated = [e for e in entries if e[3] is not None]
    print("@mdi/font %s: %d icon classes; enums: %s" % (version, len(classes), ", ".join(
        "%s=%d" % (n, counts.get(n, 0) if n != LEGACY_ENUM else sum(1 for e in entries if e[0] == n)) for n in enum_order)))
    print("kept unchanged: %d, deprecated: %d, dropped: %d, added: %d" % (
        len(entries) - len(deprecated) - len(new_classes), len(deprecated), len(dropped), len(new_classes)))
    for _, ident, own, target, _ in deprecated:
        print("DEPRECATED %s -> mdi-%s" % (ident, target))
    for ident, own, pick, many in ambiguous_picks:
        print("AMBIGUOUS %s -> %s (candidates: %s)" % (ident, pick, ", ".join(many)))
    for enum_name, ident, own in dropped:
        print("DROPPED %s.%s (mdi-%s)" % (enum_name, ident, own))


if __name__ == "__main__":
    main()

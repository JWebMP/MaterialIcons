import test from 'node:test';
import assert from 'node:assert/strict';

const { openFixture, assertCleanLoad, closeBrowser } = await import(process.env.JWEBMP_BROWSER_HARNESS);
const dir = process.env.PLUGIN_DIR;
const FONT = 'Material Design Icons';
const FONT_FILE = /materialdesignicons-webfont\.(woff2|woff|ttf|eot)$/;

test.after(closeBrowser);

/**
 * Runs in the page: for each element whose ::before content is the glyph, draws that character on a canvas with the icon
 * font and with a plain fallback font. A glyph the icon font does not have falls back and therefore draws exactly what the
 * fallback draws; a real glyph draws something else, and something visible.
 */
const GLYPH_PROBE = () => {
  const SIZE = 48;
  const paint = (ch, family) => {
    const c = document.createElement('canvas'); c.width = c.height = SIZE * 2;
    const x = c.getContext('2d', { willReadFrequently: true });
    x.font = `${SIZE}px ${family}`; x.textBaseline = 'top'; x.fillStyle = '#000'; x.fillText(ch, 4, 4);
    const d = x.getImageData(0, 0, c.width, c.height).data;
    let ink = 0; for (let i = 3; i < d.length; i += 4) if (d[i] > 40) ink++;
    let h = 7; for (let i = 3; i < d.length; i += 4) h = (h * 31 + d[i]) >>> 0;
    return { ink, key: String(h) };
  };
  return (els) => els.map((el) => {
    const cs = getComputedStyle(el), before = getComputedStyle(el, '::before');
    const raw = before.content;
    const ch = raw && raw !== 'none' && raw !== 'normal' ? raw.replace(/^["']|["']$/g, '') : '';
    const family = before.fontFamily;
    const rect = el.getBoundingClientRect();
    const real = ch ? paint(ch, family) : { ink: 0, key: '' };
    const fallback = ch ? paint(ch, 'serif') : { ink: 0, key: '' };
    return { name: el.getAttribute('data-icon') ?? el.className, cls: el.className, ch, len: [...ch].length, code: ch ? ch.codePointAt(0).toString(16) : '', family, width: rect.width, height: rect.height,
      ink: real.ink, differsFromFallback: real.key !== fallback.key, transform: cs.transform };
  });
};

test('every MDI constant of every enum renders a glyph from the loaded Material Design Icons font', async () => {
  const f = await openFixture(dir, 'material-icons-all', { jwScript: false });
  try {
    assertCleanLoad(f);
    await f.page.evaluate((fam) => document.fonts.load(`48px "${fam}"`), FONT);
    const fontLoaded = await f.page.evaluate((fam) => document.fonts.check(`48px "${fam}"`) && [...document.fonts].some((x) => x.family.replace(/["']/g, '') === fam && x.status === 'loaded'), FONT);
    assert.ok(fontLoaded, 'the Material Design Icons font face did not load');
    assert.ok(f.site.requests.some((r) => FONT_FILE.test(r.path) && r.status === 200), 'no font file was served: ' + JSON.stringify(f.site.requests.map((r) => r.path)));
    const results = await f.page.evaluate(`(${GLYPH_PROBE.toString()})()(Array.from(document.querySelectorAll('#all i')))`);
    assert.ok(results.length >= 7400, 'expected every constant on the page, got ' + results.length);
    // mdi-blank is the font's deliberate empty spacer glyph: it must be in the font (differs from the fallback) but draws nothing
    const SPACERS = ['MDIIconsExtended1.blank'];
    const spacers = results.filter((r) => SPACERS.includes(r.name));
    assert.equal(spacers.length, SPACERS.length);
    for (const r of spacers) assert.ok(r.differsFromFallback && r.ink === 0, 'the blank glyph must come from the font and be empty: ' + JSON.stringify(r));
    const bad = results.filter((r) => !SPACERS.includes(r.name))
      .filter((r) => r.len !== 1 || r.width <= 0 || r.ink === 0 || !r.differsFromFallback || !/Material Design Icons/i.test(r.family))
      .map((r) => `${r.name} (${r.cls}) content=${r.code} width=${r.width} ink=${r.ink} differs=${r.differsFromFallback} family=${r.family}`);
    assert.deepEqual(bad.slice(0, 40), [], `${bad.length} of ${results.length} icons have no visible glyph:\n` + bad.slice(0, 40).join('\n'));
    const distinct = new Set(results.map((r) => r.code)).size;
    assert.ok(distinct >= 6000, 'suspiciously few distinct glyphs: ' + distinct);
    assert.equal(await f.page.locator('#all > i.mdi').count(), results.length);
    // every class is exactly "mdi mdi-<name>": the base class carries the font, without it the glyph code point would not render
    const classes = new Set(results.map((r) => r.cls.split(' ')[0]));
    assert.deepEqual([...classes], ['mdi']);
  } finally { await f.close(); }
});

test('size, colour, accessibility attributes, renamed icons, fallback and re-selection render as the plugin emitted them', async () => {
  const f = await openFixture(dir, 'material-icons-variants', { jwScript: false });
  try {
    assertCleanLoad(f);
    await f.page.evaluate((fam) => document.fonts.load(`48px "${fam}"`), FONT);
    const by = (name) => f.page.locator(`[data-case="${name}"]`);
    const small = await by('plain').evaluate((e) => e.getBoundingClientRect().width);
    const big = await by('big').evaluate((e) => e.getBoundingClientRect().width);
    assert.ok(small > 0 && big > small * 2, `64px icon (${big}) must be much wider than the default (${small})`);
    assert.equal(await by('red').evaluate((e) => getComputedStyle(e).color), 'rgb(255, 0, 0)');
    assert.equal(await by('decorative').getAttribute('aria-hidden'), 'true');
    const labelled = f.page.getByRole('img', { name: 'Account alert' });
    assert.equal(await labelled.count(), 1, 'role=img with an aria-label must be exposed as a named image');
    const tree = await f.page.locator('body').ariaSnapshot();
    assert.ok(!/account-key/i.test(tree), 'the decorative icon leaked into the accessibility tree:\n' + tree);
    // no icon chosen: an empty <i> without the mdi classes, no glyph, no space
    const none = await by('none').evaluate((e) => ({ cls: e.className, w: e.getBoundingClientRect().width, content: getComputedStyle(e, '::before').content }));
    assert.equal(none.cls, '');
    assert.equal(none.w, 0);
    assert.ok(['none', 'normal'].includes(none.content), none.content);
    // re-selecting replaced the icon
    const swapped = await by('swapped').evaluate((e) => e.className);
    assert.equal(swapped, 'mdi mdi-account-key');
    // a renamed (deprecated) constant draws its replacement's glyph
    const renamed = await by('renamed').evaluate((e) => ({ cls: e.className, w: e.getBoundingClientRect().width, content: getComputedStyle(e, '::before').content }));
    assert.equal(renamed.cls, 'mdi mdi-youtube');
    assert.ok(renamed.w > 0 && renamed.content !== 'none', JSON.stringify(renamed));
    // the stylesheet's modifier classes work on the plugin's element
    assert.notEqual(await by('spin').evaluate((e) => getComputedStyle(e, '::before').animationName), 'none');
    assert.notEqual(await by('rotate').evaluate((e) => getComputedStyle(e, '::before').transform), 'none');
  } finally { await f.close(); }
});

test('without the font file the glyphs cannot be drawn and the break is detectable (regression guard)', async () => {
  const f = await openFixture(dir, 'material-icons-variants', {
    jwScript: false,
    extraRoutes: Object.fromEntries(['woff2', 'woff', 'ttf', 'eot'].map((ext) => [`/node_modules/@mdi/font/fonts/materialdesignicons-webfont.${ext}`, (req, res) => { res.writeHead(404); res.end('gone'); return true; }])),
  });
  try {
    assert.ok(f.failedRequests.some((x) => /materialdesignicons-webfont/.test(x)), 'the missing font must be reported: ' + JSON.stringify(f.failedRequests));
    const results = await f.page.evaluate(`(${GLYPH_PROBE.toString()})()(Array.from(document.querySelectorAll('[data-case="plain"], [data-case="swapped"]')))`);
    assert.equal(results.filter((r) => r.differsFromFallback && r.ink > 0).length, 0);
  } finally { await f.close(); }
});

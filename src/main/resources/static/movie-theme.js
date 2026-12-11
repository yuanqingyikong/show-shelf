(() => {
  'use strict';
  const DEFAULT_THEME_COLOR = '#E96F9D';

  function normalizeHex(value) {
    let color = String(value || '').trim();
    if (!color.startsWith('#')) color = `#${color}`;
    if (/^#[\da-f]{3}$/i.test(color)) color = `#${color[1]}${color[1]}${color[2]}${color[2]}${color[3]}${color[3]}`;
    return /^#[\da-f]{6}$/i.test(color) ? color.toUpperCase() : DEFAULT_THEME_COLOR;
  }

  function hexToHsl(hex) {
    const color = normalizeHex(hex);
    const r = parseInt(color.slice(1, 3), 16) / 255; const g = parseInt(color.slice(3, 5), 16) / 255; const b = parseInt(color.slice(5, 7), 16) / 255;
    const max = Math.max(r, g, b); const min = Math.min(r, g, b); const delta = max - min; let h = 0;
    if (delta) h = max === r ? 60 * (((g - b) / delta) % 6) : max === g ? 60 * ((b - r) / delta + 2) : 60 * ((r - g) / delta + 4);
    if (h < 0) h += 360;
    const l = (max + min) / 2; const s = delta ? delta / (1 - Math.abs(2 * l - 1)) : 0;
    return { h: Math.round(h), s: s * 100, l: l * 100 };
  }

  function applyThemeColor(value, forcedDark) {
    const color = normalizeHex(value); const { h, s, l } = hexToHsl(color); const style = document.documentElement.style;
    const hsl = (saturation, lightness) => `hsl(${h} ${Math.round(saturation)}% ${Math.round(lightness)}%)`;
    const isDark = typeof forcedDark === 'boolean' ? forcedDark : l < 32; const toneSaturation = s < 8 ? 0 : Math.min(82, s);
    const accentLightness = l < 10 ? 34 : l > 88 ? 44 : l;
    const accentBackground = l < 10 || l > 88 ? hsl(Math.max(18, toneSaturation * .55), accentLightness) : color;
    style.setProperty('--theme-hue', h);
    style.setProperty('--pink', color);
    style.setProperty('--accent-bg', accentBackground);
    style.setProperty('--accent-text', accentLightness > 62 ? '#2D2227' : '#FFFFFF');
    if (isDark) {
      style.colorScheme = 'dark';
      style.setProperty('--pink-deep', hsl(toneSaturation * .55, 72));
      style.setProperty('--petal', hsl(toneSaturation * .42, 58));
      style.setProperty('--paper', hsl(toneSaturation * .12, 13));
      style.setProperty('--ink', hsl(toneSaturation * .08, 92));
      style.setProperty('--muted', hsl(toneSaturation * .1, 68));
      style.setProperty('--line', hsl(toneSaturation * .16, 26));
      style.setProperty('--soft', hsl(toneSaturation * .16, 17));
      style.setProperty('--hero-start', hsl(toneSaturation * .18, 15));
      style.setProperty('--hero-end', hsl(toneSaturation * .22, 20));
      style.setProperty('--cover-start', hsl(toneSaturation * .2, 20));
      style.setProperty('--dialog-cover', hsl(toneSaturation * .14, 15));
      style.setProperty('--accent-muted', hsl(toneSaturation * .3, 72));
      style.setProperty('--page-end', hsl(toneSaturation * .1, 11));
      style.setProperty('--surface', hsl(toneSaturation * .12, 16));
      style.setProperty('--surface-glass', `hsl(${h} ${Math.round(toneSaturation * .14)}% 15% / .88)`);
      style.setProperty('--button-bg', accentBackground);
      style.setProperty('--button-text', '#FFFFFF');
      style.setProperty('--gold', '#c99268');
      style.setProperty('--gold-text', '#dfb08b');
      style.setProperty('--gold-line', 'rgba(201, 146, 104, .32)');
      style.setProperty('--orb', `hsl(${h} ${Math.round(toneSaturation * .14)}% 95% / .08)`);
      style.setProperty('--star-color', hsl(Math.max(16, toneSaturation * .25), 90));
      style.setProperty('--star-glow', `hsl(${h} ${Math.round(Math.max(16, toneSaturation * .3))}% 88% / .72)`);
      style.setProperty('--shadow', `0 12px 32px hsl(${h} 14% 4% / .38)`);
      document.documentElement.dataset.showcaseMode = 'dark';
      return;
    }
    style.colorScheme = 'light';
    style.setProperty('--pink-deep', hsl(Math.max(45, s * .76), Math.max(32, Math.min(52, l - 14))));
    style.setProperty('--petal', hsl(Math.max(58, s * .85), 88));
    style.setProperty('--paper', hsl(Math.max(24, s * .42), 99));
    style.setProperty('--ink', hsl(Math.min(20, s * .25), 22));
    style.setProperty('--muted', hsl(Math.min(20, s * .28), 46));
    style.setProperty('--line', hsl(Math.min(44, s * .55), 88));
    style.setProperty('--soft', hsl(Math.max(46, s * .72), 96));
    style.setProperty('--hero-start', hsl(Math.max(52, s * .78), 95));
    style.setProperty('--hero-end', hsl(Math.max(48, s * .74), 92));
    style.setProperty('--cover-start', hsl(Math.max(44, s * .68), 88));
    style.setProperty('--dialog-cover', hsl(Math.max(36, s * .56), 93));
    style.setProperty('--accent-muted', hsl(Math.max(34, s * .55), 52));
    style.setProperty('--page-end', '#FFFFFF');
    style.setProperty('--surface', '#FFFFFF');
    style.setProperty('--surface-glass', 'rgba(255,255,255,.88)');
    style.setProperty('--button-bg', accentBackground);
    style.setProperty('--button-text', accentLightness > 62 ? '#2D2227' : '#FFFFFF');
    style.setProperty('--gold', '#b57b50');
    style.setProperty('--gold-text', '#8c5a35');
    style.setProperty('--gold-line', 'rgba(181, 123, 80, .36)');
    style.setProperty('--orb', 'rgba(255,255,255,.92)');
    style.setProperty('--shadow', `0 10px 28px hsl(${h} 36% 36% / .1)`);
    document.documentElement.dataset.showcaseMode = 'light';
  }

  function prefersDark(themeColor) {
    let savedMode = '';
    try { savedMode = localStorage.getItem('showcase-color-mode') || ''; } catch (_) {}
    if (savedMode === 'dark' || savedMode === 'light') return savedMode === 'dark';
    return hexToHsl(themeColor).l < 32;
  }

  const root = document.documentElement;

  async function loadWenKai(text) {
    if (!root.classList.contains('showcase-wenkai') || !text.trim()) return true;
    if (!document.fonts?.load) return false;
    let timer;
    try {
      const timeout = new Promise(resolve => { timer = setTimeout(() => resolve(false), 4000); });
      const loaded = document.fonts.load('16px "LXGW WenKai"', text).then(faces => faces.length > 0);
      return await Promise.race([loaded, timeout]);
    } catch (_) {
      return false;
    } finally {
      clearTimeout(timer);
    }
  }

  function prepareFirstPaint() {
    if (!root.classList.contains('showcase-wenkai')) return;
    root.dataset.showcaseFontPending = '';
    const reveal = async () => {
      const searchHint = document.getElementById('search-input')?.placeholder || '';
      const text = document.body.textContent.replace(/\s+/g, ' ') + searchHint;
      if (!await loadWenKai(text)) root.classList.remove('showcase-wenkai');
      delete root.dataset.showcaseFontPending;
    };
    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', reveal, { once: true });
    } else {
      reveal();
    }
  }

  const initialColor = root.dataset.showcaseThemeColor;
  if (initialColor) applyThemeColor(initialColor, prefersDark(initialColor));
  prepareFirstPaint();
  window.showcaseTheme = { applyThemeColor, prefersDark, loadWenKai };
})();

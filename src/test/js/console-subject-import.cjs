// Run with: node src/test/js/console-subject-import.cjs
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { join } = require('node:path');
const { runInNewContext } = require('node:vm');

async function checkSubjectImport() {
  const source = readFileSync(join(__dirname, '../../main/resources/console/main.js'), 'utf8')
    .replace('  const CORE_TEMPLATE_FIELDS = [',
      '  window.subjectTools = { parseSubjectSource, fetchSubjectDetails, fillMissingSubjectFields, findBilibiliWatchLink };\n  const CORE_TEMPLATE_FIELDS = [');
  const window = { Vue: { markRaw: (value) => value }, HaloUiShared: { definePlugin: (plugin) => plugin } };
  const fetched = [];
  runInNewContext(source, {
    window, document: { querySelector: () => ({}) }, URL, AbortSignal, console,
    fetch: async (url) => {
      fetched.push(url);
      return url.includes('api.bgm.tv') ? Response.json({
        name_cn: '番剧', images: { large: 'https://lain.bgm.tv/cover.png' },
        summary: '番剧简介', rating: { score: 7.8 }, tags: [{ name: '治愈' }],
      }) : Response.json({
        title: '电影', poster_path: '/poster.jpg', overview: '电影简介',
        vote_average: 8.1, genres: [{ name: '剧情' }],
      });
    },
  });

  const { parseSubjectSource, fetchSubjectDetails, fillMissingSubjectFields, findBilibiliWatchLink } = window.subjectTools;
  const bangumi = parseSubjectSource('https://bangumi.tv/subject/364450');
  const tmdb = parseSubjectSource('https://www.themoviedb.org/tv/12345-title?language=zh-CN');
  assert.equal(bangumi.id, '364450');
  assert.equal(parseSubjectSource('364450').provider, 'bgm');
  assert.equal(tmdb.type, 'tv');
  assert.equal(parseSubjectSource('https://unrelated.example/movie/12345'), null);

  for (const subject of [bangumi, tmdb]) {
    const fields = new Map([
      ['title', { value: '我写的标题' }],
      ['score', { value: '9.6' }],
      ['impression', { value: '我写的短评' }],
      ['cover', { value: '' }],
      ['description', { value: '' }],
      ['tags', { value: '' }],
      ['externalUrl', { value: '' }],
    ]);
    const form = { elements: { namedItem: (name) => fields.get(name) } };
    const details = await fetchSubjectDetails(subject, 'mock-key');
    assert.equal(fillMissingSubjectFields(form, details), 4);
    assert.equal(fillMissingSubjectFields(form, details), 0);
    assert.equal(fields.get('score').value, '9.6');
    assert.equal(fields.get('impression').value, '我写的短评');
    assert.equal(fields.get('title').value, '我写的标题');
    assert.match(fields.get('cover').value, /https:\/\//);
  }

  assert.equal(findBilibiliWatchLink('【番剧】https://b23.tv/demo 请查收'), 'https://b23.tv/demo');
  assert.equal(findBilibiliWatchLink('【番剧】https://www.bilibili.com/bangumi/play/ep1?p=2。'), 'https://www.bilibili.com/bangumi/play/ep1?p=2');
  assert.equal(findBilibiliWatchLink('https://bilibili.com.example/video/BV1'), '');
  assert.equal(fetched.length, 2);
  assert.ok(fetched[0].startsWith('https://api.bgm.tv/v0/subjects/'));
  assert.ok(fetched[1].startsWith('https://api.themoviedb.org/3/tv/12345?'));

  console.log('Showcase subject import and Bilibili link checks passed.');
}

checkSubjectImport().catch((error) => { console.error(error); process.exitCode = 1; });

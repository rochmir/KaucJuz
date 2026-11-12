'use strict';
// Test renderera Markdown (public/js/md.js). Uruchomienie: node test/md.test.js
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const assert = require('assert');

const kod = fs.readFileSync(path.join(__dirname, '..', 'public', 'js', 'md.js'), 'utf8');
const ctx = {};
vm.createContext(ctx);
vm.runInContext(kod, ctx);
const r = (s) => ctx.KaucMd.render(s);

let ok = 0;
function test(nazwa, fn) { fn(); ok++; console.log('ok  ' + nazwa); }

test('nagłówki', () => {
  assert.strictEqual(r('# A'), '<h1>A</h1>');
  assert.strictEqual(r('## B'), '<h2>B</h2>');
  assert.strictEqual(r('### C'), '<h3>C</h3>');
});
test('akapity i wyróżnienia', () => {
  assert.strictEqual(r('Ala **ma** *kota*'), '<p>Ala <strong>ma</strong> <em>kota</em></p>');
  assert.strictEqual(r('a\n\nb'), '<p>a</p>\n<p>b</p>');
});
test('kod w linii nie jest przetwarzany', () => {
  assert.strictEqual(r('`**x**`'), '<p><code>**x**</code></p>');
});
test('listy', () => {
  assert.strictEqual(r('- a\n- b'), '<ul><li>a</li><li>b</li></ul>');
  assert.strictEqual(r('1. a\n2. b'), '<ol><li>a</li><li>b</li></ol>');
});
test('cytat i linia', () => {
  assert.strictEqual(r('> uwaga'), '<blockquote><p>uwaga</p></blockquote>');
  assert.strictEqual(r('---'), '<hr>');
});
test('linki http/https/mailto', () => {
  assert.ok(r('[x](https://kaucjuz.pl)').includes('<a href="https://kaucjuz.pl"'));
  assert.ok(r('[m](mailto:a@b.pl)').includes('<a href="mailto:a@b.pl">'));
});
test('niebezpieczne linki odrzucone', () => {
  assert.ok(!/<a /.test(r('[x](javascript:alert(1))')));
  assert.ok(!/<a /.test(r('[x](data:text/html;base64,AAAA)')));
  assert.ok(!/<a /.test(r('[x](JaVaScRiPt:alert(1))')));
});
test('HTML jest zawsze zamieniany na tekst', () => {
  const w = r('<script>alert(1)</script> <img src=x onerror=alert(1)>');
  assert.ok(!w.includes('<script'));
  assert.ok(!w.includes('<img'));
  assert.ok(w.includes('&lt;script&gt;'));
});
test('ucieczka w atrybucie linku', () => {
  const w = r('[x](https://a.pl/"onmouseover="alert(1))');
  assert.ok(!/ onmouseover=/.test(w.replace(/&quot;/g, '')) || w.includes('&quot;'));
  assert.ok(!w.includes('"onmouseover'));
});
test('HTML w cytacie i bloku kodu', () => {
  assert.ok(!r('> <b>x</b>').includes('<b>'));
  assert.ok(!r('```\n<b>x</b>\n```').includes('<b>'));
});
test('znaki NUL z wejścia nie psują wyniku', () => {
  assert.ok(!r('a\u00000\u0000b').includes('\u0000'));
});
test('puste wejście', () => {
  assert.strictEqual(r(''), '');
  assert.strictEqual(r(null), '');
});

console.log('\nWszystkie testy md.js przeszły: ' + ok);

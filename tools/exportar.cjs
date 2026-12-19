'use strict';

// Exporta únicamente la muestra incluida en el proyecto. No se conecta a Spring ni a MySQL.
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const raiz = path.resolve(__dirname, '..');
const recursos = path.join(raiz, 'src', 'main', 'resources');
const destino = path.join(raiz, 'dist');
const leer = nombre => fs.readFileSync(path.join(recursos, nombre), 'utf8');
const estudios = JSON.parse(leer('data/estudios.json'));
const disciplinas = [...new Set(estudios.map(e => e.disciplina))];
const escapar = dato => String(dato).replaceAll('&', '&amp;').replaceAll('<', '&lt;')
  .replaceAll('>', '&gt;').replaceAll('"', '&quot;').replaceAll("'", '&#39;');

assert.ok(estudios.length && estudios.every(e => Number.isSafeInteger(e.id) && e.id > 0 &&
  e.name && e.disciplina && typeof e.description === 'string'), 'Muestra no válida');
assert.equal(new Set(estudios.map(e => e.id)).size, estudios.length, 'Identificadores repetidos');

function repetir(plantilla, bloque, registros) {
  const inicio = '<!-- inicio:' + bloque + ' -->';
  const fin = '<!-- fin:' + bloque + ' -->';
  const a = plantilla.indexOf(inicio);
  const b = plantilla.indexOf(fin);
  assert.ok(a >= 0 && b > a, 'Falta el bloque ' + bloque);
  const fragmento = plantilla.slice(a + inicio.length, b).trimEnd();
  return plantilla.slice(0, a).trimEnd() +
    registros.map(fila => fragmento.replace(/{{(\w+)}}/g, (_, clave) => {
      assert.ok(Object.hasOwn(fila, clave), 'Falta el dato ' + clave);
      return escapar(fila[clave]);
    })).join('') + plantilla.slice(b + fin.length);
}

let html = leer('templates/index.html')
  .replace(/<!-- inicio:privado -->[^]*?<!-- fin:privado -->/g, '')
  .replace('xmlns:th="http://www.thymeleaf.org"', 'data-estatico="8"')
  .replace(/\s+th:[\w-]+="[^"]*"/g, '')
  .replaceAll('href="./"', 'href="./index.html"')
  .replace('action="./"', 'action="./index.html"')
  .replace('<p class="vacio"', '<p hidden class="vacio"')
  .replace('<nav class="paginas"', '<nav hidden class="paginas"')
  .replace('<a id="limpiar"', '<a hidden id="limpiar"')
  .replace('<span id="desde">0', '<span id="desde">1')
  .replace('<span id="hasta">0', '<span id="hasta">' + estudios.length)
  .replace('<span id="total">0', '<span id="total">' + estudios.length);

html = repetir(html, 'opciones', disciplinas.map(disciplina => ({ disciplina })));
html = repetir(html, 'estudios', estudios.map(e => ({
  numero: (e.id - 1) % 40 + 1,
  orden: String(e.id).padStart(2, '0'),
  nombre: e.name,
  descripcion: e.description,
  disciplina: e.disciplina
})));
assert.doesNotMatch(html, /\bth:|\$\{|{{\w+}}|\/logout/);
assert.equal((html.match(/<details>/g) ?? []).length, estudios.length);

fs.mkdirSync(destino, { recursive: true });
for (const nombre of ['indice.js', 'indice.css', 'favicon.svg', 'arte']) {
  fs.cpSync(path.join(recursos, 'static', nombre), path.join(destino, nombre), { recursive: true });
}
for (const [, ruta] of html.matchAll(/(?:src|href)="\.\/([^"]+)"/g)) {
  if (ruta !== 'index.html') assert.ok(fs.existsSync(path.join(destino, ruta)), 'Falta ' + ruta);
}
fs.writeFileSync(path.join(destino, 'index.html'), html);
console.log(estudios.length + ' estudios y ' + disciplinas.length + ' disciplinas en ' + destino);

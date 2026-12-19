'use strict';

// En Spring el formulario y los enlaces funcionan también sin JavaScript.
// Para la copia estática, la lista completa ya está en el documento.
(() => {
  const porId = id => document.getElementById(id);
  const lista = porId('lista');
  const dialogo = porId('ficha');
  if (typeof dialogo.showModal === 'function') {
    lista.addEventListener('click', evento => {
      const resumen = evento.target.closest('summary');
      if (!resumen) return;
      evento.preventDefault();
      const cartel = resumen.querySelector('img');
      porId('obra').hidden = !cartel;
      if (cartel) porId('obra').src = cartel.src;
      const tipo = resumen.querySelector('.disciplina')?.textContent || 'Ficha';
      porId('tipo').textContent = resumen.querySelector('.orden').textContent + ' · ' + tipo;
      porId('nombre-ficha').textContent = resumen.querySelector('.nombre').textContent;
      porId('descripcion-ficha').textContent = resumen.nextElementSibling.textContent;
      dialogo.showModal();
    });
    dialogo.querySelector('.cerrar').addEventListener('click', () => dialogo.close());
    dialogo.addEventListener('click', evento => {
      if (evento.target === dialogo) dialogo.close();
    });
  }

  const porPagina = Number(document.documentElement.dataset.estatico);
  if (!porPagina) {
    if (new URLSearchParams(location.search).has('page')) porId('resultados').scrollIntoView();
    return;
  }

  const formulario = porId('busqueda');
  const texto = formulario.elements.q;
  const filtro = formulario.elements.disciplina;
  const limpiar = porId('limpiar');
  const paginador = document.querySelector('.paginas');
  const normalizar = valor => valor.trim().toLowerCase().normalize('NFD').replace(/\p{M}/gu, '');
  const estudios = Array.from(lista.children, elemento => ({
    elemento,
    nombre: normalizar(elemento.querySelector('.nombre').textContent),
    descripcion: normalizar(elemento.querySelector('.descripcion').textContent),
    disciplina: elemento.querySelector('.disciplina').textContent
  }));

  function direccion(page) {
    const params = new URLSearchParams({ page });
    if (texto.value.trim()) params.set('q', texto.value.trim());
    if (filtro.value) params.set('disciplina', filtro.value);
    return '#' + params;
  }

  function mostrar(pagina) {
    const buscar = normalizar(texto.value);
    const resultados = estudios.filter(e =>
      (!filtro.value || e.disciplina === filtro.value) &&
      (e.nombre.includes(buscar) || e.descripcion.includes(buscar))
    );
    const total = resultados.length;
    const paginas = Math.ceil(total / porPagina);
    const valida = Number.isInteger(pagina) && pagina > 0 && pagina <= 2147483647;
    const actual = valida && paginas ? Math.min(pagina, paginas) : 1;
    const inicio = (actual - 1) * porPagina;
    const fin = Math.min(total, inicio + porPagina);
    const visibles = new Set(resultados.slice(inicio, fin));
    for (const estudio of estudios) estudio.elemento.hidden = !visibles.has(estudio);
    porId('desde').textContent = total ? inicio + 1 : 0;
    porId('hasta').textContent = fin;
    porId('total').textContent = total;
    porId('rango').hidden = total <= 1;
    porId('unidad').textContent = total === 1 ? 'estudio' : 'estudios';
    porId('vacio').hidden = total > 0;
    limpiar.hidden = !buscar && !filtro.value;
    paginador.hidden = paginas <= 1;
    porId('anterior').hidden = actual <= 1;
    porId('anterior').href = direccion(Math.max(1, actual - 1));
    porId('siguiente').hidden = actual >= paginas;
    porId('siguiente').href = direccion(actual + 1);

    const primero = Math.max(1, Math.min(actual - 2, paginas - 4));
    const enlaces = [];
    for (let n = primero; n <= Math.min(primero + 4, paginas); n++) {
      const enlace = document.createElement('a');
      enlace.textContent = n;
      enlace.href = direccion(n);
      if (n === actual) enlace.setAttribute('aria-current', 'page');
      enlaces.push(enlace);
    }
    porId('numeros').replaceChildren(...enlaces);
  }

  function leerDireccion() {
    const params = new URLSearchParams(location.hash.slice(1));
    texto.value = (params.get('q') || '').trim().slice(0, 100);
    filtro.value = params.get('disciplina') || '';
    if (filtro.selectedIndex === -1) filtro.value = '';
    const numero = params.get('page');
    mostrar(/^\d+$/.test(numero) ? Number(numero) : 1);
  }

  function buscar() {
    mostrar(1);
    // Solo cambia el fragmento. En file:// no hay ruta de servidor.
    try {
      history.replaceState(null, '', direccion(1));
    } catch {
      location.hash = direccion(1);
    }
  }

  texto.addEventListener('input', buscar);
  filtro.addEventListener('change', buscar);
  formulario.addEventListener('submit', evento => {
    evento.preventDefault();
    buscar();
    porId('resultados').focus();
  });
  limpiar.addEventListener('click', evento => {
    evento.preventDefault();
    formulario.reset();
    buscar();
    texto.focus();
  });
  window.addEventListener('hashchange', () => {
    if (location.hash === '#busqueda') return;
    leerDireccion();
    porId('resultados').focus();
    porId('resultados').scrollIntoView();
  });
  leerDireccion();
})();

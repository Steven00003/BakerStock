/*
 * BakerStock — interacciones de la capa visual.
 * Sin dependencias: tema, menú, reveal, contadores, búsqueda y validación.
 */
(function () {
	'use strict';

	var raiz = document.documentElement;
	var CLAVE_TEMA = 'bakerstock-tema';
	var movimientoReducido = window.matchMedia('(prefers-reduced-motion: reduce)');

	raiz.classList.add('js');

	/* ---------------------------------------------------------
	 * Tema claro / horno
	 * --------------------------------------------------------- */
	function temaEsHorno() {
		return raiz.getAttribute('data-tema') === 'horno';
	}

	function actualizarBotonesTema() {
		var horno = temaEsHorno();
		document.querySelectorAll('[data-tema-toggle]').forEach(function (boton) {
			boton.setAttribute('aria-pressed', String(horno));
			boton.setAttribute('aria-label', horno ? 'Activar modo claro' : 'Activar modo oscuro');
			boton.setAttribute('title', horno ? 'Modo claro' : 'Modo oscuro');
		});
	}

	function aplicarTema(horno, guardar) {
		if (horno) {
			raiz.setAttribute('data-tema', 'horno');
		} else {
			raiz.removeAttribute('data-tema');
		}
		if (guardar) {
			try {
				localStorage.setItem(CLAVE_TEMA, horno ? 'horno' : 'claro');
			} catch (e) {
				/* Sin almacenamiento: el tema dura lo que dure la página. */
			}
		}
		actualizarBotonesTema();
	}

	document.querySelectorAll('[data-tema-toggle]').forEach(function (boton) {
		boton.addEventListener('click', function () {
			aplicarTema(!temaEsHorno(), true);
		});
	});
	actualizarBotonesTema();

	/* ---------------------------------------------------------
	 * Menú móvil
	 * --------------------------------------------------------- */
	document.querySelectorAll('[data-menu-toggle]').forEach(function (boton) {
		var barra = boton.closest('[data-menu]');
		var panelId = boton.getAttribute('aria-controls');
		var panel = panelId ? document.getElementById(panelId) : null;

		if (!barra || !panel) {
			return;
		}

		function cerrar() {
			barra.removeAttribute('data-menu-abierto');
			boton.setAttribute('aria-expanded', 'false');
		}

		function abrir() {
			barra.setAttribute('data-menu-abierto', 'true');
			boton.setAttribute('aria-expanded', 'true');
		}

		boton.addEventListener('click', function () {
			if (barra.hasAttribute('data-menu-abierto')) {
				cerrar();
			} else {
				abrir();
			}
		});

		panel.querySelectorAll('a, button').forEach(function (elemento) {
			elemento.addEventListener('click', function () {
				if (window.innerWidth <= 991) {
					cerrar();
				}
			});
		});

		document.addEventListener('keydown', function (evento) {
			if (evento.key === 'Escape' && barra.hasAttribute('data-menu-abierto')) {
				cerrar();
				boton.focus();
			}
		});

		window.addEventListener('resize', function () {
			if (window.innerWidth > 991) {
				cerrar();
			}
		});
	});

	/* ---------------------------------------------------------
	 * Enlace activo en la barra
	 * --------------------------------------------------------- */
	var rutaActual = window.location.pathname.replace(/\/+$/, '') || '/';
	document.querySelectorAll('[data-ruta]').forEach(function (enlace) {
		var destino = enlace.getAttribute('data-ruta');
		var activo = destino === '/'
			? rutaActual === '/'
			: (rutaActual === destino || rutaActual.indexOf(destino + '/') === 0);
		if (activo) {
			enlace.classList.add('activo');
			enlace.setAttribute('aria-current', 'page');
		}
	});

	/* ---------------------------------------------------------
	 * Aparición al hacer scroll
	 * --------------------------------------------------------- */
	var revelables = Array.prototype.slice.call(document.querySelectorAll('.revelar'));
	if (!('IntersectionObserver' in window) || movimientoReducido.matches) {
		revelables.forEach(function (elemento) {
			elemento.classList.add('visible');
		});
	} else {
		var observadorReveal = new IntersectionObserver(function (entradas) {
			entradas.forEach(function (entrada) {
				if (entrada.isIntersecting) {
					entrada.target.classList.add('visible');
					observadorReveal.unobserve(entrada.target);
				}
			});
		}, { threshold: 0.12, rootMargin: '0px 0px -40px 0px' });

		revelables.forEach(function (elemento, indice) {
			elemento.style.setProperty('--retraso', (Math.min(indice % 6, 5) * 65) + 'ms');
			observadorReveal.observe(elemento);
		});
	}

	/* ---------------------------------------------------------
	 * Contadores animados
	 * --------------------------------------------------------- */
	function animarContador(elemento) {
		var objetivo = parseFloat(elemento.getAttribute('data-contador')) || 0;
		var prefijo = elemento.getAttribute('data-prefijo') || '';
		var sufijo = elemento.getAttribute('data-sufijo') || '';

		if (movimientoReducido.matches || objetivo === 0) {
			elemento.textContent = prefijo + objetivo + sufijo;
			return;
		}

		var duracion = 1500;
		var inicio = null;

		function paso(ahora) {
			if (inicio === null) {
				inicio = ahora;
			}
			var avance = Math.min((ahora - inicio) / duracion, 1);
			var suavizado = 1 - Math.pow(1 - avance, 3);
			elemento.textContent = prefijo + Math.round(objetivo * suavizado) + sufijo;
			if (avance < 1) {
				window.requestAnimationFrame(paso);
			}
		}

		elemento.textContent = prefijo + '0' + sufijo;
		window.requestAnimationFrame(paso);
	}

	var contadores = Array.prototype.slice.call(document.querySelectorAll('[data-contador]'));
	if (!('IntersectionObserver' in window) || movimientoReducido.matches) {
		contadores.forEach(animarContador);
	} else {
		var observadorContadores = new IntersectionObserver(function (entradas) {
			entradas.forEach(function (entrada) {
				if (entrada.isIntersecting) {
					animarContador(entrada.target);
					observadorContadores.unobserve(entrada.target);
				}
			});
		}, { threshold: 0.5 });
		contadores.forEach(function (contador) {
			observadorContadores.observe(contador);
		});
	}

	/* ---------------------------------------------------------
	 * Búsqueda en vivo sobre tablas
	 * --------------------------------------------------------- */
	function normalizar(texto) {
		return (texto || '')
			.toString()
			.toLowerCase()
			.normalize('NFD')
			.replace(/[\u0300-\u036f]/g, '');
	}

	document.querySelectorAll('[data-tabla-filtrable]').forEach(function (tabla) {
		var zona = tabla.closest('[data-zona-filtrable]') || document;
		var buscador = zona.querySelector('[data-buscador]');
		var filtroCategoria = zona.querySelector('[data-filtro-categoria]');
		var filas = Array.prototype.slice.call(tabla.querySelectorAll('[data-filtrable]'));
		var vacio = zona.querySelector('[data-sin-resultados]');
		var contador = zona.querySelector('[data-contador-resultados]');
		var panel = tabla.closest('[data-panel-tabla]') || tabla;

		function filtrar() {
			var consulta = normalizar(buscador ? buscador.value : '');
			var categoria = filtroCategoria ? filtroCategoria.value : '';
			var visibles = 0;

			filas.forEach(function (fila) {
				var texto = normalizar(fila.getAttribute('data-texto') || fila.textContent);
				var categoriaFila = fila.getAttribute('data-categoria') || '';
				var coincide = (!consulta || texto.indexOf(consulta) !== -1)
					&& (!categoria || categoriaFila === categoria);
				fila.hidden = !coincide;
				if (coincide) {
					visibles += 1;
				}
			});

			if (contador) {
				contador.textContent = visibles + ' de ' + filas.length;
			}
			if (vacio) {
				vacio.hidden = !(filas.length > 0 && visibles === 0);
			}
			if (panel) {
				panel.hidden = filas.length > 0 && visibles === 0;
			}
		}

		if (buscador) {
			buscador.addEventListener('input', filtrar);
		}
		if (filtroCategoria) {
			filtroCategoria.addEventListener('change', filtrar);
		}
		filtrar();
	});

	/* ---------------------------------------------------------
	 * Toasts: cierre manual y automático
	 * --------------------------------------------------------- */
	document.querySelectorAll('.toast-personalizado').forEach(function (toast) {
		var cerrar = function () {
			if (toast.classList.contains('saliendo')) {
				return;
			}
			toast.classList.add('saliendo');
			window.setTimeout(function () {
				toast.remove();
			}, 240);
		};

		var boton = toast.querySelector('[data-cerrar-toast]');
		if (boton) {
			boton.addEventListener('click', cerrar);
		}
		window.setTimeout(cerrar, 6500);
	});

	/* ---------------------------------------------------------
	 * Validación visible en línea
	 * --------------------------------------------------------- */
	function mensajeDeCampo(campo) {
		if (campo.validity.valueMissing) {
			return 'Este campo es obligatorio.';
		}
		if (campo.validity.patternMismatch) {
			return campo.getAttribute('data-mensaje-patron') || 'Revisa el formato de este campo.';
		}
		if (campo.validity.tooShort) {
			return campo.getAttribute('data-mensaje-corto')
				|| ('Escribe al menos ' + campo.minLength + ' caracteres.');
		}
		if (campo.validity.rangeUnderflow) {
			return campo.getAttribute('data-mensaje-min')
				|| ('El valor mínimo es ' + campo.min + '.');
		}
		if (campo.validity.typeMismatch) {
			return 'Escribe un valor válido.';
		}
		return campo.getAttribute('data-mensaje') || 'Revisa este campo.';
	}

	function validarCampo(campo, mostrar) {
		var contenedor = campo.closest('.campo');
		var salida = contenedor ? contenedor.querySelector('[data-mensaje-validacion]') : null;
		var valido = campo.checkValidity();

		if (!mostrar) {
			return valido;
		}

		if (valido) {
			campo.classList.remove('is-invalid');
			if (contenedor) {
				contenedor.classList.remove('intentado');
			}
			if (salida) {
				salida.classList.remove('visible');
			}
		} else {
			campo.classList.add('is-invalid');
			if (contenedor) {
				contenedor.classList.add('intentado');
			}
			if (salida) {
				salida.textContent = mensajeDeCampo(campo);
				salida.classList.add('visible');
			}
		}
		return valido;
	}

	document.querySelectorAll('form[data-validar]').forEach(function (formulario) {
		var campos = Array.prototype.slice.call(
			formulario.querySelectorAll('input:not([type="hidden"]), select, textarea')
		);

		campos.forEach(function (campo) {
			campo.addEventListener('input', function () {
				var contenedor = campo.closest('.campo');
				var yaIntentado = campo.classList.contains('is-invalid')
					|| (contenedor && contenedor.classList.contains('intentado'));
				validarCampo(campo, !!yaIntentado);
			});
			campo.addEventListener('blur', function () {
				if (campo.value !== '') {
					validarCampo(campo, true);
				}
			});
		});

		formulario.addEventListener('submit', function (evento) {
			var valido = true;
			campos.forEach(function (campo) {
				if (campo.offsetParent === null) {
					return;
				}
				if (!validarCampo(campo, true)) {
					valido = false;
				}
			});
			if (!valido) {
				evento.preventDefault();
				var primero = formulario.querySelector('.is-invalid');
				if (primero) {
					primero.focus();
				}
			}
		});
	});

	/* ---------------------------------------------------------
	 * Mostrar / ocultar contraseña
	 * --------------------------------------------------------- */
	document.querySelectorAll('[data-ver-contrasena]').forEach(function (boton) {
		var input = document.getElementById(boton.getAttribute('aria-controls'));
		if (!input) {
			return;
		}
		boton.addEventListener('click', function () {
			var mostrar = input.type === 'password';
			input.type = mostrar ? 'text' : 'password';
			boton.setAttribute('aria-pressed', String(mostrar));
			boton.setAttribute('aria-label', mostrar ? 'Ocultar contraseña' : 'Mostrar contraseña');
		});
	});

	/* ---------------------------------------------------------
	 * Barra lateral agrupada
	 * --------------------------------------------------------- */
	var CLAVE_MENU_COLAPSADO = 'bakerstock-menu-colapsado';
	var CLAVE_SECCIONES = 'bakerstock-secciones-abiertas';

	function leerStorage(clave) {
		try {
			return localStorage.getItem(clave);
		} catch (e) {
			return null;
		}
	}

	function guardarStorage(clave, valor) {
		try {
			localStorage.setItem(clave, valor);
		} catch (e) {
			/* Sin almacenamiento: la página sigue funcionando. */
		}
	}

	var cuerpo = document.body;
	var barraLateral = document.querySelector('[data-sidebar]');
	var botonColapsar = document.querySelector('[data-sidebar-toggle]');
	var botonMovil = document.querySelector('[data-sidebar-mobile-toggle]');
	var capa = document.querySelector('[data-sidebar-overlay]');
	var secciones = Array.prototype.slice.call(document.querySelectorAll('[data-seccion]'));

	function aplicarColapso(colapsado) {
		if (!cuerpo || !botonColapsar) {
			return;
		}
		cuerpo.classList.toggle('barra-lateral--colapsada', colapsado);
		botonColapsar.setAttribute('aria-expanded', String(!colapsado));
		botonColapsar.setAttribute('aria-label', colapsado ? 'Expandir menú' : 'Colapsar menú');
		guardarStorage(CLAVE_MENU_COLAPSADO, colapsado ? '1' : '0');
	}

	var colapsadoGuardado = leerStorage(CLAVE_MENU_COLAPSADO);
	if (colapsadoGuardado === '1') {
		aplicarColapso(true);
	}

	if (botonColapsar) {
		botonColapsar.addEventListener('click', function () {
			aplicarColapso(!cuerpo.classList.contains('barra-lateral--colapsada'));
		});
	}

	function abrirMovil() {
		cuerpo.classList.add('barra-lateral--movil-abierta');
		if (botonMovil) {
			botonMovil.setAttribute('aria-expanded', 'true');
		}
		if (capa) {
			capa.hidden = false;
		}
	}

	function cerrarMovil() {
		cuerpo.classList.remove('barra-lateral--movil-abierta');
		if (botonMovil) {
			botonMovil.setAttribute('aria-expanded', 'false');
		}
		if (capa) {
			capa.hidden = true;
		}
	}

	if (botonMovil) {
		botonMovil.addEventListener('click', function () {
			if (cuerpo.classList.contains('barra-lateral--movil-abierta')) {
				cerrarMovil();
			} else {
				abrirMovil();
			}
		});
	}
	if (capa) {
		capa.addEventListener('click', cerrarMovil);
	}
	document.addEventListener('keydown', function (evento) {
		if (evento.key === 'Escape' && cuerpo.classList.contains('barra-lateral--movil-abierta')) {
			cerrarMovil();
			if (botonMovil) {
				botonMovil.focus();
			}
		}
	});

	secciones.forEach(function (seccion) {
		var boton = seccion.querySelector('[data-seccion-toggle]');
		var lista = seccion.querySelector('.menu-seccion__lista');
		if (!boton || !lista) {
			return;
		}
		boton.addEventListener('click', function () {
			var abierta = seccion.classList.toggle('menu-seccion--abierta');
			boton.setAttribute('aria-expanded', String(abierta));
			lista.hidden = !abierta;

			var estado = {};
			try {
				estado = JSON.parse(leerStorage(CLAVE_SECCIONES) || '{}');
			} catch (e) {
				estado = {};
			}
			estado[seccion.getAttribute('data-seccion')] = abierta;
			guardarStorage(CLAVE_SECCIONES, JSON.stringify(estado));
		});
	});

	try {
		var estadoGuardado = JSON.parse(leerStorage(CLAVE_SECCIONES) || '{}');
		secciones.forEach(function (seccion) {
			var nombre = seccion.getAttribute('data-seccion');
			if (Object.prototype.hasOwnProperty.call(estadoGuardado, nombre)
					&& !seccion.classList.contains('menu-seccion--abierta')) {
				var boton = seccion.querySelector('[data-seccion-toggle]');
				var lista = seccion.querySelector('.menu-seccion__lista');
				if (estadoGuardado[nombre]) {
					seccion.classList.add('menu-seccion--abierta');
					if (boton) {
						boton.setAttribute('aria-expanded', 'true');
					}
					if (lista) {
						lista.hidden = false;
					}
				}
			}
		});
	} catch (e) {
		/* Sin almacenamiento o JSON inválido: se mantienen las secciones activas. */
	}

	var activo = document.querySelector('.menu-enlace--activo');
	var titulo = document.querySelector('[data-titulo-seccion]');
	if (activo && titulo) {
		var texto = activo.querySelector('span');
		if (texto) {
			titulo.textContent = texto.textContent;
		}
	}

	document.querySelectorAll('.menu-enlace').forEach(function (enlace) {
		enlace.addEventListener('click', function () {
			if (window.innerWidth <= 991) {
				cerrarMovil();
			}
		});
	});

	/* ---------------------------------------------------------
	 * Contadores de las tarjetas (data-valor / data-formato)
	 * --------------------------------------------------------- */
	(function animarValores() {
		var valores = Array.prototype.slice.call(document.querySelectorAll('[data-valor]'));
		if (valores.length === 0) {
			return;
		}

		var formatoEntero = new Intl.NumberFormat('es-CO', { maximumFractionDigits: 0 });
		var formatoMoneda = new Intl.NumberFormat('es-CO', {
			style: 'currency',
			currency: 'COP',
			maximumFractionDigits: 0
		});

		function formatear(valor, tipo) {
			return tipo === 'moneda' ? formatoMoneda.format(valor) : formatoEntero.format(valor);
		}

		function animar(elemento) {
			var objetivo = parseFloat(elemento.getAttribute('data-valor')) || 0;
			var tipo = elemento.getAttribute('data-formato') || 'entero';

			if (movimientoReducido.matches || objetivo === 0) {
				elemento.textContent = formatear(objetivo, tipo);
				return;
			}

			var duracion = 900;
			var inicio = null;
			elemento.textContent = formatear(0, tipo);

			function paso(ahora) {
				if (inicio === null) {
					inicio = ahora;
				}
				var avance = Math.min((ahora - inicio) / duracion, 1);
				var suavizado = 1 - Math.pow(1 - avance, 3);
				elemento.textContent = formatear(Math.round(objetivo * suavizado), tipo);
				if (avance < 1) {
					window.requestAnimationFrame(paso);
				}
			}
			window.requestAnimationFrame(paso);
		}

		if (!('IntersectionObserver' in window)) {
			valores.forEach(animar);
			return;
		}

		var observador = new IntersectionObserver(function (entradas) {
			entradas.forEach(function (entrada) {
				if (entrada.isIntersecting) {
					animar(entrada.target);
					observador.unobserve(entrada.target);
				}
			});
		}, { threshold: 0.4 });

		valores.forEach(function (valor) {
			observador.observe(valor);
		});
	})();

	/* ---------------------------------------------------------
	 * Paleta de búsqueda rápida
	 * --------------------------------------------------------- */
	(function configurarPaleta() {
		var paleta = document.querySelector('[data-busqueda-paleta]');
		if (!paleta) {
			return;
		}

		var campo = paleta.querySelector('[data-busqueda-input]');
		var lista = paleta.querySelector('[data-busqueda-resultados]');
		var estado = paleta.querySelector('[data-busqueda-estado]');
		var dialogo = paleta.querySelector('[role="dialog"]');
		var abridores = Array.prototype.slice.call(document.querySelectorAll('[data-busqueda-abrir]'));
		var cierres = Array.prototype.slice.call(paleta.querySelectorAll('[data-busqueda-cerrar]'));
		var buscaInsumos = paleta.getAttribute('data-busca-insumos') !== 'false'
			&& !paleta.querySelector('[data-busca-insumos="false"]');

		if (!campo || !lista || !estado || !dialogo || abridores.length === 0) {
			return;
		}

		var focoAnterior = null;
		var temporizador = null;
		var controlador = null;
		var activo = -1;

		function opcionesVisibles() {
			return Array.prototype.slice.call(lista.querySelectorAll('[data-busqueda-opcion]:not([hidden])'));
		}

		function enlacesVisibles() {
			return opcionesVisibles().map(function (opcion) {
				return opcion.querySelector('a');
			}).filter(function (enlace) {
				return !!enlace;
			});
		}

		function limpiarInsumos() {
			lista.querySelectorAll('[data-busqueda-insumo]').forEach(function (nodo) {
				nodo.remove();
			});
		}

		function filtrarPantallas() {
			var consulta = normalizar(campo.value.trim());
			var visibles = 0;
			lista.querySelectorAll('[data-busqueda-opcion]:not([data-busqueda-insumo])').forEach(function (opcion) {
				var coincide = !consulta || normalizar(opcion.textContent).indexOf(consulta) !== -1;
				opcion.hidden = !coincide;
				if (coincide) {
					visibles += 1;
				}
			});
			return visibles;
		}

		function actualizarEstado(total, consulta) {
			if (consulta.length < 2) {
				estado.textContent = 'Escribe al menos 2 caracteres para buscar insumos.';
			} else if (total === 0) {
				estado.textContent = 'Sin resultados para «' + consulta + '»';
			} else {
				estado.textContent = total === 1 ? '1 resultado' : total + ' resultados';
			}
		}

		function crearResultado(resultado) {
			if (!resultado || typeof resultado.nombre !== 'string'
					|| typeof resultado.ruta !== 'string' || resultado.ruta.charAt(0) !== '/') {
				return;
			}

			var item = document.createElement('li');
			item.setAttribute('data-busqueda-opcion', '');
			item.setAttribute('data-busqueda-insumo', '');

			var enlace = document.createElement('a');
			enlace.href = resultado.ruta;

			var icono = document.createElement('i');
			icono.className = 'bi bi-basket2';
			icono.setAttribute('aria-hidden', 'true');

			var texto = document.createElement('span');
			texto.textContent = resultado.nombre;

			enlace.appendChild(icono);
			enlace.appendChild(texto);
			item.appendChild(enlace);
			lista.appendChild(item);
		}

		function buscarInsumos(consulta, miControlador) {
			fetch('/buscar?q=' + encodeURIComponent(consulta), {
				signal: miControlador.signal,
				headers: { Accept: 'application/json' },
				credentials: 'same-origin'
			}).then(function (respuesta) {
				if (!respuesta.ok) {
					throw new Error('busqueda');
				}
				return respuesta.json();
			}).then(function (datos) {
				if (controlador !== miControlador || !Array.isArray(datos)) {
					return;
				}
				datos.slice(0, 8).forEach(crearResultado);
				actualizarEstado(opcionesVisibles().length, consulta);
			}).catch(function (error) {
				if (error && error.name === 'AbortError') {
					return;
				}
				if (controlador === miControlador) {
					actualizarEstado(opcionesVisibles().length, consulta);
				}
			});
		}

		function reconstruir() {
			var consulta = campo.value.trim();
			limpiarInsumos();
			var totalPantallas = filtrarPantallas();
			activo = -1;

			if (consulta.length < 2) {
				actualizarEstado(totalPantallas, consulta);
				return;
			}
			if (!buscaInsumos || !window.fetch || !window.AbortController) {
				actualizarEstado(totalPantallas, consulta);
				return;
			}

			actualizarEstado(totalPantallas, consulta);
			window.clearTimeout(temporizador);
			if (controlador) {
				controlador.abort();
			}
			controlador = new AbortController();
			var miControlador = controlador;
			temporizador = window.setTimeout(function () {
				buscarInsumos(consulta, miControlador);
			}, 200);
		}

		function marcarActivo(indice) {
			var enlaces = enlacesVisibles();
			enlaces.forEach(function (enlace) {
				enlace.classList.remove('paleta-busqueda__enlace--activo');
				enlace.removeAttribute('aria-selected');
			});
			if (enlaces.length === 0) {
				activo = -1;
				return;
			}
			activo = (indice + enlaces.length) % enlaces.length;
			enlaces[activo].classList.add('paleta-busqueda__enlace--activo');
			enlaces[activo].setAttribute('aria-selected', 'true');
			if (typeof enlaces[activo].scrollIntoView === 'function') {
				enlaces[activo].scrollIntoView({ block: 'nearest' });
			}
		}

		function abrir(origen) {
			focoAnterior = origen || document.activeElement;
			paleta.hidden = false;
			paleta.setAttribute('data-abierta', 'true');
			document.body.classList.add('paleta-busqueda-abierta');
			abridores.forEach(function (boton) {
				boton.setAttribute('aria-expanded', 'true');
			});
			campo.value = '';
			reconstruir();
			window.requestAnimationFrame(function () {
				campo.focus();
			});
		}

		function cerrar() {
			if (paleta.hidden) {
				return;
			}
			paleta.hidden = true;
			paleta.removeAttribute('data-abierta');
			document.body.classList.remove('paleta-busqueda-abierta');
			window.clearTimeout(temporizador);
			if (controlador) {
				controlador.abort();
				controlador = null;
			}
			abridores.forEach(function (boton) {
				boton.setAttribute('aria-expanded', 'false');
			});
			activo = -1;
			if (focoAnterior && typeof focoAnterior.focus === 'function') {
				focoAnterior.focus();
			}
		}

		abridores.forEach(function (boton) {
			boton.setAttribute('aria-expanded', 'false');
			boton.addEventListener('click', function () {
				abrir(boton);
			});
		});

		cierres.forEach(function (elemento) {
			elemento.addEventListener('click', cerrar);
		});

		campo.addEventListener('input', reconstruir);

		document.addEventListener('keydown', function (evento) {
			var elemento = document.activeElement;
			var enCampo = elemento && (/^(INPUT|TEXTAREA|SELECT)$/.test(elemento.tagName)
				|| elemento.isContentEditable);

			if ((evento.ctrlKey || evento.metaKey) && evento.key.toLowerCase() === 'k') {
				evento.preventDefault();
				if (paleta.hidden) {
					abrir(abridores[0]);
				}
				return;
			}

			if (evento.key === '/' && !enCampo && paleta.hidden) {
				evento.preventDefault();
				abrir(abridores[0]);
				return;
			}

			if (paleta.hidden) {
				return;
			}

			if (evento.key === 'Escape') {
				evento.preventDefault();
				cerrar();
				return;
			}

			if (evento.key === 'ArrowDown' || evento.key === 'ArrowUp') {
				evento.preventDefault();
				marcarActivo(activo + (evento.key === 'ArrowDown' ? 1 : -1));
				return;
			}

			if (evento.key === 'Enter') {
				var enlaces = enlacesVisibles();
				var destino = enlaces[activo >= 0 ? activo : 0];
				if (destino) {
					evento.preventDefault();
					window.location.href = destino.href;
				}
				return;
			}

			if (evento.key === 'Tab') {
				var enfocables = Array.prototype.slice.call(dialogo.querySelectorAll('input, button, a'))
					.filter(function (nodo) {
						return nodo.offsetParent !== null;
					});
				if (enfocables.length === 0) {
					return;
				}
				var primero = enfocables[0];
				var ultimo = enfocables[enfocables.length - 1];
				if (evento.shiftKey && document.activeElement === primero) {
					evento.preventDefault();
					ultimo.focus();
				} else if (!evento.shiftKey && document.activeElement === ultimo) {
					evento.preventDefault();
					primero.focus();
				}
			}
		});
	})();

	/* ---------------------------------------------------------
	 * Ticket de venta: abrir e imprimir
	 * --------------------------------------------------------- */
	document.querySelectorAll('[data-imprimir-ticket]').forEach(function (enlace) {
		enlace.addEventListener('click', function (evento) {
			evento.preventDefault();
			var ventana = window.open(enlace.href, '_blank', 'noopener');
			if (!ventana) {
				window.location.href = enlace.href;
			}
		});
	});

	if (document.body && document.body.hasAttribute('data-ticket-imprimir')) {
		window.addEventListener('load', function () {
			window.print();
		});
	}
})();

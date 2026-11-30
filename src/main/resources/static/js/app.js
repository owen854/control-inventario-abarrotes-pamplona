/* Comportamiento común: avisos emergentes y diálogo de confirmación de acciones. */
(function () {
	'use strict';

	document.querySelectorAll('.toast').forEach(function (aviso) {
		bootstrap.Toast.getOrCreateInstance(aviso, { delay: 5000 }).show();
	});

	// Filtros que se aplican apenas cambian (por ejemplo, la categoría en Productos).
	document.querySelectorAll('[data-enviar-al-cambiar]').forEach(function (campo) {
		campo.addEventListener('change', function () {
			campo.form.requestSubmit();
		});
	});

	// Venta: botones − y + de la cantidad (paso 1 en unidades, 0,5 a granel); actualiza la vista previa FEFO.
	document.querySelectorAll('[data-paso]').forEach(function (boton) {
		boton.addEventListener('click', function () {
			var campo = boton.parentElement.querySelector('input[name="cantidad"]');
			var actual = parseFloat(String(campo.value).replace(',', '.')) || 0;
			var nuevo = Math.max(0, Math.round((actual + parseFloat(boton.dataset.paso)) * 100) / 100);
			campo.value = String(nuevo).replace('.', ',');
			campo.form.requestSubmit();
		});
	});

	// Baja: al cambiar de producto se recargan sus lotes; el lote y el motivo elegidos se resaltan.
	var productoBaja = document.querySelector('[data-recargar-baja]');
	if (productoBaja) {
		productoBaja.addEventListener('change', function () {
			window.location.href = productoBaja.dataset.recargarBaja
				+ (productoBaja.value ? '?producto=' + encodeURIComponent(productoBaja.value) : '');
		});
		var resaltar = function (selector) {
			document.querySelectorAll(selector).forEach(function (radio) {
				radio.closest('.opcion').classList.toggle('activa', radio.checked);
			});
		};
		var actualizarBaja = function () {
			resaltar('[data-lote-baja]');
			resaltar('[data-motivo-baja]');
			var lote = document.querySelector('[data-lote-baja]:checked');
			var maximo = document.getElementById('maximoBaja');
			if (maximo) {
				maximo.textContent = lote ? '(máx. ' + lote.closest('.opcion').querySelector('[data-maximo]').textContent + ')' : '';
			}
			var motivo = document.querySelector('[data-motivo-baja]:checked');
			var otro = motivo && motivo.value === 'OTRO';
			var obligatoria = document.getElementById('observacionObligatoria');
			if (obligatoria) {
				obligatoria.hidden = !otro;
				document.getElementById('ayudaObservacion').hidden = otro;
			}
		};
		document.querySelectorAll('[data-lote-baja], [data-motivo-baja]').forEach(function (radio) {
			radio.addEventListener('change', actualizarBaja);
		});
		actualizarBaja();
	}

	// Ajuste: al cambiar de producto se recargan sus lotes; muestra la diferencia entre lo contado y el sistema.
	var productoAjuste = document.querySelector('[data-recargar-ajuste]');
	if (productoAjuste) {
		productoAjuste.addEventListener('change', function () {
			window.location.href = productoAjuste.dataset.recargarAjuste
				+ (productoAjuste.value ? '?producto=' + encodeURIComponent(productoAjuste.value) : '');
		});
		var contada = document.getElementById('cantidadContada');
		var actualizarAjuste = function () {
			document.querySelectorAll('[data-lote-ajuste]').forEach(function (radio) {
				radio.closest('.opcion').classList.toggle('activa', radio.checked);
			});
			var lote = document.querySelector('[data-lote-ajuste]:checked');
			var diferencia = document.getElementById('diferenciaAjuste');
			if (!lote || !contada) {
				return;
			}
			document.getElementById('cantidadSistema').value = lote.dataset.sistema;
			var texto = String(contada.value).trim().replace(',', '.');
			var valor = Number(texto);
			if (texto === '' || isNaN(valor) || valor < 0) {
				diferencia.textContent = 'En el sistema: ' + lote.dataset.sistemaTexto + '. Escribe cuántas hay físicamente.';
				return;
			}
			var cambio = Math.round((valor - Number(lote.dataset.sistema)) * 100) / 100;
			var cantidad = String(Math.abs(cambio)).replace('.', ',') + ' ' + contada.dataset.unidad;
			diferencia.textContent = cambio === 0 ? 'Igual al sistema (' + lote.dataset.sistemaTexto + '): no hay nada que ajustar.'
				: (cambio > 0 ? 'Se registrará un ajuste positivo de +' : 'Se registrará un ajuste negativo de −') + cantidad
					+ ' (en el sistema: ' + lote.dataset.sistemaTexto + ').';
		};
		document.querySelectorAll('[data-lote-ajuste]').forEach(function (radio) {
			radio.addEventListener('change', actualizarAjuste);
		});
		if (contada) {
			contada.addEventListener('input', actualizarAjuste);
		}
		actualizarAjuste();
	}

	// Registrar entrada: unidad de la cantidad, fecha obligatoria si es perecedero y proveedor habitual.
	var productoEntrada = document.querySelector('[data-entrada-producto]');
	if (productoEntrada) {
		var actualizarEntrada = function (alCambiar) {
			var opcion = productoEntrada.selectedOptions[0];
			var elegido = opcion && opcion.value;
			var perecedero = elegido && opcion.dataset.perecedero === 'true';
			document.getElementById('unidadCantidad').textContent = elegido ? ' (' + opcion.dataset.unidad + ')' : '';
			document.getElementById('venceObligatoria').hidden = !perecedero;
			document.getElementById('ayudaVence').textContent = !elegido ? 'Obligatoria si el producto es perecedero.'
				: perecedero ? 'Obligatoria: el producto es perecedero.' : 'Opcional: el producto no es perecedero.';
			var proveedor = document.getElementById('proveedorId');
			if (alCambiar && elegido && opcion.dataset.proveedor && !proveedor.value) {
				proveedor.value = opcion.dataset.proveedor;
			}
		};
		productoEntrada.addEventListener('change', function () { actualizarEntrada(true); });
		actualizarEntrada(false);
	}

	// Un formulario con data-confirmar-texto pide confirmación antes de enviarse.
	var dialogo = document.getElementById('modalConfirmacion');
	if (!dialogo) {
		return;
	}
	var modal = bootstrap.Modal.getOrCreateInstance(dialogo);
	var botonAceptar = dialogo.querySelector('[data-confirmar-aceptar]');
	var formularioPendiente = null;

	document.addEventListener('submit', function (evento) {
		var formulario = evento.target;
		if (!formulario.dataset.confirmarTexto || formulario.dataset.confirmado === 'si') {
			return;
		}
		evento.preventDefault();
		formularioPendiente = formulario;
		dialogo.querySelector('.modal-title').textContent = formulario.dataset.confirmarTitulo || 'Confirmar';
		dialogo.querySelector('.modal-body p').textContent = formulario.dataset.confirmarTexto;
		botonAceptar.textContent = formulario.dataset.confirmarBoton || 'Confirmar';
		botonAceptar.className = 'btn ' + (formulario.dataset.confirmarEstilo === 'primario' ? 'btn-app' : 'btn-danger');
		modal.show();
	});

	botonAceptar.addEventListener('click', function () {
		if (!formularioPendiente) {
			return;
		}
		formularioPendiente.dataset.confirmado = 'si';
		modal.hide();
		formularioPendiente.requestSubmit();
	});
})();

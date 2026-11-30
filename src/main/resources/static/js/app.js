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

/* Comportamiento común: avisos emergentes y diálogo de confirmación de acciones. */
(function () {
	'use strict';

	document.querySelectorAll('.toast').forEach(function (aviso) {
		bootstrap.Toast.getOrCreateInstance(aviso, { delay: 5000 }).show();
	});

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

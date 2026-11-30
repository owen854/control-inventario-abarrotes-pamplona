package com.tienda.inventario.exception;

import java.util.Map;

import lombok.Getter;

/** Varios campos del formulario con errores de negocio a la vez: campo → mensaje. */
@Getter
public class ValidacionException extends NegocioException {

	private final Map<String, String> errores;

	public ValidacionException(Map<String, String> errores) {
		super("Revisa los campos marcados.");
		this.errores = Map.copyOf(errores);
	}

}

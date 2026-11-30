package com.tienda.inventario.exception;

/** Regla de negocio incumplida; su mensaje se muestra tal cual al usuario. */
public class NegocioException extends RuntimeException {

	public NegocioException(String mensaje) {
		super(mensaje);
	}

}

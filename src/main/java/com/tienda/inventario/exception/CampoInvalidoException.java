package com.tienda.inventario.exception;

import lombok.Getter;

/** Error de negocio asociado a un campo del formulario (por ejemplo, un nombre repetido). */
@Getter
public class CampoInvalidoException extends NegocioException {

	private final String campo;

	public CampoInvalidoException(String campo, String mensaje) {
		super(mensaje);
		this.campo = campo;
	}

}

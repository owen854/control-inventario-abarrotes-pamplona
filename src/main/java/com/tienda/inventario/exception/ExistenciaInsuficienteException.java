package com.tienda.inventario.exception;

import java.math.BigDecimal;

import lombok.Getter;

/** La venta o la baja pide más de lo que hay (RN-02). Lleva la existencia disponible para el mensaje. */
@Getter
public class ExistenciaInsuficienteException extends NegocioException {

	private final BigDecimal disponible;

	public ExistenciaInsuficienteException(BigDecimal disponible) {
		super("No hay existencia suficiente.");
		this.disponible = disponible;
	}

}

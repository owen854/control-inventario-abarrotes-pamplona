package com.tienda.inventario.dto.vista;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Estado de un producto frente a su stock mínimo (RN-04), con el texto y la insignia del prototipo. */
@Getter
@RequiredArgsConstructor
public enum EstadoExistencia {

	NORMAL("✅ Normal", "insignia-ok"),
	BAJO("⚠️ Bajo mínimo", "insignia-alerta"),
	AGOTADO("⛔ Agotado", "insignia-peligro"),
	INACTIVO("Inactivo", "insignia-gris");

	private final String texto;
	private final String clase;

	public static EstadoExistencia de(boolean activo, BigDecimal existencia, BigDecimal stockMinimo) {
		if (!activo) {
			return INACTIVO;
		}
		if (existencia == null || existencia.signum() <= 0) {
			return AGOTADO;
		}
		if (existencia.compareTo(stockMinimo) <= 0) {
			return BAJO;
		}
		return NORMAL;
	}

}

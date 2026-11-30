package com.tienda.inventario.dto.vista;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Lote con existencia tal como se muestra en el detalle del producto (RF-11). */
public record LoteVistaDto(Long id, String codigo, LocalDate fechaVencimiento, Long diasRestantes,
		BigDecimal cantidad, Estado estado, boolean primeroFefo) {

	public enum Estado {
		VIGENTE, PROXIMO, VENCIDO
	}

	public String getTextoEstado() {
		return switch (estado) {
			case VENCIDO -> "⛔ Vencido";
			case PROXIMO -> diasRestantes == 0 ? "⚠️ Vence hoy"
					: diasRestantes == 1 ? "⚠️ Vence mañana" : "⚠️ Vence en " + diasRestantes + " días";
			case VIGENTE -> "✅ Vigente";
		};
	}

	public String getClaseEstado() {
		return switch (estado) {
			case VENCIDO -> "insignia-peligro";
			case PROXIMO -> "insignia-alerta";
			case VIGENTE -> "insignia-ok";
		};
	}

	public String getTextoDias() {
		if (diasRestantes == null) {
			return "—";
		}
		if (diasRestantes < 0) {
			long dias = -diasRestantes;
			return "Venció hace " + dias + (dias == 1 ? " día" : " días");
		}
		if (diasRestantes == 0) {
			return "Hoy";
		}
		return diasRestantes + (diasRestantes == 1 ? " día" : " días");
	}

}

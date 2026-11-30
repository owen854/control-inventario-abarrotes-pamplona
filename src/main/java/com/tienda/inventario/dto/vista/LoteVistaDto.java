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
		return textoEstado(estado, diasRestantes);
	}

	public String getClaseEstado() {
		return claseEstado(estado);
	}

	public String getTextoDias() {
		return textoDias(diasRestantes);
	}

	public boolean isVencido() {
		return estado == Estado.VENCIDO;
	}

	public static String textoEstado(Estado estado, Long dias) {
		return switch (estado) {
			case VENCIDO -> "⛔ Vencido";
			case PROXIMO -> dias == 0 ? "⚠️ Vence hoy" : dias == 1 ? "⚠️ Vence mañana" : "⚠️ Vence en " + dias + " días";
			case VIGENTE -> "✅ Vigente";
		};
	}

	public static String claseEstado(Estado estado) {
		return switch (estado) {
			case VENCIDO -> "insignia-peligro";
			case PROXIMO -> "insignia-alerta";
			case VIGENTE -> "insignia-ok";
		};
	}

	public static String textoDias(Long dias) {
		if (dias == null) {
			return "—";
		}
		if (dias < 0) {
			long transcurridos = -dias;
			return "Venció hace " + transcurridos + (transcurridos == 1 ? " día" : " días");
		}
		if (dias == 0) {
			return "Hoy";
		}
		return dias + (dias == 1 ? " día" : " días");
	}

}

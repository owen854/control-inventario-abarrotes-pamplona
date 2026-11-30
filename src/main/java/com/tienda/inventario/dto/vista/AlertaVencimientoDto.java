package com.tienda.inventario.dto.vista;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.tienda.inventario.model.UnidadMedida;

/** Lote con existencia que vence dentro del umbral o ya venció y espera su baja (RF-20, RN-05). */
public record AlertaVencimientoDto(Long loteId, Long productoId, String producto, UnidadMedida unidad,
		String codigoLote, LocalDate fechaVencimiento, BigDecimal cantidad, long dias, LoteVistaDto.Estado estado) {

	public boolean isVencido() {
		return estado == LoteVistaDto.Estado.VENCIDO;
	}

	public String getTextoEstado() {
		return LoteVistaDto.textoEstado(estado, dias);
	}

	public String getClaseEstado() {
		return LoteVistaDto.claseEstado(estado);
	}

	public String getTextoDias() {
		return LoteVistaDto.textoDias(dias);
	}

}

package com.tienda.inventario.dto.vista;

import java.math.BigDecimal;

import com.tienda.inventario.model.UnidadMedida;

/**
 * Fila del reporte de existencias (RF-24): existencia vendible del producto y su valor según el costo unitario de
 * cada lote. El valor es null si ningún lote tiene costo.
 */
public record ExistenciaValorizadaDto(Long id, String codigo, String nombre, String categoria, UnidadMedida unidad,
		BigDecimal stockMinimo, BigDecimal existencia, BigDecimal valor) {

	public ExistenciaValorizadaDto {
		existencia = existencia == null ? BigDecimal.ZERO : existencia;
	}

	public EstadoExistencia getEstado() {
		return EstadoExistencia.de(true, existencia, stockMinimo);
	}

}

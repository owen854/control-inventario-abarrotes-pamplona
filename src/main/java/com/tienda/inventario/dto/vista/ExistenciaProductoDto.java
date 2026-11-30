package com.tienda.inventario.dto.vista;

import java.math.BigDecimal;

import com.tienda.inventario.model.UnidadMedida;

/** Producto con su existencia vendible: suma de lotes vigentes que no han vencido (RF-15, RF-16). */
public record ExistenciaProductoDto(Long id, String codigo, String nombre, String categoria, UnidadMedida unidad,
		BigDecimal stockMinimo, boolean altaRotacion, boolean activo, BigDecimal existencia) {

	public ExistenciaProductoDto {
		existencia = existencia == null ? BigDecimal.ZERO : existencia;
	}

	public EstadoExistencia getEstado() {
		return EstadoExistencia.de(activo, existencia, stockMinimo);
	}

}

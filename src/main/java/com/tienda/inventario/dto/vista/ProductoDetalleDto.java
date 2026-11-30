package com.tienda.inventario.dto.vista;

import java.math.BigDecimal;
import java.util.List;

import com.tienda.inventario.model.UnidadMedida;

/** Datos del detalle de un producto con sus lotes en orden FEFO (RF-11). */
public record ProductoDetalleDto(Long id, String codigo, String nombre, String categoria, String proveedor,
		UnidadMedida unidad, BigDecimal stockMinimo, boolean perecedero, boolean altaRotacion, BigDecimal precioVenta,
		boolean activo, BigDecimal existencia, List<LoteVistaDto> lotes, long lotesSinExistencia) {

	public EstadoExistencia getEstado() {
		return EstadoExistencia.de(activo, existencia, stockMinimo);
	}

}

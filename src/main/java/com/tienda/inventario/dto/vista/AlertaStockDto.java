package com.tienda.inventario.dto.vista;

import java.math.BigDecimal;

import com.tienda.inventario.model.UnidadMedida;

/** Producto activo con existencia menor o igual a su stock mínimo (RF-19, RN-04). */
public record AlertaStockDto(Long productoId, String producto, boolean altaRotacion, UnidadMedida unidad,
		BigDecimal existencia, BigDecimal stockMinimo, EstadoExistencia estado) {

	public static AlertaStockDto desde(ExistenciaProductoDto existencia) {
		return new AlertaStockDto(existencia.id(), existencia.nombre(), existencia.altaRotacion(), existencia.unidad(),
				existencia.existencia(), existencia.stockMinimo(), existencia.getEstado());
	}

	public boolean isAgotado() {
		return estado == EstadoExistencia.AGOTADO;
	}

}

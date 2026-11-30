package com.tienda.inventario.dto.vista;

import java.math.BigDecimal;
import java.time.Instant;

import com.tienda.inventario.model.TipoMovimiento;
import com.tienda.inventario.model.UnidadMedida;

/** Fila del reporte de bajas (RF-26). El valor es la cantidad por el costo unitario del lote, si lo tiene. */
public record BajaReporteDto(Long id, Instant fechaHora, TipoMovimiento tipo, Long productoId, String producto,
		UnidadMedida unidad, Long loteId, String codigoLote, BigDecimal cantidad, BigDecimal valor, String usuario) {
}

package com.tienda.inventario.dto.vista;

import java.math.BigDecimal;
import java.time.Instant;

import com.tienda.inventario.model.TipoMovimiento;
import com.tienda.inventario.model.UnidadMedida;

/** Fila del historial de movimientos (RF-17). */
public record MovimientoVistaDto(Long id, Instant fechaHora, TipoMovimiento tipo, Long productoId, String producto,
		UnidadMedida unidad, Long loteId, String codigoLote, BigDecimal cantidad, String usuario) {
}

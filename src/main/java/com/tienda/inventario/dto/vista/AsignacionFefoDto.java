package com.tienda.inventario.dto.vista;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Cuánto sale de cada lote en una venta según FEFO (RN-01). */
public record AsignacionFefoDto(Long loteId, String codigoLote, LocalDate fechaVencimiento, BigDecimal cantidad) {
}

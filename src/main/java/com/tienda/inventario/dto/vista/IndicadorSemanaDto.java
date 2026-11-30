package com.tienda.inventario.dto.vista;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Indicadores de una semana del piloto (RF-29), de lunes a domingo. {@code pv} es null si en la semana no hubo
 * unidades disponibles. Las alturas (0 a 100) son para la gráfica de barras.
 */
public record IndicadorSemanaDto(LocalDate inicio, LocalDate fin, BigDecimal unidadesVencidas,
		BigDecimal unidadesDisponibles, BigDecimal pv, long ag, int alturaPv, int alturaAg) {
}

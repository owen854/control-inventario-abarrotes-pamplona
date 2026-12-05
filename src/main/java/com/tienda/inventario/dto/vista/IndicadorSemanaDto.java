package com.tienda.inventario.dto.vista;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Indicadores PV y AG de una semana (de lunes a domingo) o del periodo completo, con las fórmulas del instrumento de
 * medición (Tabla 7.1 del anteproyecto, REQUISITOS §7). Solo cuentan los productos perecederos para PV:
 * <ul>
 * <li>{@code vendibleInicial}: existencia de lotes no vencidos al iniciar el periodo.</li>
 * <li>{@code entradas}: mercancía recibida en el periodo.</li>
 * <li>{@code pv}: unidades dadas de baja por vencimiento ÷ (vendible al iniciar + entradas) × 100; null si no hubo
 * unidades disponibles.</li>
 * <li>{@code ag}: agotamientos de productos de alta rotación con al menos una solicitud no atendida que empezaron en
 * el periodo.</li>
 * </ul>
 * Las alturas (0 a 100) son para la gráfica de barras.
 */
public record IndicadorSemanaDto(LocalDate inicio, LocalDate fin, BigDecimal vendibleInicial, BigDecimal entradas,
		BigDecimal unidadesVencidas, BigDecimal pv, long ag, int alturaPv, int alturaAg) {

	public BigDecimal unidadesDisponibles() {
		return vendibleInicial.add(entradas);
	}

}

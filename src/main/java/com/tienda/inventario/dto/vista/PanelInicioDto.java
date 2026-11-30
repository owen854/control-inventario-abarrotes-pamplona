package com.tienda.inventario.dto.vista;

import java.util.List;

/** Resumen del día del panel de inicio (RF-30): indicadores, lotes por vencer y últimos movimientos. */
public record PanelInicioDto(long agotados, long bajoMinimo, long proximos, long vencidos, int diasUmbral,
		List<AlertaVencimientoDto> vencenPronto, List<MovimientoVistaDto> ultimosMovimientos) {
}

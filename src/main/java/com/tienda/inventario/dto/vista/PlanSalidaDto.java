package com.tienda.inventario.dto.vista;

import java.math.BigDecimal;
import java.util.List;

/** Plan FEFO de una venta: los lotes que se afectan y lo que falta si la existencia no alcanza (RF-13). */
public record PlanSalidaDto(List<AsignacionFefoDto> asignaciones, BigDecimal existencia, BigDecimal faltante) {

	public boolean isSuficiente() {
		return faltante.signum() == 0;
	}

}

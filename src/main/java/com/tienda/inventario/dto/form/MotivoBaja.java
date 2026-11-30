package com.tienda.inventario.dto.form;

import com.tienda.inventario.model.TipoMovimiento;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Motivos de baja del prototipo y el tipo de movimiento que registra cada uno (RF-14, RN-08). */
@Getter
@RequiredArgsConstructor
public enum MotivoBaja {

	VENCIMIENTO(TipoMovimiento.BAJA_VENCIMIENTO, "⛔ Vencimiento", "El producto venció"),
	DANO(TipoMovimiento.BAJA_DANO, "⚠️ Daño", "Roto, abierto o en mal estado"),
	OTRO(TipoMovimiento.BAJA_OTRO, "• Otro", "Describe el motivo");

	private final TipoMovimiento tipo;
	private final String titulo;
	private final String descripcion;

	public static MotivoBaja de(TipoMovimiento tipo) {
		for (MotivoBaja motivo : values()) {
			if (motivo.tipo == tipo) {
				return motivo;
			}
		}
		throw new IllegalArgumentException("No es un tipo de baja: " + tipo);
	}

}

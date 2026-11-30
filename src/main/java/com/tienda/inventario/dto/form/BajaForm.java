package com.tienda.inventario.dto.form;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Baja de un lote específico por vencimiento, daño u otro motivo (RF-14). */
@Getter
@Setter
@NoArgsConstructor
public class BajaForm {

	@NotNull(message = "Selecciona un producto.")
	private Long productoId;

	@NotNull(message = "Selecciona el lote.")
	private Long loteId;

	@NotNull(message = "Elige el motivo de la baja.")
	private MotivoBaja motivo;

	@NotBlank(message = "Escribe una cantidad mayor que 0.")
	@Pattern(regexp = ProductoForm.PATRON_CANTIDAD, message = "Escribe una cantidad mayor que 0, con máximo 2 decimales.")
	private String cantidad;

	@Size(max = 255, message = "Máximo 255 caracteres.")
	private String observacion;

	public BigDecimal cantidadDecimal() {
		return cantidad != null && cantidad.trim().matches(ProductoForm.PATRON_CANTIDAD)
				? ProductoForm.decimal(cantidad)
				: null;
	}

}

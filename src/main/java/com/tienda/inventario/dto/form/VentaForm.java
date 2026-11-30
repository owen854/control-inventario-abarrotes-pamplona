package com.tienda.inventario.dto.form;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Venta: solo producto y cantidad; los lotes los asigna FEFO (RF-13). */
@Getter
@Setter
@NoArgsConstructor
public class VentaForm {

	@NotNull(message = "Selecciona un producto.")
	private Long productoId;

	@NotBlank(message = "Escribe una cantidad mayor que 0.")
	@Pattern(regexp = ProductoForm.PATRON_CANTIDAD, message = "Escribe una cantidad mayor que 0, con máximo 2 decimales.")
	private String cantidad;

	public BigDecimal cantidadDecimal() {
		return cantidad != null && cantidad.trim().matches(ProductoForm.PATRON_CANTIDAD)
				? ProductoForm.decimal(cantidad)
				: null;
	}

}

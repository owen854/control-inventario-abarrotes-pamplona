package com.tienda.inventario.dto.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Umbral de días para las alertas de vencimiento (RF-21). */
@Getter
@Setter
@NoArgsConstructor
public class ConfiguracionForm {

	@NotBlank(message = "Escribe un número entero entre 1 y 60.")
	@Pattern(regexp = "^\\s*([1-9]|[1-5][0-9]|60)\\s*$", message = "Escribe un número entero entre 1 y 60.")
	private String diasAlertaVencimiento;

	public int dias() {
		return Integer.parseInt(diasAlertaVencimiento.trim());
	}

}

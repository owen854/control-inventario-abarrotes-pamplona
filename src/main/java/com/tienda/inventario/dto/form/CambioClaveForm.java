package com.tienda.inventario.dto.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CambioClaveForm {

	@NotBlank(message = "Escribe tu contraseña actual.")
	private String actual;

	@NotNull(message = "Mínimo 8 caracteres.")
	@Size(min = 8, message = "Mínimo 8 caracteres.")
	@Size(max = 72, message = "Máximo 72 caracteres.")
	private String nueva;

	private String confirmacion;

}

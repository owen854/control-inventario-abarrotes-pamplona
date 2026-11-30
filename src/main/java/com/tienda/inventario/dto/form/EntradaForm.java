package com.tienda.inventario.dto.form;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Entrada de mercancía (RF-12): crea un lote con su fecha de vencimiento (RF-10). */
@Getter
@Setter
@NoArgsConstructor
public class EntradaForm {

	@NotNull(message = "Selecciona un producto.")
	private Long productoId;

	@NotBlank(message = "Escribe una cantidad mayor que 0.")
	@Pattern(regexp = ProductoForm.PATRON_CANTIDAD, message = "Escribe una cantidad mayor que 0, con máximo 2 decimales.")
	private String cantidad;

	@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
	private LocalDate fechaVencimiento;

	@Size(max = 40, message = "Máximo 40 caracteres.")
	private String codigoLote;

	private Long proveedorId;

	@Pattern(regexp = ProductoForm.PATRON_PESOS, message = "Escribe solo números, sin decimales.")
	private String costoUnitario;

	@Size(max = 255, message = "Máximo 255 caracteres.")
	private String observacion;

	/** Null si la cantidad no tiene un formato válido (ya lo reporta Bean Validation). */
	public BigDecimal cantidadDecimal() {
		return cantidad != null && cantidad.trim().matches(ProductoForm.PATRON_CANTIDAD)
				? ProductoForm.decimal(cantidad)
				: null;
	}

	public BigDecimal costoUnitarioEntero() {
		return costoUnitario != null && costoUnitario.trim().matches(ProductoForm.PATRON_PESOS)
				? ProductoForm.pesos(costoUnitario)
				: null;
	}

}

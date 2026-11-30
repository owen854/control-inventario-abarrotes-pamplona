package com.tienda.inventario.dto.form;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Ajuste de un lote por conteo físico (RF-18): la diferencia entre lo contado y el sistema se registra como ajuste. */
@Getter
@Setter
@NoArgsConstructor
public class AjusteForm {

	@NotNull(message = "Selecciona un producto.")
	private Long productoId;

	@NotNull(message = "Selecciona el lote.")
	private Long loteId;

	/** Existencia del lote que se mostraba al contar: si cambió antes de guardar, el conteo se revisa. */
	private String cantidadSistema;

	@NotBlank(message = "Escribe la cantidad que contaste.")
	@Pattern(regexp = ProductoForm.PATRON_CANTIDAD, message = "Escribe un número mayor o igual a 0, con máximo 2 decimales.")
	private String cantidadContada;

	@NotBlank(message = "Escribe el motivo del ajuste.")
	@Size(max = 255, message = "Máximo 255 caracteres.")
	private String motivo;

	/** Movimiento que el ajuste corrige (RN-06), cuando se llega desde el historial. */
	private Long movimientoOrigenId;

	public BigDecimal cantidadContadaDecimal() {
		return decimalONulo(cantidadContada);
	}

	public BigDecimal cantidadSistemaDecimal() {
		return decimalONulo(cantidadSistema);
	}

	private static BigDecimal decimalONulo(String texto) {
		return texto != null && texto.trim().matches(ProductoForm.PATRON_CANTIDAD) ? ProductoForm.decimal(texto) : null;
	}

}

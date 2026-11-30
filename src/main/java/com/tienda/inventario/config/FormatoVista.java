package com.tienda.inventario.config;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.tienda.inventario.model.UnidadMedida;

/**
 * Formatos de presentación (RNF-12): fechas dd/MM/yyyy, cantidades con hasta 2 decimales y pesos sin
 * decimales con punto de miles. En las plantillas se usa como {@code ${@fmt.cantidad(...)}}.
 */
@Component("fmt")
public class FormatoVista {

	private static final Locale COLOMBIA = Locale.forLanguageTag("es-CO");
	private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	public String numero(BigDecimal valor) {
		NumberFormat formato = NumberFormat.getNumberInstance(COLOMBIA);
		formato.setMinimumFractionDigits(0);
		formato.setMaximumFractionDigits(2);
		return formato.format(valor == null ? BigDecimal.ZERO : valor);
	}

	public String cantidad(BigDecimal valor, UnidadMedida unidad) {
		return numero(valor) + " " + unidad(unidad);
	}

	public String pesos(BigDecimal valor) {
		if (valor == null) {
			return "—";
		}
		NumberFormat formato = NumberFormat.getNumberInstance(COLOMBIA);
		formato.setMaximumFractionDigits(0);
		return "$ " + formato.format(valor);
	}

	public String fecha(LocalDate fecha) {
		return fecha == null ? "Sin vencimiento" : FECHA.format(fecha);
	}

	public String unidad(UnidadMedida unidad) {
		return unidad == null ? "" : unidad.getAbreviatura();
	}

	/** El código de lote es opcional; si no se escribió, se muestra uno a partir del id. */
	public String codigoLote(String codigo, Long id) {
		return codigo == null || codigo.isBlank() ? "L-" + id : codigo;
	}

}

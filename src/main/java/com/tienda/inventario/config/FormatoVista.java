package com.tienda.inventario.config;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.tienda.inventario.model.TipoMovimiento;
import com.tienda.inventario.model.UnidadMedida;

/**
 * Formatos de presentación (RNF-12): fechas dd/MM/yyyy, cantidades con hasta 2 decimales y pesos sin
 * decimales con punto de miles. En las plantillas se usa como {@code ${@fmt.cantidad(...)}}.
 */
@Component("fmt")
public class FormatoVista {

	private static final Locale COLOMBIA = Locale.forLanguageTag("es-CO");
	private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
	private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
			.withZone(TiempoConfig.ZONA_COLOMBIA);

	public String numero(BigDecimal valor) {
		return textoNumero(valor);
	}

	public String cantidad(BigDecimal valor, UnidadMedida unidad) {
		return textoCantidad(valor, unidad);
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

	public String fechaHora(Instant instante) {
		return instante == null ? "" : FECHA_HORA.format(instante);
	}

	public String unidad(UnidadMedida unidad) {
		return unidad == null ? "" : unidad.getAbreviatura();
	}

	/** El código de lote es opcional; si no se escribió, se muestra uno a partir del id. */
	public String codigoLote(String codigo, Long id) {
		return textoCodigoLote(codigo, id);
	}

	public String porcentaje(BigDecimal valor) {
		return valor == null ? "—" : textoNumero(valor) + " %";
	}

	/** Cambio frente a la línea base: una reducción se muestra con signo menos, como en el prototipo. */
	public String reduccion(BigDecimal valor) {
		if (valor == null) {
			return "—";
		}
		return switch (valor.signum()) {
			case 1 -> "−" + textoNumero(valor) + " %";
			case -1 -> "+" + textoNumero(valor.negate()) + " %";
			default -> "0 %";
		};
	}

	/** Insignia de cada tipo de movimiento, como en el prototipo. */
	public String textoTipo(TipoMovimiento tipo) {
		return switch (tipo) {
			case ENTRADA -> "⬇️ Entrada";
			case SALIDA_VENTA -> "🛒 Venta";
			case BAJA_VENCIMIENTO -> "⛔ Baja por vencimiento";
			case BAJA_DANO -> "⚠️ Baja por daño";
			case BAJA_OTRO -> "• Baja (otro)";
			case AJUSTE_POSITIVO -> "± Ajuste (+)";
			case AJUSTE_NEGATIVO -> "± Ajuste (−)";
		};
	}

	public String claseTipo(TipoMovimiento tipo) {
		return switch (tipo) {
			case ENTRADA -> "insignia-info";
			case SALIDA_VENTA -> "insignia-primaria";
			case BAJA_VENCIMIENTO -> "insignia-peligro";
			case BAJA_DANO -> "insignia-alerta";
			case BAJA_OTRO, AJUSTE_POSITIVO, AJUSTE_NEGATIVO -> "insignia-gris";
		};
	}

	public static String textoNumero(BigDecimal valor) {
		NumberFormat formato = NumberFormat.getNumberInstance(COLOMBIA);
		formato.setMinimumFractionDigits(0);
		formato.setMaximumFractionDigits(2);
		return formato.format(valor == null ? BigDecimal.ZERO : valor);
	}

	public static String textoCodigoLote(String codigo, Long id) {
		return codigo == null || codigo.isBlank() ? "L-" + id : codigo;
	}

	public static String textoCantidad(BigDecimal valor, UnidadMedida unidad) {
		return textoNumero(valor) + " " + (unidad == null ? "" : unidad.getAbreviatura());
	}

}

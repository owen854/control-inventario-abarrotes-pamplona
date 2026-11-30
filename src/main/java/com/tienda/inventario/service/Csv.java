package com.tienda.inventario.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import com.tienda.inventario.config.TiempoConfig;

/**
 * Archivos CSV que Excel en español abre bien (RF-27): UTF-8 con BOM, punto y coma como separador, decimales con
 * coma y fechas dd/MM/yyyy. Los textos que empiezan como una fórmula se anteponen con un apóstrofo.
 */
public final class Csv {

	public record Archivo(String nombre, byte[] contenido) {
	}

	private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
	private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
			.withZone(TiempoConfig.ZONA_COLOMBIA);

	private final StringBuilder texto = new StringBuilder("﻿");

	public Csv fila(Object... celdas) {
		for (int i = 0; i < celdas.length; i++) {
			if (i > 0) {
				texto.append(';');
			}
			texto.append('"').append(celda(celdas[i]).replace("\"", "\"\"")).append('"');
		}
		texto.append("\r\n");
		return this;
	}

	public Archivo archivo(String nombre) {
		return new Archivo(nombre, texto.toString().getBytes(StandardCharsets.UTF_8));
	}

	static String celda(Object valor) {
		if (valor == null) {
			return "";
		}
		if (valor instanceof BigDecimal numero) {
			return numero.signum() == 0 ? "0" : numero.stripTrailingZeros().toPlainString().replace('.', ',');
		}
		if (valor instanceof Number numero) {
			return numero.toString();
		}
		if (valor instanceof LocalDate fecha) {
			return FECHA.format(fecha);
		}
		if (valor instanceof Instant instante) {
			return FECHA_HORA.format(instante);
		}
		String textoCelda = valor.toString();
		return !textoCelda.isEmpty() && "=+-@\t\r".indexOf(textoCelda.charAt(0)) >= 0 ? "'" + textoCelda : textoCelda;
	}

}

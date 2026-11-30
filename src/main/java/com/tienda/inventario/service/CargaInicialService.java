package com.tienda.inventario.service;

import java.io.Serializable;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.dto.form.EntradaForm;
import com.tienda.inventario.exception.NegocioException;
import com.tienda.inventario.model.Producto;
import com.tienda.inventario.repository.MovimientoRepository;
import com.tienda.inventario.repository.ProductoRepository;

import lombok.RequiredArgsConstructor;

/**
 * Carga del inventario inicial desde un CSV (RF-31): valida fila por fila, muestra la vista previa y, al confirmar,
 * registra cada fila válida como una entrada que crea su lote. La confirmación es una sola transacción.
 */
@Service
@RequiredArgsConstructor
public class CargaInicialService {

	public static final int FILAS_MAXIMAS = 2000;
	public static final List<String> COLUMNAS = List.of("codigo", "cantidad", "fecha_vencimiento", "lote", "costo");

	private static final String PATRON_CANTIDAD = "^\\d{1,10}([.,]\\d{1,2})?$";
	private static final String PATRON_PESOS = "^\\d{1,12}$|^\\d{1,3}(\\.\\d{3}){1,3}$";
	private static final DateTimeFormatter FECHA_COLOMBIA = DateTimeFormatter.ofPattern("d/M/uuuu")
			.withResolverStyle(ResolverStyle.STRICT);

	private final ProductoRepository productoRepository;
	private final MovimientoRepository movimientoRepository;
	private final MovimientoService movimientoService;
	private final Clock clock;

	/** Fila del archivo tal como se escribió y el resultado de validarla (null si es válida). */
	public record FilaCarga(int numero, String codigo, String producto, String cantidad, String fechaVencimiento,
			LocalDate fecha, String lote, String costo, String error) implements Serializable {

		public boolean isValida() {
			return error == null;
		}

	}

	public record VistaPrevia(String archivo, List<FilaCarga> filas) implements Serializable {

		public long getValidas() {
			return filas.stream().filter(FilaCarga::isValida).count();
		}

		public long getConError() {
			return filas.size() - getValidas();
		}

	}

	public record ResultadoCarga(int lotes) {
	}

	@Transactional(readOnly = true)
	public boolean hayMovimientos() {
		return movimientoRepository.count() > 0;
	}

	public Csv.Archivo plantilla() {
		return new Csv().fila(COLUMNAS.toArray()).archivo("plantilla_carga_inicial.csv");
	}

	/** Lee el archivo y valida cada fila. Acepta punto y coma o coma como separador, y UTF-8 o Windows-1252. */
	@Transactional(readOnly = true)
	public VistaPrevia leer(String nombreArchivo, byte[] contenido) {
		List<String> lineas = decodificar(contenido).lines().toList();
		if (lineas.stream().allMatch(String::isBlank)) {
			throw new NegocioException("El archivo está vacío.");
		}
		String primera = lineas.stream().filter(linea -> !linea.isBlank()).findFirst().orElseThrow();
		char separador = primera.indexOf(';') >= 0 ? ';' : ',';
		Map<String, Producto> productos = productosPorCodigo();
		LocalDate hoy = LocalDate.now(clock);

		List<FilaCarga> filas = new ArrayList<>();
		for (int i = 0; i < lineas.size(); i++) {
			String linea = lineas.get(i);
			if (linea.isBlank()) {
				continue;
			}
			List<String> celdas = dividir(linea, separador);
			if (filas.isEmpty() && esEncabezado(celdas)) {
				continue;
			}
			if (filas.size() == FILAS_MAXIMAS) {
				throw new NegocioException("El archivo tiene más de " + FILAS_MAXIMAS + " filas. Divídelo en varios archivos.");
			}
			filas.add(validar(i + 1, celdas, productos, hoy));
		}
		if (filas.isEmpty()) {
			throw new NegocioException("El archivo no tiene filas de datos debajo del encabezado.");
		}
		return new VistaPrevia(nombreVisible(nombreArchivo), List.copyOf(filas));
	}

	/**
	 * Registra las filas válidas como entradas. Vuelve a validar, porque el catálogo pudo cambiar desde la vista
	 * previa; si una entrada falla, no se carga ninguna.
	 */
	@Transactional
	public ResultadoCarga confirmar(VistaPrevia vista, Long usuarioId) {
		Map<String, Producto> productos = productosPorCodigo();
		LocalDate hoy = LocalDate.now(clock);
		int lotes = 0;
		for (FilaCarga original : vista.filas()) {
			FilaCarga fila = validar(original.numero(), List.of(original.codigo(), original.cantidad(),
					original.fechaVencimiento(), original.lote(), original.costo()), productos, hoy);
			if (!fila.isValida()) {
				continue;
			}
			EntradaForm entrada = new EntradaForm();
			entrada.setProductoId(productos.get(fila.codigo()).getId());
			entrada.setCantidad(fila.cantidad());
			entrada.setFechaVencimiento(fila.fecha());
			entrada.setCodigoLote(fila.lote().isEmpty() ? null : fila.lote());
			entrada.setCostoUnitario(fila.costo());
			entrada.setObservacion("Carga inicial: fila " + fila.numero() + " de " + vista.archivo());
			movimientoService.registrarEntrada(entrada, usuarioId);
			lotes++;
		}
		if (lotes == 0) {
			throw new NegocioException("No hay filas válidas para cargar.");
		}
		return new ResultadoCarga(lotes);
	}

	// ------------------------------------------------------------------ Validación de cada fila

	private FilaCarga validar(int numero, List<String> celdas, Map<String, Producto> productos, LocalDate hoy) {
		String codigo = celda(celdas, 0);
		String cantidad = celda(celdas, 1);
		String vence = celda(celdas, 2);
		String lote = celda(celdas, 3);
		String costo = celda(celdas, 4).replace("$", "").replace(" ", "");
		Producto producto = productos.get(codigo);
		LocalDate fecha = leerFecha(vence);

		String error = null;
		if (codigo.isEmpty()) {
			error = "Falta el código del producto";
		} else if (producto == null) {
			error = "El código de producto no existe";
		} else if (!producto.isActivo()) {
			error = "El producto está inactivo";
		} else if (!cantidad.matches(PATRON_CANTIDAD) || new BigDecimal(cantidad.replace(',', '.')).signum() <= 0) {
			error = "La cantidad debe ser mayor que 0, con máximo 2 decimales";
		} else if (vence.isEmpty() && producto.isPerecedero()) {
			error = "Falta la fecha de vencimiento (producto perecedero)";
		} else if (!vence.isEmpty() && fecha == null) {
			error = "Fecha con formato inválido (use aaaa-mm-dd)";
		} else if (fecha != null && fecha.isBefore(hoy)) {
			error = "La fecha de vencimiento ya pasó";
		} else if (lote.length() > 40) {
			error = "El código de lote tiene más de 40 caracteres";
		} else if (!costo.isEmpty() && !costo.matches(PATRON_PESOS)) {
			error = "Costo inválido (pesos sin decimales)";
		}
		return new FilaCarga(numero, codigo, producto == null ? null : producto.getNombre(), cantidad, vence, fecha, lote,
				costo, error);
	}

	private Map<String, Producto> productosPorCodigo() {
		return productoRepository.findAll().stream()
				.collect(Collectors.toMap(Producto::getCodigo, Function.identity(), (primero, otro) -> primero));
	}

	static LocalDate leerFecha(String texto) {
		if (texto.isEmpty()) {
			return null;
		}
		try {
			return texto.contains("/") ? LocalDate.parse(texto, FECHA_COLOMBIA) : LocalDate.parse(texto);
		} catch (DateTimeParseException error) {
			return null;
		}
	}

	private static boolean esEncabezado(List<String> celdas) {
		String primera = celdas.get(0).toLowerCase();
		return primera.startsWith("codigo") || primera.startsWith("código");
	}

	private static String celda(List<String> celdas, int posicion) {
		return posicion < celdas.size() && celdas.get(posicion) != null ? celdas.get(posicion).trim() : "";
	}

	/** Separa una línea respetando las comillas dobles ("" dentro de comillas es una comilla). */
	static List<String> dividir(String linea, char separador) {
		List<String> celdas = new ArrayList<>();
		StringBuilder actual = new StringBuilder();
		boolean entreComillas = false;
		for (int i = 0; i < linea.length(); i++) {
			char caracter = linea.charAt(i);
			if (entreComillas) {
				if (caracter != '"') {
					actual.append(caracter);
				} else if (i + 1 < linea.length() && linea.charAt(i + 1) == '"') {
					actual.append('"');
					i++;
				} else {
					entreComillas = false;
				}
			} else if (caracter == '"') {
				entreComillas = true;
			} else if (caracter == separador) {
				celdas.add(actual.toString().trim());
				actual.setLength(0);
			} else {
				actual.append(caracter);
			}
		}
		celdas.add(actual.toString().trim());
		return celdas;
	}

	/** UTF-8 (con o sin BOM); si no lo es, Windows-1252, que es como Excel guarda el CSV en Windows. */
	static String decodificar(byte[] contenido) {
		String texto;
		try {
			texto = StandardCharsets.UTF_8.newDecoder()
					.onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT)
					.decode(ByteBuffer.wrap(contenido))
					.toString();
		} catch (CharacterCodingException error) {
			texto = new String(contenido, Charset.forName("windows-1252"));
		}
		return texto.startsWith("﻿") ? texto.substring(1) : texto;
	}

	private static String nombreVisible(String nombreArchivo) {
		if (nombreArchivo == null || nombreArchivo.isBlank()) {
			return "archivo.csv";
		}
		String nombre = nombreArchivo.substring(Math.max(nombreArchivo.lastIndexOf('/'), nombreArchivo.lastIndexOf('\\')) + 1);
		return nombre.length() > 80 ? nombre.substring(0, 80) : nombre;
	}

}

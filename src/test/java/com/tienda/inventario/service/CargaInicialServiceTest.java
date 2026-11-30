package com.tienda.inventario.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.dto.form.EntradaForm;
import com.tienda.inventario.exception.NegocioException;
import com.tienda.inventario.model.Producto;
import com.tienda.inventario.repository.MovimientoRepository;
import com.tienda.inventario.repository.ProductoRepository;

@ExtendWith(MockitoExtension.class)
class CargaInicialServiceTest {

	private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-09T15:00:00Z"), TiempoConfig.ZONA_COLOMBIA);

	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private MovimientoRepository movimientoRepository;
	@Mock
	private MovimientoService movimientoService;

	private CargaInicialService servicio;

	@BeforeEach
	void crearServicio() {
		servicio = new CargaInicialService(productoRepository, movimientoRepository, movimientoService, RELOJ);
	}

	@Test
	void leer_validaCadaFilaComoElPrototipo() {
		catalogo();
		String archivo = """
				codigo;cantidad;fecha_vencimiento;lote;costo
				7701;12;2026-11-28;L-0412;3400
				7799;5;2026-12-01;L-0999;2000
				7706;25,5;;L-0715;3.300
				7704;10;;L-0520;4600
				7710;-3;2027-03-01;L-0910;4100
				7701;4;28/11/2026;;
				7701;4;31/02/2027;;
				7701;4;2026-11-08;;
				7705;6;;;15000
				7706;2;;;34,5
				""";

		CargaInicialService.VistaPrevia vista = servicio.leer("C:\\Users\\x\\inventario.csv", bytes(archivo));

		assertThat(vista.archivo()).isEqualTo("inventario.csv");
		assertThat(vista.filas()).extracting(CargaInicialService.FilaCarga::numero)
				.containsExactly(2, 3, 4, 5, 6, 7, 8, 9, 10, 11);
		assertThat(vista.filas()).extracting(CargaInicialService.FilaCarga::error).containsExactly(
				null,
				"El código de producto no existe",
				null,
				"Falta la fecha de vencimiento (producto perecedero)",
				"La cantidad debe ser mayor que 0, con máximo 2 decimales",
				null,
				"Fecha con formato inválido (use aaaa-mm-dd)",
				"La fecha de vencimiento ya pasó",
				"El producto está inactivo",
				"Costo inválido (pesos sin decimales)");
		assertThat(vista.getValidas()).isEqualTo(3);
		assertThat(vista.getConError()).isEqualTo(7);
		assertThat(vista.filas().get(5).fecha()).isEqualTo(LocalDate.of(2026, 11, 28));
		assertThat(vista.filas().get(0).producto()).isEqualTo("Leche entera 1 L");
	}

	@Test
	void leer_aceptaComaComoSeparadorComillasBomYArchivosDeExcelEnWindows() {
		catalogo();
		String conComas = "\uFEFFcódigo,cantidad,fecha_vencimiento,lote,costo\r\n\"7706\",\"2.5\",,\"Lote, bodega\",\"$ 3.300\"\r\n";
		String enWindows = "codigo;cantidad;fecha_vencimiento;lote\n7706;1;;Año viejo\n";

		CargaInicialService.VistaPrevia comas = servicio.leer("a.csv", bytes(conComas));
		CargaInicialService.VistaPrevia windows = servicio.leer("b.csv", enWindows.getBytes(Charset.forName("windows-1252")));

		assertThat(comas.filas()).singleElement().satisfies(fila -> {
			assertThat(fila.error()).isNull();
			assertThat(fila.lote()).isEqualTo("Lote, bodega");
			assertThat(fila.costo()).isEqualTo("3.300");
		});
		assertThat(windows.filas().get(0).lote()).isEqualTo("Año viejo");
	}

	@Test
	void leer_archivoVacioOSinFilas_avisa() {
		assertThatThrownBy(() -> servicio.leer("a.csv", bytes("\n \n")))
				.isInstanceOf(NegocioException.class).hasMessage("El archivo está vacío.");
		assertThatThrownBy(() -> servicio.leer("a.csv", bytes("codigo;cantidad\n")))
				.isInstanceOf(NegocioException.class).hasMessage("El archivo no tiene filas de datos debajo del encabezado.");
	}

	@Test
	void confirmar_registraSoloLasFilasValidasComoEntradas() {
		catalogo();
		CargaInicialService.VistaPrevia vista = servicio.leer("inventario.csv", bytes("""
				7701;12;2026-11-28;L-0412;3.400
				7799;5;2026-12-01;L-0999;2000
				7706;25,5;;;
				"""));

		CargaInicialService.ResultadoCarga resultado = servicio.confirmar(vista, 7L);

		ArgumentCaptor<EntradaForm> entradas = ArgumentCaptor.forClass(EntradaForm.class);
		verify(movimientoService, times(2)).registrarEntrada(entradas.capture(), eq(7L));
		assertThat(resultado.lotes()).isEqualTo(2);
		EntradaForm leche = entradas.getAllValues().get(0);
		assertThat(leche.getProductoId()).isEqualTo(1L);
		assertThat(leche.cantidadDecimal()).isEqualByComparingTo("12");
		assertThat(leche.getFechaVencimiento()).isEqualTo(LocalDate.of(2026, 11, 28));
		assertThat(leche.getCodigoLote()).isEqualTo("L-0412");
		assertThat(leche.costoUnitarioEntero()).isEqualByComparingTo("3400");
		assertThat(leche.getObservacion()).isEqualTo("Carga inicial: fila 1 de inventario.csv");
		EntradaForm arroz = entradas.getAllValues().get(1);
		assertThat(arroz.cantidadDecimal()).isEqualByComparingTo("25.5");
		assertThat(arroz.getCodigoLote()).isNull();
		assertThat(arroz.costoUnitarioEntero()).isNull();
	}

	@Test
	void confirmar_sinFilasValidas_noRegistraNada() {
		catalogo();
		CargaInicialService.VistaPrevia vista = servicio.leer("a.csv", bytes("7799;5;2026-12-01;;\n"));

		assertThatThrownBy(() -> servicio.confirmar(vista, 7L))
				.isInstanceOf(NegocioException.class).hasMessage("No hay filas válidas para cargar.");
		verify(movimientoService, never()).registrarEntrada(org.mockito.ArgumentMatchers.any(), eq(7L));
	}

	@Test
	void dividir_respetaLasComillas() {
		assertThat(CargaInicialService.dividir("a;\"b;c\";\"d \"\"e\"\"\";", ';')).containsExactly("a", "b;c", "d \"e\"", "");
		assertThat(CargaInicialService.leerFecha("2026-02-30")).isNull();
		assertThat(CargaInicialService.leerFecha("5/1/2027")).isEqualTo(LocalDate.of(2027, 1, 5));
	}

	private void catalogo() {
		when(productoRepository.findAll()).thenReturn(List.of(
				producto(1L, "7701", "Leche entera 1 L", true, true),
				producto(2L, "7704", "Yogur", true, true),
				producto(3L, "7705", "Aceite", false, false),
				producto(4L, "7706", "Arroz Diana 500 g", false, true),
				producto(5L, "7710", "Panela", false, true)));
	}

	private static Producto producto(Long id, String codigo, String nombre, boolean perecedero, boolean activo) {
		Producto producto = new Producto();
		producto.setId(id);
		producto.setCodigo(codigo);
		producto.setNombre(nombre);
		producto.setPerecedero(perecedero);
		producto.setActivo(activo);
		return producto;
	}

	private static byte[] bytes(String texto) {
		return texto.getBytes(StandardCharsets.UTF_8);
	}

}

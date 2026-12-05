package com.tienda.inventario.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.dto.form.MotivoBaja;
import com.tienda.inventario.dto.vista.BajaReporteDto;
import com.tienda.inventario.dto.vista.ExistenciaValorizadaDto;
import com.tienda.inventario.dto.vista.IndicadorSemanaDto;
import com.tienda.inventario.model.TipoMovimiento;
import com.tienda.inventario.model.UnidadMedida;
import com.tienda.inventario.repository.CategoriaRepository;
import com.tienda.inventario.repository.EventoAgotamientoRepository;
import com.tienda.inventario.repository.MovimientoRepository;
import com.tienda.inventario.repository.ProductoRepository;

@ExtendWith(MockitoExtension.class)
class ReporteServiceTest {

	// Miércoles 18/11/2026, 10:00 a. m. en Bogotá.
	private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-18T15:00:00Z"), TiempoConfig.ZONA_COLOMBIA);
	private static final LocalDate HOY = LocalDate.of(2026, 11, 18);

	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private CategoriaRepository categoriaRepository;
	@Mock
	private MovimientoRepository movimientoRepository;
	@Mock
	private EventoAgotamientoRepository eventoAgotamientoRepository;
	@Mock
	private AlertaService alertaService;

	private ReporteService servicio;

	@BeforeEach
	void crearServicio() {
		servicio = new ReporteService(productoRepository, categoriaRepository, movimientoRepository,
				eventoAgotamientoRepository, alertaService, RELOJ);
	}

	// ------------------------------------------------------------------ Indicadores (RF-29)

	@Test
	void indicadores_calculaPvYAgConLasFormulasDelInstrumento() {
		LocalDate semana1 = LocalDate.of(2026, 11, 2);
		LocalDate semana2 = LocalDate.of(2026, 11, 9);
		LocalDate semana3 = LocalDate.of(2026, 11, 16);
		LocalDate manana = HOY.plusDays(1);
		// Vendible al iniciar: existencia de perecederos en lotes no vencidos ese día.
		when(movimientoRepository.existenciaVendiblePerecederosAl(inicio(semana1), semana1)).thenReturn(new BigDecimal("50"));
		when(movimientoRepository.existenciaVendiblePerecederosAl(inicio(semana2), semana2)).thenReturn(new BigDecimal("70"));
		when(movimientoRepository.existenciaVendiblePerecederosAl(inicio(semana3), semana3)).thenReturn(new BigDecimal("80"));
		entradasYVencidas(semana1, semana2, "50", "5");
		entradasYVencidas(semana2, semana3, "30", "2");
		entradasYVencidas(semana3, manana, null, null);
		entradasYVencidas(semana1, manana, "80", "7");
		when(eventoAgotamientoRepository.iniciosQueCuentanParaAg(inicio(semana1), inicio(manana)))
				.thenReturn(List.of(inicio(semana1).plusSeconds(3600), inicio(semana3), inicio(semana3).plusSeconds(60)));

		ReporteService.ReporteIndicadores reporte = servicio.indicadores(LocalDate.of(2026, 11, 4), null,
				new BigDecimal("8"), new BigDecimal("3"));

		assertThat(reporte.desde()).isEqualTo(semana1);
		assertThat(reporte.hasta()).isEqualTo(HOY);
		assertThat(reporte.semanas()).extracting(IndicadorSemanaDto::inicio).containsExactly(semana1, semana2, semana3);
		// La última semana va del lunes 16 a hoy (miércoles 18), no hasta el domingo.
		assertThat(reporte.semanas().get(2).fin()).isEqualTo(HOY);
		// Semana 1: 5 ÷ (50 + 50) = 5 %. Semana 2: 2 ÷ (70 + 30) = 2 %. Semana 3: sin entradas ni bajas → 0 %.
		assertThat(reporte.semanas()).extracting(IndicadorSemanaDto::unidadesDisponibles)
				.usingElementComparator(BigDecimal::compareTo)
				.containsExactly(new BigDecimal("100"), new BigDecimal("100"), new BigDecimal("80"));
		assertThat(reporte.semanas()).extracting(IndicadorSemanaDto::pv)
				.containsExactly(new BigDecimal("5.0"), new BigDecimal("2.0"), new BigDecimal("0.0"));
		assertThat(reporte.semanas()).extracting(IndicadorSemanaDto::ag).containsExactly(1L, 0L, 2L);
		// Periodo: 7 ÷ (50 + 80) = 5,38 → 5,4 % (consolidado, no el promedio de las semanas).
		assertThat(reporte.pv()).isEqualByComparingTo("5.4");
		assertThat(reporte.periodo().unidadesDisponibles()).isEqualByComparingTo("130");
		// AG: 3 episodios en 17 días = 2,43 semanas → 1,2 por semana.
		assertThat(reporte.episodios()).isEqualTo(3);
		assertThat(reporte.semanasObservadas()).isEqualByComparingTo("2.43");
		assertThat(reporte.ag()).isEqualByComparingTo("1.2");
		// Δ % = (8 − 5,4) ÷ 8 × 100 = 32,5 → cumple la meta de PV (−30 %). AG: (3 − 1,2) ÷ 3 × 100 = 60 → cumple (−40 %).
		assertThat(reporte.reduccionPv()).isEqualByComparingTo("32.5");
		assertThat(reporte.isCumpleMetaPv()).isTrue();
		assertThat(reporte.reduccionAg()).isEqualByComparingTo("60.0");
		assertThat(reporte.isCumpleMetaAg()).isTrue();
		assertThat(reporte.diferenciaPv()).isNull();
		// La barra más alta (5 %) ocupa todo el alto de la gráfica.
		assertThat(reporte.semanas()).extracting(IndicadorSemanaDto::alturaPv).containsExactly(100, 40, 0);
		assertThat(reporte.semanas()).extracting(IndicadorSemanaDto::alturaAg).containsExactly(20, 0, 40);
	}

	@Test
	void indicadores_sinUnidadesDisponibles_noCalculaPvNiReduccion() {
		ReporteService.ReporteIndicadores reporte = servicio.indicadores(null, null, new BigDecimal("6"), null);

		assertThat(reporte.semanas()).hasSize(ReporteService.SEMANAS_POR_DEFECTO);
		assertThat(reporte.semanas()).extracting(IndicadorSemanaDto::pv).containsOnlyNulls();
		assertThat(reporte.pv()).isNull();
		assertThat(reporte.ag()).isEqualByComparingTo("0");
		assertThat(reporte.reduccionPv()).isNull();
		assertThat(reporte.diferenciaPv()).isNull();
		assertThat(reporte.isCumpleMetaPv()).isFalse();
	}

	@Test
	void indicadores_conLineaBaseCero_informaLaDiferenciaEnVezDelCambioPorcentual() {
		IndicadorSemanaDto periodo = new IndicadorSemanaDto(HOY, HOY, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ONE,
				new BigDecimal("10.0"), 1, 0, 0);
		ReporteService.ReporteIndicadores reporte = new ReporteService.ReporteIndicadores(HOY, HOY, List.of(periodo),
				periodo, BigDecimal.ONE, new BigDecimal("7.0"), BigDecimal.ZERO, BigDecimal.ZERO, null, null);

		assertThat(reporte.diferenciaPv()).isEqualByComparingTo("10.0");
		assertThat(reporte.diferenciaAg()).isEqualByComparingTo("7.0");
		assertThat(reporte.isCumpleMetaPv()).isFalse();
		assertThat(reporte.isCumpleMetaAg()).isFalse();
	}

	@Test
	void indicadores_noIncluyeDiasFuturosYMuestraComoMaximo26Semanas() {
		ReporteService.ReporteIndicadores reporte = servicio.indicadores(LocalDate.of(2025, 1, 1),
				HOY.plusMonths(3), null, null);

		assertThat(reporte.semanas()).hasSize(ReporteService.SEMANAS_MAXIMAS);
		assertThat(reporte.hasta()).isEqualTo(HOY);
		assertThat(reporte.semanas().get(25).inicio()).isEqualTo(LocalDate.of(2026, 11, 16));
		assertThat(reporte.semanas().get(25).fin()).isEqualTo(HOY);
		// 25 semanas completas más 3 días.
		assertThat(reporte.semanasObservadas()).isEqualByComparingTo("25.43");
	}

	@Test
	void reduccion_esPositivaCuandoElIndicadorBaja() {
		assertThat(ReporteService.reduccion(new BigDecimal("4.3"), new BigDecimal("7.1"))).isEqualByComparingTo("39.4");
		assertThat(ReporteService.reduccion(new BigDecimal("9"), new BigDecimal("6"))).isEqualByComparingTo("-50.0");
		assertThat(ReporteService.reduccion(null, new BigDecimal("6"))).isNull();
		assertThat(ReporteService.reduccion(BigDecimal.ONE, BigDecimal.ZERO)).isNull();
		assertThat(ReporteService.porcentajePv(new BigDecimal("1"), new BigDecimal("3"))).isEqualByComparingTo("33.3");
	}

	// ------------------------------------------------------------------ Bajas (RF-26)

	@Test
	void bajas_porDefectoVaDelPrimeroDelMesAHoyYResumePorMotivo() {
		when(movimientoRepository.bajas(eq(inicio(LocalDate.of(2026, 11, 1))), eq(inicio(HOY.plusDays(1))), any()))
				.thenReturn(List.of(
						baja(TipoMovimiento.BAJA_VENCIMIENTO, "2", new BigDecimal("6800")),
						baja(TipoMovimiento.BAJA_VENCIMIENTO, "1", null),
						baja(TipoMovimiento.BAJA_DANO, "1", new BigDecimal("4500"))));

		ReporteService.ReporteBajas reporte = servicio.bajas(null, null, null);

		assertThat(reporte.filtro().desde()).isEqualTo(LocalDate.of(2026, 11, 1));
		assertThat(reporte.filtro().hasta()).isEqualTo(HOY);
		assertThat(reporte.resumen()).extracting(ReporteService.ResumenMotivo::bajas).containsExactly(2L, 1L, 0L);
		assertThat(reporte.resumen().get(0).valor()).isEqualByComparingTo("6800");
		assertThat(reporte.resumen().get(2).valor()).isNull();
		assertThat(reporte.valorTotal()).isEqualByComparingTo("11300");
	}

	@Test
	void bajas_conUnMotivo_consultaSoloEseTipoYOrdenaLasFechas() {
		servicio.bajas(LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 3), MotivoBaja.DANO);

		verify(movimientoRepository).bajas(inicio(LocalDate.of(2026, 11, 3)), inicio(LocalDate.of(2026, 11, 11)),
				EnumSet.of(TipoMovimiento.BAJA_DANO));
	}

	// ------------------------------------------------------------------ CSV (RF-27)

	@Test
	void csvExistencias_esParaExcelEnEspanol() {
		when(productoRepository.existenciasValorizadas(HOY, 0)).thenReturn(List.of(
				new ExistenciaValorizadaDto(1L, "7706", "Arroz Diana 500 g", "Granos", UnidadMedida.KG,
						new BigDecimal("10"), new BigDecimal("25.50"), new BigDecimal("84150")),
				new ExistenciaValorizadaDto(2L, "=7707", "Frijol", "Granos", UnidadMedida.UND, BigDecimal.ONE, null, null)));

		Csv.Archivo archivo = servicio.csvExistencias(null);
		String texto = new String(archivo.contenido(), StandardCharsets.UTF_8);

		assertThat(archivo.nombre()).isEqualTo("existencias_2026-11-18.csv");
		assertThat(texto).startsWith("﻿\"Código\";\"Producto\";\"Categoría\";\"Existencia\"");
		assertThat(texto).contains("\"7706\";\"Arroz Diana 500 g\";\"Granos\";\"25,5\";\"kg\";\"10\";\"84150\";\"Normal\"\r\n");
		assertThat(texto).contains("\"'=7707\";\"Frijol\";\"Granos\";\"0\";\"und\";\"1\";\"\";\"Agotado\"");
		assertThat(texto).endsWith("\"Total\";\"\";\"\";\"\";\"\";\"\";\"84150\";\"\"\r\n");
	}

	@Test
	void csv_duplicaLasComillasYProtegeLasFormulas() {
		assertThat(Csv.celda("Queso \"doble crema\"")).isEqualTo("Queso \"doble crema\"");
		assertThat(Csv.celda("+57 300")).isEqualTo("'+57 300");
		assertThat(Csv.celda(new BigDecimal("-2"))).isEqualTo("-2");
		assertThat(Csv.celda(LocalDate.of(2026, 11, 9))).isEqualTo("09/11/2026");
		String texto = new String(new Csv().fila("a\"b").archivo("x.csv").contenido(), StandardCharsets.UTF_8);
		assertThat(texto).isEqualTo("﻿\"a\"\"b\"\r\n");
	}

	@Test
	void pagina_partirLaListaEnPaginasDe20() {
		List<Integer> filas = IntStream.range(0, 45).boxed().toList();

		assertThat(ReporteService.pagina(filas, 2).getContent()).containsExactly(40, 41, 42, 43, 44);
		assertThat(ReporteService.pagina(filas, 99).getNumber()).isEqualTo(2);
		assertThat(ReporteService.pagina(List.of(), 0).getTotalPages()).isZero();
		assertThat(ReporteService.leerNumero(" 7,1 ")).isEqualByComparingTo("7.1");
		assertThat(ReporteService.leerNumero("siete")).isNull();
	}

	// ------------------------------------------------------------------ Apoyo

	private static Instant inicio(LocalDate fecha) {
		return fecha.atStartOfDay(TiempoConfig.ZONA_COLOMBIA).toInstant();
	}

	private void entradasYVencidas(LocalDate desde, LocalDate hasta, String entradas, String vencidas) {
		when(movimientoRepository.totalPerecederos(TipoMovimiento.ENTRADA, inicio(desde), inicio(hasta)))
				.thenReturn(entradas == null ? null : new BigDecimal(entradas));
		when(movimientoRepository.totalPerecederos(TipoMovimiento.BAJA_VENCIMIENTO, inicio(desde), inicio(hasta)))
				.thenReturn(vencidas == null ? null : new BigDecimal(vencidas));
	}

	private static BajaReporteDto baja(TipoMovimiento tipo, String cantidad, BigDecimal valor) {
		return new BajaReporteDto(1L, Instant.parse("2026-11-05T15:00:00Z"), tipo, 1L, "Leche", UnidadMedida.UND, 1L,
				"L-1", new BigDecimal(cantidad), valor, "Ana Gómez");
	}

}

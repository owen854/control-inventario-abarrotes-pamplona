package com.tienda.inventario.service;

import static java.time.temporal.TemporalAdjusters.previousOrSame;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.config.FormatoVista;
import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.dto.form.MotivoBaja;
import com.tienda.inventario.dto.vista.AlertaVencimientoDto;
import com.tienda.inventario.dto.vista.BajaReporteDto;
import com.tienda.inventario.dto.vista.ExistenciaValorizadaDto;
import com.tienda.inventario.dto.vista.IndicadorSemanaDto;
import com.tienda.inventario.model.Categoria;
import com.tienda.inventario.model.TipoMovimiento;
import com.tienda.inventario.repository.CategoriaRepository;
import com.tienda.inventario.repository.EventoAgotamientoRepository;
import com.tienda.inventario.repository.MovimientoRepository;
import com.tienda.inventario.repository.ProductoRepository;

import lombok.RequiredArgsConstructor;

/** Reportes de existencias, vencimientos, bajas e indicadores del piloto (RF-24 a RF-27, RF-29). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReporteService {

	public static final List<Integer> RANGOS_VENCIMIENTO = List.of(7, 15, 30, 60);
	public static final int RANGO_VENCIMIENTO_POR_DEFECTO = 15;
	public static final int SEMANAS_POR_DEFECTO = 4;
	public static final int SEMANAS_MAXIMAS = 26;
	public static final BigDecimal META_PV = new BigDecimal("30");
	public static final BigDecimal META_AG = new BigDecimal("40");

	private static final Set<TipoMovimiento> BAJAS = EnumSet.of(TipoMovimiento.BAJA_VENCIMIENTO, TipoMovimiento.BAJA_DANO,
			TipoMovimiento.BAJA_OTRO);
	private static final BigDecimal CIEN = BigDecimal.valueOf(100);
	private static final BigDecimal SIETE = BigDecimal.valueOf(7);

	private final ProductoRepository productoRepository;
	private final CategoriaRepository categoriaRepository;
	private final MovimientoRepository movimientoRepository;
	private final EventoAgotamientoRepository eventoAgotamientoRepository;
	private final AlertaService alertaService;
	private final Clock clock;

	public record ReporteExistencias(Long categoriaId, List<Categoria> categorias, List<ExistenciaValorizadaDto> filas,
			BigDecimal valorTotal) {
	}

	public record ReporteVencimientos(int dias, List<Integer> rangos, List<AlertaVencimientoDto> lotes) {
	}

	public record FiltroBajas(LocalDate desde, LocalDate hasta, MotivoBaja motivo) {
	}

	public record ResumenMotivo(MotivoBaja motivo, long bajas, BigDecimal valor) {
	}

	public record ReporteBajas(FiltroBajas filtro, List<BajaReporteDto> bajas, List<ResumenMotivo> resumen,
			BigDecimal valorTotal) {
	}

	/**
	 * Indicadores por semana y del periodo completo. PV del periodo se consolida (no es el promedio de las semanas) y AG
	 * es episodios ÷ semanas observadas. Si se escribió la línea base: Δ % = (base − piloto) ÷ base × 100, positivo si el
	 * indicador bajó, frente a las metas (−30 % PV, −40 % AG). Con línea base 0 no hay Δ %: se informa la diferencia.
	 */
	public record ReporteIndicadores(LocalDate desde, LocalDate hasta, List<IndicadorSemanaDto> semanas,
			IndicadorSemanaDto periodo, BigDecimal semanasObservadas, BigDecimal ag, BigDecimal basePv,
			BigDecimal baseAg, BigDecimal reduccionPv, BigDecimal reduccionAg) {

		public BigDecimal pv() {
			return periodo.pv();
		}

		public long episodios() {
			return periodo.ag();
		}

		public BigDecimal diferenciaPv() {
			return diferencia(pv(), basePv);
		}

		public BigDecimal diferenciaAg() {
			return diferencia(ag, baseAg);
		}

		public boolean isCumpleMetaPv() {
			return reduccionPv != null && reduccionPv.compareTo(META_PV) >= 0;
		}

		public boolean isCumpleMetaAg() {
			return reduccionAg != null && reduccionAg.compareTo(META_AG) >= 0;
		}

		private static BigDecimal diferencia(BigDecimal piloto, BigDecimal base) {
			return piloto == null || base == null || base.signum() != 0 ? null : piloto.subtract(base);
		}

	}

	// ------------------------------------------------------------------ Existencias (RF-24)

	public ReporteExistencias existencias(Long categoriaId) {
		List<ExistenciaValorizadaDto> filas = productoRepository.existenciasValorizadas(LocalDate.now(clock),
				categoriaId == null ? 0 : categoriaId);
		return new ReporteExistencias(categoriaId, categoriaRepository.findAllByOrderByNombreAsc(), filas,
				sumar(filas.stream().map(ExistenciaValorizadaDto::valor)));
	}

	public Csv.Archivo csvExistencias(Long categoriaId) {
		ReporteExistencias reporte = existencias(categoriaId);
		Csv csv = new Csv().fila("Código", "Producto", "Categoría", "Existencia", "Unidad", "Stock mínimo",
				"Valor estimado (COP)", "Estado");
		reporte.filas().forEach(fila -> csv.fila(fila.codigo(), fila.nombre(), fila.categoria(), fila.existencia(),
				fila.unidad().getAbreviatura(), fila.stockMinimo(), fila.valor(), sinIcono(fila.getEstado().getTexto())));
		csv.fila("Total", "", "", "", "", "", reporte.valorTotal(), "");
		return csv.archivo(nombreArchivo("existencias"));
	}

	// ------------------------------------------------------------------ Próximos a vencer (RF-25)

	public ReporteVencimientos proximosAVencer(Integer dias) {
		int rango = dias != null && RANGOS_VENCIMIENTO.contains(dias) ? dias : RANGO_VENCIMIENTO_POR_DEFECTO;
		return new ReporteVencimientos(rango, RANGOS_VENCIMIENTO, alertaService.lotesQueVencenEn(rango));
	}

	public Csv.Archivo csvProximosAVencer(Integer dias) {
		Csv csv = new Csv().fila("Producto", "Lote", "Vencimiento", "Días", "Cantidad", "Unidad", "Estado");
		proximosAVencer(dias).lotes().forEach(lote -> csv.fila(lote.producto(),
				FormatoVista.textoCodigoLote(lote.codigoLote(), lote.loteId()), lote.fechaVencimiento(), lote.dias(),
				lote.cantidad(), lote.unidad().getAbreviatura(), sinIcono(lote.getTextoEstado())));
		return csv.archivo(nombreArchivo("proximos_a_vencer"));
	}

	// ------------------------------------------------------------------ Bajas (RF-26)

	/** Sin fechas, el reporte va del primer día del mes hasta hoy. */
	public ReporteBajas bajas(LocalDate desde, LocalDate hasta, MotivoBaja motivo) {
		LocalDate fin = hasta == null ? LocalDate.now(clock) : hasta;
		LocalDate inicio = desde == null ? fin.withDayOfMonth(1) : desde;
		if (inicio.isAfter(fin)) {
			LocalDate cambio = inicio;
			inicio = fin;
			fin = cambio;
		}
		Set<TipoMovimiento> tipos = motivo == null ? BAJAS : EnumSet.of(motivo.getTipo());
		List<BajaReporteDto> bajas = movimientoRepository.bajas(inicioDelDia(inicio), inicioDelDia(fin.plusDays(1)), tipos);
		List<ResumenMotivo> resumen = Arrays.stream(MotivoBaja.values())
				.filter(cada -> motivo == null || cada == motivo)
				.map(cada -> {
					List<BajaReporteDto> delMotivo = bajas.stream().filter(baja -> baja.tipo() == cada.getTipo()).toList();
					return new ResumenMotivo(cada, delMotivo.size(), sumar(delMotivo.stream().map(BajaReporteDto::valor)));
				})
				.toList();
		return new ReporteBajas(new FiltroBajas(inicio, fin, motivo), bajas, resumen,
				sumar(bajas.stream().map(BajaReporteDto::valor)));
	}

	public Csv.Archivo csvBajas(LocalDate desde, LocalDate hasta, MotivoBaja motivo) {
		ReporteBajas reporte = bajas(desde, hasta, motivo);
		Csv csv = new Csv().fila("Fecha y hora", "Motivo", "Producto", "Lote", "Cantidad", "Unidad", "Valor (COP)",
				"Usuario");
		reporte.bajas().forEach(baja -> csv.fila(baja.fechaHora(), sinIcono(MotivoBaja.de(baja.tipo()).getTitulo()),
				baja.producto(), FormatoVista.textoCodigoLote(baja.codigoLote(), baja.loteId()), baja.cantidad(),
				baja.unidad().getAbreviatura(), baja.valor(), baja.usuario()));
		csv.fila("Total", "", "", "", "", "", reporte.valorTotal(), "");
		return csv.archivo(nombreArchivo("bajas"));
	}

	// ------------------------------------------------------------------ Indicadores del piloto (RF-29)

	/**
	 * PV y AG por semana (de lunes a domingo en hora de Colombia) y del periodo completo, con las fórmulas del instrumento
	 * de medición (Tabla 7.1 del anteproyecto, REQUISITOS §7). Sin fechas, muestra las últimas 4 semanas; como máximo
	 * 26. Los días futuros no se incluyen: la última semana llega hasta hoy.
	 */
	public ReporteIndicadores indicadores(LocalDate desde, LocalDate hasta, BigDecimal basePv, BigDecimal baseAg) {
		LocalDate hoy = LocalDate.now(clock);
		LocalDate fin = hasta == null || hasta.isAfter(hoy) ? hoy : hasta;
		LocalDate ultimoLunes = fin.with(previousOrSame(DayOfWeek.MONDAY));
		LocalDate primerLunes = (desde == null ? fin.minusWeeks(SEMANAS_POR_DEFECTO - 1L) : desde)
				.with(previousOrSame(DayOfWeek.MONDAY));
		if (primerLunes.isAfter(ultimoLunes)) {
			primerLunes = ultimoLunes;
		}
		if (ChronoUnit.WEEKS.between(primerLunes, ultimoLunes) >= SEMANAS_MAXIMAS) {
			primerLunes = ultimoLunes.minusWeeks(SEMANAS_MAXIMAS - 1L);
		}

		List<Instant> episodios = eventoAgotamientoRepository.iniciosQueCuentanParaAg(inicioDelDia(primerLunes),
				inicioDelDia(fin.plusDays(1)));
		List<IndicadorSemanaDto> semanas = new ArrayList<>();
		for (LocalDate lunes = primerLunes; !lunes.isAfter(ultimoLunes); lunes = lunes.plusWeeks(1)) {
			LocalDate domingo = lunes.plusDays(6);
			semanas.add(indicadoresDe(lunes, domingo.isAfter(fin) ? fin : domingo, episodios));
		}
		IndicadorSemanaDto periodo = indicadoresDe(primerLunes, fin, episodios);

		long dias = ChronoUnit.DAYS.between(primerLunes, fin) + 1;
		BigDecimal semanasObservadas = BigDecimal.valueOf(dias).divide(SIETE, 2, RoundingMode.HALF_UP);
		BigDecimal ag = BigDecimal.valueOf(periodo.ag()).multiply(SIETE).divide(BigDecimal.valueOf(dias), 1,
				RoundingMode.HALF_UP);
		return new ReporteIndicadores(primerLunes, fin, conAlturas(semanas), periodo, semanasObservadas, ag, basePv,
				baseAg, reduccion(periodo.pv(), basePv), reduccion(ag, baseAg));
	}

	public Csv.Archivo csvIndicadores(LocalDate desde, LocalDate hasta, BigDecimal basePv, BigDecimal baseAg) {
		ReporteIndicadores reporte = indicadores(desde, hasta, basePv, baseAg);
		Csv csv = new Csv().fila("Periodo", "Desde", "Hasta", "Vendible al iniciar (perecederos)",
				"Entradas (perecederos)", "Unidades disponibles", "Unidades dadas de baja por vencimiento", "PV (%)",
				"Agotamientos de alta rotación con solicitudes no atendidas", "AG (episodios por semana)");
		reporte.semanas().forEach(semana -> csv.fila("Semana", semana.inicio(), semana.fin(), semana.vendibleInicial(),
				semana.entradas(), semana.unidadesDisponibles(), semana.unidadesVencidas(), semana.pv(), semana.ag(), ""));
		IndicadorSemanaDto periodo = reporte.periodo();
		csv.fila("Periodo completo", periodo.inicio(), periodo.fin(), periodo.vendibleInicial(), periodo.entradas(),
				periodo.unidadesDisponibles(), periodo.unidadesVencidas(), periodo.pv(), periodo.ag(), reporte.ag());
		if (basePv != null || baseAg != null) {
			csv.fila("Línea base", "", "", "", "", "", "", basePv, "", baseAg);
			csv.fila("Reducción Δ (%)", "", "", "", "", "", "", reporte.reduccionPv(), "", reporte.reduccionAg());
		}
		return csv.archivo(nombreArchivo("indicadores_piloto"));
	}

	/** PV y episodios de AG en los días [desde, hasta]. */
	private IndicadorSemanaDto indicadoresDe(LocalDate desde, LocalDate hasta, List<Instant> episodios) {
		Instant inicio = inicioDelDia(desde);
		Instant fin = inicioDelDia(hasta.plusDays(1));
		BigDecimal vendible = valor(movimientoRepository.existenciaVendiblePerecederosAl(inicio, desde));
		BigDecimal entradas = valor(movimientoRepository.totalPerecederos(TipoMovimiento.ENTRADA, inicio, fin));
		BigDecimal vencidas = valor(movimientoRepository.totalPerecederos(TipoMovimiento.BAJA_VENCIMIENTO, inicio, fin));
		long ag = episodios.stream().filter(momento -> !momento.isBefore(inicio) && momento.isBefore(fin)).count();
		return new IndicadorSemanaDto(desde, hasta, vendible, entradas, vencidas,
				porcentajePv(vencidas, vendible.add(entradas)), ag, 0, 0);
	}

	/**
	 * PV (%) = unidades de perecederos dadas de baja por vencimiento ÷ unidades disponibles (vendible al iniciar más
	 * entradas) × 100, con un decimal; null si no hubo unidades disponibles.
	 */
	static BigDecimal porcentajePv(BigDecimal vencidas, BigDecimal disponibles) {
		return disponibles.signum() <= 0 ? null : vencidas.multiply(CIEN).divide(disponibles, 1, RoundingMode.HALF_UP);
	}

	/** Δ % = (línea base − piloto) ÷ línea base × 100, con un decimal; positivo si el indicador bajó. */
	static BigDecimal reduccion(BigDecimal piloto, BigDecimal base) {
		if (piloto == null || base == null || base.signum() <= 0) {
			return null;
		}
		return base.subtract(piloto).multiply(CIEN).divide(base, 1, RoundingMode.HALF_UP);
	}

	// ------------------------------------------------------------------ Apoyo

	/** Página de 20 filas de una lista ya calculada (los reportes necesitan la lista completa para totales y CSV). */
	public static <T> Page<T> pagina(List<T> filas, int pagina) {
		int tamano = InventarioService.TAMANO_PAGINA;
		int ultima = Math.max((filas.size() - 1) / tamano, 0);
		int numero = Math.min(Math.max(pagina, 0), ultima);
		int desde = numero * tamano;
		return new PageImpl<>(filas.subList(desde, Math.min(desde + tamano, filas.size())), PageRequest.of(numero, tamano),
				filas.size());
	}

	/** Número escrito por el usuario (con coma o punto decimal); null si está vacío o no es válido. */
	public static BigDecimal leerNumero(String texto) {
		if (texto == null || !texto.trim().matches("^\\d{1,6}([.,]\\d{1,2})?$")) {
			return null;
		}
		return new BigDecimal(texto.trim().replace(',', '.'));
	}

	private static List<IndicadorSemanaDto> conAlturas(List<IndicadorSemanaDto> semanas) {
		BigDecimal escala = semanas.stream()
				.flatMap(semana -> Stream.of(semana.pv(), BigDecimal.valueOf(semana.ag())))
				.filter(Objects::nonNull)
				.reduce(BigDecimal.ONE, BigDecimal::max);
		return semanas.stream()
				.map(semana -> new IndicadorSemanaDto(semana.inicio(), semana.fin(), semana.vendibleInicial(),
						semana.entradas(), semana.unidadesVencidas(), semana.pv(), semana.ag(),
						altura(semana.pv(), escala), altura(BigDecimal.valueOf(semana.ag()), escala)))
				.toList();
	}

	private static int altura(BigDecimal valor, BigDecimal escala) {
		if (valor == null || valor.signum() <= 0) {
			return 0;
		}
		return Math.max(2, valor.multiply(CIEN).divide(escala, 0, RoundingMode.HALF_UP).intValue());
	}

	private static BigDecimal sumar(Stream<BigDecimal> valores) {
		return valores.filter(Objects::nonNull).reduce(BigDecimal::add).orElse(null);
	}

	private static BigDecimal valor(BigDecimal cantidad) {
		return cantidad == null ? BigDecimal.ZERO : cantidad;
	}

	private static Instant inicioDelDia(LocalDate fecha) {
		return fecha.atStartOfDay(TiempoConfig.ZONA_COLOMBIA).toInstant();
	}

	private static String sinIcono(String texto) {
		return texto.replaceFirst("^[^\\p{L}]+", "");
	}

	private String nombreArchivo(String base) {
		return base + "_" + LocalDate.now(clock) + ".csv";
	}

}

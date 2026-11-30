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
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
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
import com.tienda.inventario.dto.vista.TotalPorTipoDto;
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

	private static final Set<TipoMovimiento> ENTRAN = EnumSet.of(TipoMovimiento.ENTRADA, TipoMovimiento.AJUSTE_POSITIVO);
	private static final Set<TipoMovimiento> BAJAS = EnumSet.of(TipoMovimiento.BAJA_VENCIMIENTO, TipoMovimiento.BAJA_DANO,
			TipoMovimiento.BAJA_OTRO);
	private static final BigDecimal CIEN = BigDecimal.valueOf(100);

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

	/** Indicadores por semana y, si se escribió la línea base, la reducción frente a las metas (−30 % PV, −40 % AG). */
	public record ReporteIndicadores(LocalDate desde, LocalDate hasta, List<IndicadorSemanaDto> semanas,
			BigDecimal promedioPv, BigDecimal promedioAg, BigDecimal basePv, BigDecimal baseAg, BigDecimal reduccionPv,
			BigDecimal reduccionAg) {

		public boolean isCumpleMetaPv() {
			return reduccionPv != null && reduccionPv.compareTo(META_PV) >= 0;
		}

		public boolean isCumpleMetaAg() {
			return reduccionAg != null && reduccionAg.compareTo(META_AG) >= 0;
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
	 * PV y AG por semana, de lunes a domingo en hora de Colombia. Sin fechas, muestra las últimas 4 semanas; como
	 * máximo 26. Las semanas futuras no se incluyen.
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

		Instant inicio = inicioDelDia(primerLunes);
		List<Instant> agotamientos = eventoAgotamientoRepository.iniciosDeAltaRotacion(inicio,
				inicioDelDia(ultimoLunes.plusWeeks(1)));
		BigDecimal existencia = valor(movimientoRepository.existenciaAl(inicio));

		List<IndicadorSemanaDto> semanas = new ArrayList<>();
		for (LocalDate lunes = primerLunes; !lunes.isAfter(ultimoLunes); lunes = lunes.plusWeeks(1)) {
			Instant desdeSemana = inicioDelDia(lunes);
			Instant hastaSemana = inicioDelDia(lunes.plusWeeks(1));
			Map<TipoMovimiento, BigDecimal> totales = new EnumMap<>(TipoMovimiento.class);
			for (TotalPorTipoDto total : movimientoRepository.totalesPorTipo(desdeSemana, hastaSemana)) {
				totales.put(total.tipo(), valor(total.cantidad()));
			}
			BigDecimal entradas = sumarTipos(totales, true);
			BigDecimal salidas = sumarTipos(totales, false);
			BigDecimal disponibles = existencia.add(entradas);
			BigDecimal vencidas = totales.getOrDefault(TipoMovimiento.BAJA_VENCIMIENTO, BigDecimal.ZERO);
			long ag = agotamientos.stream().filter(i -> !i.isBefore(desdeSemana) && i.isBefore(hastaSemana)).count();
			semanas.add(new IndicadorSemanaDto(lunes, lunes.plusDays(6), vencidas, disponibles,
					porcentajePv(vencidas, disponibles), ag, 0, 0));
			existencia = disponibles.subtract(salidas);
		}

		BigDecimal promedioPv = promedio(semanas.stream().map(IndicadorSemanaDto::pv));
		BigDecimal promedioAg = promedio(semanas.stream().map(semana -> BigDecimal.valueOf(semana.ag())));
		return new ReporteIndicadores(primerLunes, fin, conAlturas(semanas), promedioPv, promedioAg, basePv, baseAg,
				reduccion(promedioPv, basePv), reduccion(promedioAg, baseAg));
	}

	public Csv.Archivo csvIndicadores(LocalDate desde, LocalDate hasta, BigDecimal basePv, BigDecimal baseAg) {
		ReporteIndicadores reporte = indicadores(desde, hasta, basePv, baseAg);
		Csv csv = new Csv().fila("Semana desde", "Semana hasta", "Unidades dadas de baja por vencimiento",
				"Unidades disponibles", "PV (%)", "AG");
		reporte.semanas().forEach(semana -> csv.fila(semana.inicio(), semana.fin(), semana.unidadesVencidas(),
				semana.unidadesDisponibles(), semana.pv(), semana.ag()));
		csv.fila("Promedio", "", "", "", reporte.promedioPv(), reporte.promedioAg());
		if (basePv != null || baseAg != null) {
			csv.fila("Línea base", "", "", "", basePv, baseAg);
			csv.fila("Reducción (%)", "", "", "", reporte.reduccionPv(), reporte.reduccionAg());
		}
		return csv.archivo(nombreArchivo("indicadores_piloto"));
	}

	/**
	 * PV (%) = unidades dadas de baja por vencimiento en la semana ÷ unidades disponibles en la semana (existencia al
	 * iniciar más entradas) × 100. Fórmula provisional: debe coincidir con el instrumento 2.2.1 (REQUISITOS §7).
	 */
	static BigDecimal porcentajePv(BigDecimal vencidas, BigDecimal disponibles) {
		return disponibles.signum() <= 0 ? null : vencidas.multiply(CIEN).divide(disponibles, 1, RoundingMode.HALF_UP);
	}

	/** Reducción (%) del promedio del piloto frente a la línea base; positiva si el indicador bajó. */
	static BigDecimal reduccion(BigDecimal promedio, BigDecimal base) {
		if (promedio == null || base == null || base.signum() <= 0) {
			return null;
		}
		return BigDecimal.ONE.subtract(promedio.divide(base, 6, RoundingMode.HALF_UP)).multiply(CIEN)
				.setScale(0, RoundingMode.HALF_UP);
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
				.map(semana -> new IndicadorSemanaDto(semana.inicio(), semana.fin(), semana.unidadesVencidas(),
						semana.unidadesDisponibles(), semana.pv(), semana.ag(), altura(semana.pv(), escala),
						altura(BigDecimal.valueOf(semana.ag()), escala)))
				.toList();
	}

	private static int altura(BigDecimal valor, BigDecimal escala) {
		if (valor == null || valor.signum() <= 0) {
			return 0;
		}
		return Math.max(2, valor.multiply(CIEN).divide(escala, 0, RoundingMode.HALF_UP).intValue());
	}

	private static BigDecimal sumarTipos(Map<TipoMovimiento, BigDecimal> totales, boolean entran) {
		return totales.entrySet().stream()
				.filter(total -> ENTRAN.contains(total.getKey()) == entran)
				.map(Map.Entry::getValue)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	private static BigDecimal promedio(Stream<BigDecimal> valores) {
		List<BigDecimal> presentes = valores.filter(Objects::nonNull).toList();
		return presentes.isEmpty() ? null
				: presentes.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
						.divide(BigDecimal.valueOf(presentes.size()), 1, RoundingMode.HALF_UP);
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

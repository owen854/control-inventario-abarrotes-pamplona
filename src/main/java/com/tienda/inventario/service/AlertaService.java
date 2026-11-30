package com.tienda.inventario.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.dto.vista.AlertaStockDto;
import com.tienda.inventario.dto.vista.AlertaVencimientoDto;
import com.tienda.inventario.dto.vista.EstadoExistencia;
import com.tienda.inventario.dto.vista.LoteVistaDto;
import com.tienda.inventario.dto.vista.PanelInicioDto;
import com.tienda.inventario.model.EstadoLote;
import com.tienda.inventario.model.Lote;
import com.tienda.inventario.model.TipoMovimiento;
import com.tienda.inventario.repository.LoteRepository;
import com.tienda.inventario.repository.MovimientoRepository;
import com.tienda.inventario.repository.ProductoRepository;

import lombok.RequiredArgsConstructor;

/** Alertas de stock (RF-19) y de vencimiento (RF-20), calculadas por consulta; contador (RF-23) y panel (RF-30). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AlertaService {

	static final int LOTES_EN_PANEL = 8;
	static final int MOVIMIENTOS_EN_PANEL = 5;
	static final Instant FIN_DE_LOS_TIEMPOS = Instant.parse("9999-12-31T00:00:00Z");

	private final ProductoRepository productoRepository;
	private final LoteRepository loteRepository;
	private final MovimientoRepository movimientoRepository;
	private final ConfiguracionService configuracionService;
	private final Clock clock;

	public int diasUmbral() {
		return configuracionService.diasAlertaVencimiento();
	}

	/** Productos activos con existencia menor o igual al mínimo (RN-04). Primero los de alta rotación. */
	public List<AlertaStockDto> alertasStock() {
		return productoRepository.existenciasDeActivos(LocalDate.now(clock)).stream()
				.map(AlertaStockDto::desde)
				.filter(alerta -> alerta.estado() != EstadoExistencia.NORMAL)
				.sorted(Comparator.comparing(AlertaStockDto::altaRotacion).reversed()
						.thenComparing(AlertaStockDto::existencia)
						.thenComparing(AlertaStockDto::producto, String.CASE_INSENSITIVE_ORDER))
				.toList();
	}

	/** Lotes con existencia que vencen dentro del umbral (RN-05) o ya vencieron y esperan su baja. */
	public List<AlertaVencimientoDto> alertasVencimiento() {
		return lotesQueVencenEn(diasUmbral());
	}

	/** Lotes con existencia que vencen en los próximos {@code dias} días o ya vencieron (RF-20, RF-25). */
	public List<AlertaVencimientoDto> lotesQueVencenEn(int dias) {
		LocalDate hoy = LocalDate.now(clock);
		return loteRepository.lotesParaAlertaDeVencimiento(hoy.plusDays(dias)).stream()
				.map(lote -> alerta(lote, hoy))
				.toList();
	}

	public long contarAlertas() {
		return alertasStock().size() + alertasVencimiento().size();
	}

	/** Pantalla de alertas: pestaña "stock" o "vencimiento" y filtro opcional desde los indicadores del inicio. */
	public record VistaAlertas(String pestana, String filtro, String textoFiltro, int diasUmbral, int totalStock,
			int totalVencimiento, List<AlertaStockDto> stock, List<AlertaVencimientoDto> vencimiento) {
	}

	public VistaAlertas vistaAlertas(String pestana, String filtro) {
		int umbral = diasUmbral();
		List<AlertaStockDto> stock = alertasStock();
		List<AlertaVencimientoDto> vencimiento = alertasVencimiento();
		String pestanaElegida = "vencimiento".equals(pestana) ? "vencimiento" : "stock";
		String textoFiltro = switch (filtro == null ? "" : filtro) {
			case "agotados" -> "Agotados";
			case "bajo" -> "Bajo mínimo";
			case "proximos" -> "Vencen en " + umbral + " días o menos";
			case "vencidos" -> "Vencidos con existencia";
			default -> null;
		};
		List<AlertaStockDto> stockFiltrado = switch (filtro == null ? "" : filtro) {
			case "agotados" -> stock.stream().filter(AlertaStockDto::isAgotado).toList();
			case "bajo" -> stock.stream().filter(alerta -> !alerta.isAgotado()).toList();
			default -> stock;
		};
		List<AlertaVencimientoDto> vencimientoFiltrado = switch (filtro == null ? "" : filtro) {
			case "proximos" -> vencimiento.stream().filter(alerta -> !alerta.isVencido()).toList();
			case "vencidos" -> vencimiento.stream().filter(AlertaVencimientoDto::isVencido).toList();
			default -> vencimiento;
		};
		return new VistaAlertas(pestanaElegida, textoFiltro == null ? "" : filtro, textoFiltro, umbral, stock.size(),
				vencimiento.size(), stockFiltrado, vencimientoFiltrado);
	}

	public PanelInicioDto panelInicio() {
		List<AlertaStockDto> stock = alertasStock();
		List<AlertaVencimientoDto> vencimiento = alertasVencimiento();
		long agotados = stock.stream().filter(AlertaStockDto::isAgotado).count();
		long vencidos = vencimiento.stream().filter(AlertaVencimientoDto::isVencido).count();
		List<AlertaVencimientoDto> vencenPronto = vencimiento.stream()
				.filter(alerta -> !alerta.isVencido())
				.limit(LOTES_EN_PANEL)
				.toList();
		return new PanelInicioDto(agotados, stock.size() - agotados, vencimiento.size() - vencidos, vencidos,
				diasUmbral(), vencenPronto,
				movimientoRepository.historial(Instant.EPOCH, FIN_DE_LOS_TIEMPOS, 0, 0,
						EnumSet.allOf(TipoMovimiento.class), PageRequest.of(0, MOVIMIENTOS_EN_PANEL)).getContent());
	}

	static AlertaVencimientoDto alerta(Lote lote, LocalDate hoy) {
		long dias = ChronoUnit.DAYS.between(hoy, lote.getFechaVencimiento());
		LoteVistaDto.Estado estado = lote.getEstado() == EstadoLote.VENCIDO || dias < 0
				? LoteVistaDto.Estado.VENCIDO
				: LoteVistaDto.Estado.PROXIMO;
		return new AlertaVencimientoDto(lote.getId(), lote.getProducto().getId(), lote.getProducto().getNombre(),
				lote.getProducto().getUnidadMedida(), lote.getCodigoLote(), lote.getFechaVencimiento(),
				lote.getCantidadActual(), dias, estado);
	}

}

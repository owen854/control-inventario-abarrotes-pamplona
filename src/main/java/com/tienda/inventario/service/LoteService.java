package com.tienda.inventario.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.dto.vista.LoteVistaDto;
import com.tienda.inventario.model.EstadoLote;
import com.tienda.inventario.model.Lote;
import com.tienda.inventario.repository.LoteRepository;

import lombok.RequiredArgsConstructor;

/** Lotes de un producto en orden FEFO con su estado de vencimiento (RF-11). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LoteService {

	static final int LOTES_EN_CERO_PARA_AJUSTE = 10;

	private final LoteRepository loteRepository;
	private final ConfiguracionService configuracionService;
	private final Clock clock;

	public List<LoteVistaDto> lotesConExistencia(Long productoId) {
		LocalDate hoy = LocalDate.now(clock);
		int umbral = configuracionService.diasAlertaVencimiento();
		List<LoteVistaDto> resultado = new ArrayList<>();
		boolean primeroAsignado = false;
		for (Lote lote : loteRepository.lotesConExistenciaEnOrdenFefo(productoId)) {
			boolean primeroFefo = !primeroAsignado && estado(lote, dias(hoy, lote), umbral) != LoteVistaDto.Estado.VENCIDO;
			primeroAsignado |= primeroFefo;
			resultado.add(vista(lote, hoy, umbral, primeroFefo));
		}
		return resultado;
	}

	/** Lotes que un conteo físico puede ajustar (RF-18): los que tienen existencia y los más recientes ya en cero. */
	public List<LoteVistaDto> lotesParaAjuste(Long productoId) {
		LocalDate hoy = LocalDate.now(clock);
		int umbral = configuracionService.diasAlertaVencimiento();
		List<LoteVistaDto> resultado = new ArrayList<>(lotesConExistencia(productoId));
		for (Lote lote : loteRepository.lotesSinExistenciaRecientes(productoId, PageRequest.of(0, LOTES_EN_CERO_PARA_AJUSTE))) {
			resultado.add(vista(lote, hoy, umbral, false));
		}
		return resultado;
	}

	private static LoteVistaDto vista(Lote lote, LocalDate hoy, int umbral, boolean primeroFefo) {
		Long dias = dias(hoy, lote);
		return new LoteVistaDto(lote.getId(), lote.getCodigoLote(), lote.getFechaVencimiento(), dias,
				lote.getCantidadActual(), estado(lote, dias, umbral), primeroFefo);
	}

	private static Long dias(LocalDate hoy, Lote lote) {
		return lote.getFechaVencimiento() == null ? null : ChronoUnit.DAYS.between(hoy, lote.getFechaVencimiento());
	}

	public long lotesSinExistencia(Long productoId) {
		return loteRepository.contarLotesSinExistencia(productoId);
	}

	/** Tarea diaria (RF-22): pasa a VENCIDO los lotes vigentes con fecha anterior a hoy. */
	@Transactional
	public int marcarVencidos(LocalDate hoy) {
		return loteRepository.marcarVencidos(hoy);
	}

	/** Estado de un lote a la fecha de hoy, con el umbral configurado. */
	public LoteVistaDto.Estado estadoHoy(Lote lote) {
		return estado(lote, dias(LocalDate.now(clock), lote), configuracionService.diasAlertaVencimiento());
	}

	/** Vencido si la tarea diaria ya lo marcó o si su fecha ya pasó; próximo si vence dentro del umbral (RN-05). */
	static LoteVistaDto.Estado estado(Lote lote, Long dias, int umbral) {
		if (lote.getEstado() == EstadoLote.VENCIDO || (dias != null && dias < 0)) {
			return LoteVistaDto.Estado.VENCIDO;
		}
		if (dias != null && dias <= umbral) {
			return LoteVistaDto.Estado.PROXIMO;
		}
		return LoteVistaDto.Estado.VIGENTE;
	}

}

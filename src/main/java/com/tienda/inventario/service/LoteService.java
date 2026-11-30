package com.tienda.inventario.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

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

	private final LoteRepository loteRepository;
	private final ConfiguracionService configuracionService;
	private final Clock clock;

	public List<LoteVistaDto> lotesConExistencia(Long productoId) {
		LocalDate hoy = LocalDate.now(clock);
		int umbral = configuracionService.diasAlertaVencimiento();
		List<LoteVistaDto> resultado = new ArrayList<>();
		boolean primeroAsignado = false;
		for (Lote lote : loteRepository.lotesConExistenciaEnOrdenFefo(productoId)) {
			Long dias = lote.getFechaVencimiento() == null ? null
					: ChronoUnit.DAYS.between(hoy, lote.getFechaVencimiento());
			LoteVistaDto.Estado estado = estado(lote, dias, umbral);
			boolean primeroFefo = !primeroAsignado && estado != LoteVistaDto.Estado.VENCIDO;
			primeroAsignado |= primeroFefo;
			resultado.add(new LoteVistaDto(lote.getId(), lote.getCodigoLote(), lote.getFechaVencimiento(), dias,
					lote.getCantidadActual(), estado, primeroFefo));
		}
		return resultado;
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
		LocalDate hoy = LocalDate.now(clock);
		Long dias = lote.getFechaVencimiento() == null ? null : ChronoUnit.DAYS.between(hoy, lote.getFechaVencimiento());
		return estado(lote, dias, configuracionService.diasAlertaVencimiento());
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

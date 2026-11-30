package com.tienda.inventario.service;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.exception.CampoInvalidoException;
import com.tienda.inventario.model.EstadoLote;
import com.tienda.inventario.model.ParametroSistema;
import com.tienda.inventario.repository.LoteRepository;
import com.tienda.inventario.repository.ParametroSistemaRepository;

import lombok.RequiredArgsConstructor;

/** Parámetros configurables (RF-21). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConfiguracionService {

	static final String DIAS_ALERTA_VENCIMIENTO = "dias_alerta_vencimiento";
	static final int DIAS_ALERTA_POR_DEFECTO = 7;
	static final int DIAS_ALERTA_MINIMO = 1;
	static final int DIAS_ALERTA_MAXIMO = 60;

	private final ParametroSistemaRepository parametroSistemaRepository;
	private final LoteRepository loteRepository;
	private final Clock clock;

	/** Cuántos lotes con existencia vencen dentro de los días indicados (sin contar los ya vencidos). */
	public long lotesProximosAVencer(int dias) {
		LocalDate hoy = LocalDate.now(clock);
		return loteRepository.lotesParaAlertaDeVencimiento(hoy.plusDays(dias)).stream()
				.filter(lote -> lote.getEstado() != EstadoLote.VENCIDO && !lote.getFechaVencimiento().isBefore(hoy))
				.count();
	}

	public int diasAlertaVencimiento() {
		return parametroSistemaRepository.findById(DIAS_ALERTA_VENCIMIENTO)
				.map(parametro -> Integer.parseInt(parametro.getValor().trim()))
				.orElse(DIAS_ALERTA_POR_DEFECTO);
	}

	@Transactional
	public void guardarDiasAlertaVencimiento(int dias) {
		if (dias < DIAS_ALERTA_MINIMO || dias > DIAS_ALERTA_MAXIMO) {
			throw new CampoInvalidoException("diasAlertaVencimiento", "Escribe un número entero entre 1 y 60.");
		}
		ParametroSistema parametro = parametroSistemaRepository.findById(DIAS_ALERTA_VENCIMIENTO).orElseGet(() -> {
			ParametroSistema nuevo = new ParametroSistema();
			nuevo.setClave(DIAS_ALERTA_VENCIMIENTO);
			nuevo.setDescripcion("Días de anticipación para las alertas de vencimiento (RF-21).");
			return nuevo;
		});
		parametro.setValor(String.valueOf(dias));
		parametroSistemaRepository.save(parametro);
	}

}

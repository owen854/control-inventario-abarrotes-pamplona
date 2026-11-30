package com.tienda.inventario.scheduler;

import java.time.Clock;
import java.time.LocalDate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.tienda.inventario.service.LoteService;

import lombok.RequiredArgsConstructor;

/**
 * Tarea diaria (RF-22): a las 00:05 de Colombia pasa a VENCIDO los lotes vigentes cuya fecha ya pasó, para que
 * no se vendan (RN-03). También corre al arrancar, por si la aplicación estaba apagada a esa hora.
 */
@Component
@RequiredArgsConstructor
public class LoteVencimientoJob {

	private static final Logger log = LoggerFactory.getLogger(LoteVencimientoJob.class);

	private final LoteService loteService;
	private final Clock clock;

	@Scheduled(cron = "0 5 0 * * *", zone = "America/Bogota")
	public void marcarLotesVencidos() {
		int marcados = loteService.marcarVencidos(LocalDate.now(clock));
		if (marcados > 0) {
			log.info("Tarea diaria: {} lote(s) pasaron a VENCIDO.", marcados);
		}
	}

	@EventListener(ApplicationReadyEvent.class)
	public void alArrancar() {
		marcarLotesVencidos();
	}

}

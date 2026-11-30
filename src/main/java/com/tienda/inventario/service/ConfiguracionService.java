package com.tienda.inventario.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.repository.ParametroSistemaRepository;

import lombok.RequiredArgsConstructor;

/** Parámetros configurables (RF-21). Por ahora solo se leen; la pantalla para editarlos llega en el Sprint 3. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConfiguracionService {

	static final String DIAS_ALERTA_VENCIMIENTO = "dias_alerta_vencimiento";
	static final int DIAS_ALERTA_POR_DEFECTO = 7;

	private final ParametroSistemaRepository parametroSistemaRepository;

	public int diasAlertaVencimiento() {
		return parametroSistemaRepository.findById(DIAS_ALERTA_VENCIMIENTO)
				.map(parametro -> Integer.parseInt(parametro.getValor().trim()))
				.orElse(DIAS_ALERTA_POR_DEFECTO);
	}

}

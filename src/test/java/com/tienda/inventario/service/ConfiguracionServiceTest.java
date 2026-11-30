package com.tienda.inventario.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tienda.inventario.exception.CampoInvalidoException;
import com.tienda.inventario.model.ParametroSistema;
import com.tienda.inventario.repository.ParametroSistemaRepository;

@ExtendWith(MockitoExtension.class)
class ConfiguracionServiceTest {

	@Mock
	private ParametroSistemaRepository parametroSistemaRepository;

	@InjectMocks
	private ConfiguracionService servicio;

	@Test
	void diasAlertaVencimiento_sinParametro_usaSiete() {
		when(parametroSistemaRepository.findById("dias_alerta_vencimiento")).thenReturn(Optional.empty());

		assertThat(servicio.diasAlertaVencimiento()).isEqualTo(7);
	}

	@ParameterizedTest
	@ValueSource(ints = { 1, 7, 60 })
	void guardarDiasAlertaVencimiento_aceptaDeUnoASesenta(int dias) {
		ParametroSistema parametro = new ParametroSistema();
		parametro.setClave("dias_alerta_vencimiento");
		parametro.setValor("7");
		when(parametroSistemaRepository.findById("dias_alerta_vencimiento")).thenReturn(Optional.of(parametro));

		servicio.guardarDiasAlertaVencimiento(dias);

		ArgumentCaptor<ParametroSistema> guardado = ArgumentCaptor.forClass(ParametroSistema.class);
		verify(parametroSistemaRepository).save(guardado.capture());
		assertThat(guardado.getValue().getValor()).isEqualTo(String.valueOf(dias));
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, 61, -3 })
	void guardarDiasAlertaVencimiento_fueraDeRango_esRechazado(int dias) {
		assertThatThrownBy(() -> servicio.guardarDiasAlertaVencimiento(dias))
				.isInstanceOf(CampoInvalidoException.class)
				.hasMessage("Escribe un número entero entre 1 y 60.");
		verify(parametroSistemaRepository, never()).save(any());
	}

	@Test
	void guardarDiasAlertaVencimiento_sinParametro_loCrea() {
		when(parametroSistemaRepository.findById("dias_alerta_vencimiento")).thenReturn(Optional.empty());

		servicio.guardarDiasAlertaVencimiento(10);

		ArgumentCaptor<ParametroSistema> guardado = ArgumentCaptor.forClass(ParametroSistema.class);
		verify(parametroSistemaRepository).save(guardado.capture());
		assertThat(guardado.getValue().getClave()).isEqualTo("dias_alerta_vencimiento");
		assertThat(guardado.getValue().getValor()).isEqualTo("10");
	}

}

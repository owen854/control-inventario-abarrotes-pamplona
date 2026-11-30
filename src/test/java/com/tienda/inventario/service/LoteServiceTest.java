package com.tienda.inventario.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.dto.vista.LoteVistaDto;
import com.tienda.inventario.model.EstadoLote;
import com.tienda.inventario.model.Lote;
import com.tienda.inventario.repository.LoteRepository;

@ExtendWith(MockitoExtension.class)
class LoteServiceTest {

	/** Lunes 09/11/2026, 10:00 a. m. en Bogotá (la fecha del prototipo). */
	private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-09T15:00:00Z"), TiempoConfig.ZONA_COLOMBIA);
	private static final LocalDate HOY = LocalDate.of(2026, 11, 9);

	@Mock
	private LoteRepository loteRepository;

	@Mock
	private ConfiguracionService configuracionService;

	private LoteService servicio;

	@BeforeEach
	void crearServicio() {
		servicio = new LoteService(loteRepository, configuracionService, RELOJ);
	}

	@Test
	void lotesConExistencia_clasificaSegunElUmbralDeVencimiento() {
		when(configuracionService.diasAlertaVencimiento()).thenReturn(7);
		when(loteRepository.lotesConExistenciaEnOrdenFefo(1L)).thenReturn(List.of(
				lote(1L, HOY, EstadoLote.VIGENTE),
				lote(2L, HOY.plusDays(7), EstadoLote.VIGENTE),
				lote(3L, HOY.plusDays(8), EstadoLote.VIGENTE),
				lote(4L, null, EstadoLote.VIGENTE)));

		List<LoteVistaDto> lotes = servicio.lotesConExistencia(1L);

		assertThat(lotes).extracting(LoteVistaDto::estado).containsExactly(
				LoteVistaDto.Estado.PROXIMO, LoteVistaDto.Estado.PROXIMO,
				LoteVistaDto.Estado.VIGENTE, LoteVistaDto.Estado.VIGENTE);
		assertThat(lotes).extracting(LoteVistaDto::getTextoEstado).containsExactly(
				"⚠️ Vence hoy", "⚠️ Vence en 7 días", "✅ Vigente", "✅ Vigente");
		assertThat(lotes.get(3).getTextoDias()).isEqualTo("—");
	}

	@Test
	void lotesConExistencia_marcaVencidoAunqueLaTareaDiariaNoHayaCorrido() {
		when(configuracionService.diasAlertaVencimiento()).thenReturn(7);
		when(loteRepository.lotesConExistenciaEnOrdenFefo(1L)).thenReturn(List.of(
				lote(1L, HOY.minusDays(1), EstadoLote.VIGENTE)));

		LoteVistaDto lote = servicio.lotesConExistencia(1L).get(0);

		assertThat(lote.estado()).isEqualTo(LoteVistaDto.Estado.VENCIDO);
		assertThat(lote.getTextoDias()).isEqualTo("Venció hace 1 día");
		assertThat(lote.primeroFefo()).isFalse();
	}

	@Test
	void lotesConExistencia_elPrimeroFefoEsElPrimeroQueNoEstaVencido() {
		when(configuracionService.diasAlertaVencimiento()).thenReturn(7);
		when(loteRepository.lotesConExistenciaEnOrdenFefo(1L)).thenReturn(List.of(
				lote(1L, HOY.minusDays(2), EstadoLote.VENCIDO),
				lote(2L, HOY.plusDays(1), EstadoLote.VIGENTE),
				lote(3L, HOY.plusDays(6), EstadoLote.VIGENTE)));

		List<LoteVistaDto> lotes = servicio.lotesConExistencia(1L);

		assertThat(lotes).extracting(LoteVistaDto::primeroFefo).containsExactly(false, true, false);
		assertThat(lotes.get(1).getTextoEstado()).isEqualTo("⚠️ Vence mañana");
	}

	@Test
	void lotesParaAjuste_agregaDespuesDeLosLotesConExistenciaLosRecientesEnCero() {
		when(configuracionService.diasAlertaVencimiento()).thenReturn(7);
		when(loteRepository.lotesConExistenciaEnOrdenFefo(1L)).thenReturn(List.of(lote(1L, HOY.plusDays(20), EstadoLote.VIGENTE)));
		Lote agotado = lote(2L, HOY.plusDays(3), EstadoLote.AGOTADO);
		ReflectionTestUtils.setField(agotado, "cantidadActual", BigDecimal.ZERO);
		when(loteRepository.lotesSinExistenciaRecientes(1L, PageRequest.of(0, LoteService.LOTES_EN_CERO_PARA_AJUSTE)))
				.thenReturn(List.of(agotado));

		List<LoteVistaDto> lotes = servicio.lotesParaAjuste(1L);

		assertThat(lotes).extracting(LoteVistaDto::id).containsExactly(1L, 2L);
		assertThat(lotes).extracting(LoteVistaDto::primeroFefo).containsExactly(true, false);
		assertThat(lotes.get(1).cantidad()).isEqualByComparingTo("0");
	}

	@Test
	void marcarVencidos_llamaALaFuncionDeLaBaseConLaFechaDeHoy() {
		when(loteRepository.marcarVencidos(HOY)).thenReturn(2);

		assertThat(servicio.marcarVencidos(HOY)).isEqualTo(2);
	}

	private static Lote lote(Long id, LocalDate vence, EstadoLote estado) {
		Lote lote = new Lote();
		lote.setId(id);
		lote.setFechaVencimiento(vence);
		lote.setEstado(estado);
		lote.setCantidadInicial(BigDecimal.TEN);
		return lote;
	}

}

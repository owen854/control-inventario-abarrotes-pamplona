package com.tienda.inventario.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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
import org.springframework.data.domain.Page;

import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.dto.vista.AlertaStockDto;
import com.tienda.inventario.dto.vista.AlertaVencimientoDto;
import com.tienda.inventario.dto.vista.EstadoExistencia;
import com.tienda.inventario.dto.vista.ExistenciaProductoDto;
import com.tienda.inventario.dto.vista.LoteVistaDto;
import com.tienda.inventario.dto.vista.PanelInicioDto;
import com.tienda.inventario.model.EstadoLote;
import com.tienda.inventario.model.Lote;
import com.tienda.inventario.model.Producto;
import com.tienda.inventario.model.UnidadMedida;
import com.tienda.inventario.repository.LoteRepository;
import com.tienda.inventario.repository.MovimientoRepository;
import com.tienda.inventario.repository.ProductoRepository;

@ExtendWith(MockitoExtension.class)
class AlertaServiceTest {

	private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-09T15:00:00Z"), TiempoConfig.ZONA_COLOMBIA);
	private static final LocalDate HOY = LocalDate.of(2026, 11, 9);

	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private LoteRepository loteRepository;
	@Mock
	private MovimientoRepository movimientoRepository;
	@Mock
	private ConfiguracionService configuracionService;

	private AlertaService servicio;

	@BeforeEach
	void crearServicio() {
		servicio = new AlertaService(productoRepository, loteRepository, movimientoRepository, configuracionService, RELOJ);
	}

	@Test
	void alertasStock_incluyeElBordeDelMinimoYOrdenaAltaRotacionPrimero() {
		when(productoRepository.existenciasDeActivos(HOY)).thenReturn(List.of(
				existencia(1L, "Queso", false, "3", "3"),
				existencia(2L, "Pan tajado", true, "0", "6"),
				existencia(3L, "Leche", true, "12.01", "12"),
				existencia(4L, "Café", true, "4", "4")));

		List<AlertaStockDto> alertas = servicio.alertasStock();

		assertThat(alertas).extracting(AlertaStockDto::producto).containsExactly("Pan tajado", "Café", "Queso");
		assertThat(alertas).extracting(AlertaStockDto::estado)
				.containsExactly(EstadoExistencia.AGOTADO, EstadoExistencia.BAJO, EstadoExistencia.BAJO);
	}

	@Test
	void alertasVencimiento_consultaHastaElUmbralYMarcaLosVencidos() {
		when(configuracionService.diasAlertaVencimiento()).thenReturn(7);
		when(loteRepository.lotesParaAlertaDeVencimiento(HOY.plusDays(7))).thenReturn(List.of(
				lote(1L, HOY.minusDays(1), EstadoLote.VENCIDO),
				lote(2L, HOY.minusDays(1), EstadoLote.VIGENTE),
				lote(3L, HOY, EstadoLote.VIGENTE),
				lote(4L, HOY.plusDays(7), EstadoLote.VIGENTE)));

		List<AlertaVencimientoDto> alertas = servicio.alertasVencimiento();

		assertThat(alertas).extracting(AlertaVencimientoDto::estado).containsExactly(
				LoteVistaDto.Estado.VENCIDO, LoteVistaDto.Estado.VENCIDO,
				LoteVistaDto.Estado.PROXIMO, LoteVistaDto.Estado.PROXIMO);
		assertThat(alertas).extracting(AlertaVencimientoDto::getTextoEstado).containsExactly(
				"⛔ Vencido", "⛔ Vencido", "⚠️ Vence hoy", "⚠️ Vence en 7 días");
	}

	@Test
	@SuppressWarnings("unchecked")
	void panelInicio_cuentaCadaTipoDeAlerta() {
		when(configuracionService.diasAlertaVencimiento()).thenReturn(7);
		when(productoRepository.existenciasDeActivos(HOY)).thenReturn(List.of(
				existencia(1L, "Pan", true, "0", "6"),
				existencia(2L, "Queso", false, "1", "3"),
				existencia(3L, "Arroz", true, "22", "10")));
		when(loteRepository.lotesParaAlertaDeVencimiento(HOY.plusDays(7))).thenReturn(List.of(
				lote(1L, HOY.minusDays(1), EstadoLote.VENCIDO),
				lote(2L, HOY.plusDays(2), EstadoLote.VIGENTE)));
		when(movimientoRepository.historial(any(), any(), anyLong(), anyLong(), any(), any())).thenReturn(Page.empty());

		PanelInicioDto panel = servicio.panelInicio();

		assertThat(panel.agotados()).isEqualTo(1);
		assertThat(panel.bajoMinimo()).isEqualTo(1);
		assertThat(panel.proximos()).isEqualTo(1);
		assertThat(panel.vencidos()).isEqualTo(1);
		assertThat(panel.vencenPronto()).extracting(AlertaVencimientoDto::loteId).containsExactly(2L);
	}

	private static ExistenciaProductoDto existencia(Long id, String nombre, boolean alta, String existencia, String minimo) {
		return new ExistenciaProductoDto(id, "C" + id, nombre, "Categoría", UnidadMedida.UND, new BigDecimal(minimo), alta,
				true, new BigDecimal(existencia));
	}

	private static Lote lote(Long id, LocalDate vence, EstadoLote estado) {
		Producto producto = new Producto();
		producto.setId(10L + id);
		producto.setNombre("Producto " + id);
		producto.setUnidadMedida(UnidadMedida.UND);
		Lote lote = InventarioServiceTest.lote(id, "L-" + id, vence, "2");
		lote.setProducto(producto);
		lote.setEstado(estado);
		return lote;
	}

}

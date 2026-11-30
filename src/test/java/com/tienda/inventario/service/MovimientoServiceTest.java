package com.tienda.inventario.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.dto.form.AjusteForm;
import com.tienda.inventario.dto.form.BajaForm;
import com.tienda.inventario.dto.form.EntradaForm;
import com.tienda.inventario.dto.form.MotivoBaja;
import com.tienda.inventario.dto.form.VentaForm;
import com.tienda.inventario.dto.vista.LoteVistaDto;
import com.tienda.inventario.exception.ExistenciaInsuficienteException;
import com.tienda.inventario.exception.ValidacionException;
import com.tienda.inventario.model.Lote;
import com.tienda.inventario.model.Movimiento;
import com.tienda.inventario.model.Producto;
import com.tienda.inventario.model.TipoMovimiento;
import com.tienda.inventario.model.UnidadMedida;
import com.tienda.inventario.model.Usuario;
import com.tienda.inventario.repository.LoteRepository;
import com.tienda.inventario.repository.MovimientoRepository;
import com.tienda.inventario.repository.ProductoRepository;
import com.tienda.inventario.repository.ProveedorRepository;
import com.tienda.inventario.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class MovimientoServiceTest {

	private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-09T15:00:00Z"), TiempoConfig.ZONA_COLOMBIA);
	private static final LocalDate HOY = LocalDate.of(2026, 11, 9);

	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private ProveedorRepository proveedorRepository;
	@Mock
	private LoteRepository loteRepository;
	@Mock
	private MovimientoRepository movimientoRepository;
	@Mock
	private UsuarioRepository usuarioRepository;
	@Mock
	private InventarioService inventarioService;
	@Mock
	private LoteService loteService;

	private MovimientoService servicio;
	private Producto leche;

	@BeforeEach
	void crearServicio() {
		servicio = new MovimientoService(productoRepository, proveedorRepository, loteRepository,
				movimientoRepository, usuarioRepository, inventarioService, loteService, RELOJ);
		leche = new Producto();
		leche.setId(1L);
		leche.setNombre("Leche entera 1 L");
		leche.setUnidadMedida(UnidadMedida.UND);
		leche.setPerecedero(true);
		lenient().when(productoRepository.findById(1L)).thenReturn(Optional.of(leche));
		lenient().when(productoRepository.getReferenceById(1L)).thenReturn(leche);
		lenient().when(usuarioRepository.getReferenceById(anyLong())).thenAnswer(invocacion -> {
			Usuario usuario = new Usuario();
			usuario.setId(invocacion.getArgument(0));
			return usuario;
		});
	}

	// ------------------------------------------------------------------ Entradas

	@Test
	void validarEntrada_deProductoPerecedero_exigeFechaDeVencimiento() {
		Map<String, String> errores = servicio.validarEntrada(entrada(1L, "24", null));

		assertThat(errores).containsEntry("fechaVencimiento",
				"La fecha de vencimiento es obligatoria para productos perecederos.");
	}

	@Test
	void validarEntrada_reportaTodosLosErroresALaVez() {
		Map<String, String> errores = servicio.validarEntrada(entrada(1L, "0", HOY.minusDays(1)));

		assertThat(errores)
				.containsEntry("cantidad", "Escribe una cantidad mayor que 0.")
				.containsEntry("fechaVencimiento", "La fecha de vencimiento no puede ser anterior a hoy.");
	}

	@Test
	void validarEntrada_deProductoNoPerecederoOConVencimientoHoy_esValida() {
		assertThat(servicio.validarEntrada(entrada(1L, "12", HOY))).isEmpty();
		leche.setPerecedero(false);
		assertThat(servicio.validarEntrada(entrada(1L, "50", null))).isEmpty();
	}

	@Test
	void registrarEntrada_creaElLoteYSuMovimientoDeEntrada() {
		when(loteRepository.save(any(Lote.class))).thenAnswer(invocacion -> {
			Lote lote = invocacion.getArgument(0);
			lote.setId(40L);
			return lote;
		});
		EntradaForm form = entrada(1L, "22,5", HOY.plusDays(10));
		form.setCostoUnitario("3.400");

		MovimientoService.EntradaRegistrada registrada = servicio.registrarEntrada(form, 7L);

		ArgumentCaptor<Lote> lote = ArgumentCaptor.forClass(Lote.class);
		verify(loteRepository).save(lote.capture());
		assertThat(lote.getValue().getCantidadInicial()).isEqualByComparingTo("22.5");
		assertThat(lote.getValue().getCostoUnitario()).isEqualByComparingTo("3400");
		assertThat(lote.getValue().getFechaIngreso()).isEqualTo(Instant.now(RELOJ));
		Movimiento movimiento = movimientoGuardado();
		assertThat(movimiento.getTipo()).isEqualTo(TipoMovimiento.ENTRADA);
		assertThat(movimiento.getCantidad()).isEqualByComparingTo("22.5");
		assertThat(movimiento.getUsuario().getId()).isEqualTo(7L);
		assertThat(registrada.loteId()).isEqualTo(40L);
	}

	// ------------------------------------------------------------------ Ventas

	@Test
	void registrarVenta_creaUnMovimientoPorLoteConLaMismaReferencia() {
		Lote primero = InventarioServiceTest.lote(1L, "L-0311", HOY.plusDays(1), "5");
		Lote segundo = InventarioServiceTest.lote(2L, "L-0318", HOY.plusDays(6), "8");
		when(loteRepository.bloquearLotesVendiblesEnOrdenFefo(1L, HOY)).thenReturn(List.of(primero, segundo));
		when(loteRepository.getReferenceById(1L)).thenReturn(primero);
		when(loteRepository.getReferenceById(2L)).thenReturn(segundo);

		MovimientoService.VentaRegistrada venta = servicio.registrarVenta(venta(1L, "7"), 2L);

		ArgumentCaptor<Movimiento> movimientos = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository, times(2)).saveAndFlush(movimientos.capture());
		assertThat(movimientos.getAllValues()).extracting(Movimiento::getLote).containsExactly(primero, segundo);
		assertThat(movimientos.getAllValues()).extracting(Movimiento::getCantidad)
				.usingElementComparator(BigDecimal::compareTo)
				.containsExactly(new BigDecimal("5"), new BigDecimal("2"));
		assertThat(movimientos.getAllValues()).extracting(Movimiento::getTipo).containsOnly(TipoMovimiento.SALIDA_VENTA);
		assertThat(movimientos.getAllValues()).extracting(Movimiento::getReferencia).doesNotContainNull()
				.containsOnly(movimientos.getAllValues().get(0).getReferencia());
		assertThat(venta.agotado()).isFalse();
	}

	@Test
	void registrarVenta_queDejaElProductoEnCero_loInforma() {
		Lote unico = InventarioServiceTest.lote(1L, "L-0311", HOY.plusDays(1), "5");
		when(loteRepository.bloquearLotesVendiblesEnOrdenFefo(1L, HOY)).thenReturn(List.of(unico));
		when(loteRepository.getReferenceById(1L)).thenReturn(unico);

		assertThat(servicio.registrarVenta(venta(1L, "5"), 2L).agotado()).isTrue();
	}

	@Test
	void registrarVenta_mayorQueLaExistencia_esRechazadaSinGuardarNada() {
		when(loteRepository.bloquearLotesVendiblesEnOrdenFefo(1L, HOY))
				.thenReturn(List.of(InventarioServiceTest.lote(1L, "L-0311", HOY, "5")));

		assertThatThrownBy(() -> servicio.registrarVenta(venta(1L, "6"), 2L))
				.isInstanceOf(ExistenciaInsuficienteException.class)
				.extracting("disponible").asInstanceOf(InstanceOfAssertFactories.BIG_DECIMAL).isEqualByComparingTo("5");
		verify(movimientoRepository, never()).saveAndFlush(any());
	}

	// ------------------------------------------------------------------ Bajas

	@Test
	void validarBaja_deLoteVencido_soloAdmiteVencimiento() {
		Lote vencido = loteDeLeche(5L, HOY.minusDays(1), "3");
		when(loteRepository.buscarConProducto(5L)).thenReturn(Optional.of(vencido));
		when(loteService.estadoHoy(vencido)).thenReturn(LoteVistaDto.Estado.VENCIDO);

		Map<String, String> errores = servicio.validarBaja(baja(5L, MotivoBaja.DANO, "3", null));

		assertThat(errores).containsEntry("motivo", "Un lote vencido solo puede darse de baja por vencimiento.");
	}

	@Test
	void validarBaja_porMasDeLoQueTieneElLote_informaElMaximo() {
		Lote lote = loteDeLeche(5L, HOY.plusDays(4), "3");
		when(loteRepository.buscarConProducto(5L)).thenReturn(Optional.of(lote));
		when(loteService.estadoHoy(lote)).thenReturn(LoteVistaDto.Estado.PROXIMO);

		Map<String, String> errores = servicio.validarBaja(baja(5L, MotivoBaja.DANO, "4", null));

		assertThat(errores).containsEntry("cantidad", "El lote solo tiene 3 und.");
	}

	@Test
	void validarBaja_conMotivoOtroSinObservacion_laPide() {
		Lote lote = loteDeLeche(5L, HOY.plusDays(4), "3");
		when(loteRepository.buscarConProducto(5L)).thenReturn(Optional.of(lote));
		when(loteService.estadoHoy(lote)).thenReturn(LoteVistaDto.Estado.PROXIMO);

		assertThat(servicio.validarBaja(baja(5L, MotivoBaja.OTRO, "1", "  ")))
				.containsEntry("observacion", "Describe el motivo de la baja.");
	}

	@Test
	void registrarBaja_guardaElMovimientoDelMotivoElegido() {
		Lote vencido = loteDeLeche(5L, HOY.minusDays(1), "3");
		when(loteRepository.buscarConProducto(5L)).thenReturn(Optional.of(vencido));

		MovimientoService.BajaRegistrada registrada = servicio.registrarBaja(baja(5L, MotivoBaja.VENCIMIENTO, "3", null), 2L);

		Movimiento movimiento = movimientoGuardado();
		assertThat(movimiento.getTipo()).isEqualTo(TipoMovimiento.BAJA_VENCIMIENTO);
		assertThat(movimiento.getLote()).isSameAs(vencido);
		assertThat(registrada.cantidad()).isEqualByComparingTo("3");
	}

	@Test
	void registrarBaja_incompleta_reportaTodosLosCamposFaltantes() {
		BajaForm vacia = new BajaForm();

		assertThatThrownBy(() -> servicio.registrarBaja(vacia, 2L))
				.isInstanceOf(ValidacionException.class)
				.extracting("errores").asInstanceOf(InstanceOfAssertFactories.MAP)
				.containsKeys("productoId", "loteId", "motivo", "cantidad");
	}

	// ------------------------------------------------------------------ Ajustes (RF-18)

	@Test
	void registrarAjuste_conMenosDeLoQueDiceElSistema_registraUnAjusteNegativoPorLaDiferencia() {
		Lote lote = loteDeLeche(5L, HOY.plusDays(10), "12");
		when(loteRepository.buscarConProducto(5L)).thenReturn(Optional.of(lote));
		when(loteService.estadoHoy(lote)).thenReturn(LoteVistaDto.Estado.VIGENTE);

		MovimientoService.AjusteRegistrado ajuste = servicio.registrarAjuste(ajuste(5L, "12.00", "10", " Conteo del sábado "), 2L);

		verify(loteRepository).bloquearConProducto(5L);
		Movimiento movimiento = movimientoGuardado();
		assertThat(movimiento.getTipo()).isEqualTo(TipoMovimiento.AJUSTE_NEGATIVO);
		assertThat(movimiento.getCantidad()).isEqualByComparingTo("2");
		assertThat(movimiento.getObservacion()).isEqualTo("Conteo del sábado");
		assertThat(movimiento.getMovimientoOrigen()).isNull();
		assertThat(ajuste.existenciaLote()).isEqualByComparingTo("10");
	}

	@Test
	void registrarAjuste_desdeElHistorial_referenciaElMovimientoQueCorrige() {
		Lote lote = loteDeLeche(5L, HOY.plusDays(10), "0");
		when(loteRepository.buscarConProducto(5L)).thenReturn(Optional.of(lote));
		Movimiento venta = new Movimiento();
		venta.setId(40L);
		venta.setLote(lote);
		when(movimientoRepository.buscarConLote(40L)).thenReturn(Optional.of(venta));
		when(movimientoRepository.getReferenceById(40L)).thenReturn(venta);
		AjusteForm form = ajuste(5L, "0", "1,5", "La venta se registró de más");
		form.setMovimientoOrigenId(40L);

		MovimientoService.AjusteRegistrado ajuste = servicio.registrarAjuste(form, 2L);

		Movimiento movimiento = movimientoGuardado();
		assertThat(movimiento.getTipo()).isEqualTo(TipoMovimiento.AJUSTE_POSITIVO);
		assertThat(movimiento.getCantidad()).isEqualByComparingTo("1.5");
		assertThat(movimiento.getMovimientoOrigen()).isSameAs(venta);
		assertThat(ajuste.tipo()).isEqualTo(TipoMovimiento.AJUSTE_POSITIVO);
	}

	@Test
	void validarAjuste_rechazaConteosQueNoSonUnAjusteValido() {
		Lote lote = loteDeLeche(5L, HOY.plusDays(10), "12");
		when(loteRepository.buscarConProducto(5L)).thenReturn(Optional.of(lote));
		Lote vencido = loteDeLeche(6L, HOY.minusDays(1), "4");
		when(loteRepository.buscarConProducto(6L)).thenReturn(Optional.of(vencido));
		when(loteService.estadoHoy(vencido)).thenReturn(LoteVistaDto.Estado.VENCIDO);

		assertThat(servicio.validarAjuste(ajuste(5L, "12", "12", "Conteo")))
				.containsEntry("cantidadContada", "La cantidad contada es igual a la del sistema: no hay nada que ajustar.");
		assertThat(servicio.validarAjuste(ajuste(5L, "13", "10", "Conteo")))
				.containsEntry("cantidadContada", "La existencia del lote cambió mientras contabas: ahora tiene 12 und. Revisa el conteo.");
		assertThat(servicio.validarAjuste(ajuste(6L, "4", "1", "Conteo")))
				.containsEntry("cantidadContada", "El lote está vencido: las unidades que faltan se registran como baja por vencimiento.");
		assertThat(servicio.validarAjuste(ajuste(6L, "4", "5", "Conteo"))).isEmpty();
	}

	@Test
	void validarAjuste_conMovimientoDeOtroLote_pideElLoteCorrecto() {
		Lote lote = loteDeLeche(5L, HOY.plusDays(10), "12");
		when(loteRepository.buscarConProducto(5L)).thenReturn(Optional.of(lote));
		Movimiento deOtroLote = new Movimiento();
		deOtroLote.setLote(loteDeLeche(9L, HOY.plusDays(3), "1"));
		when(movimientoRepository.buscarConLote(40L)).thenReturn(Optional.of(deOtroLote));
		AjusteForm form = ajuste(5L, "12", "11", "Conteo");
		form.setMovimientoOrigenId(40L);

		assertThat(servicio.validarAjuste(form)).containsEntry("loteId", "Elige el lote del movimiento que corriges.");
	}

	@Test
	void registrarAjuste_incompleto_reportaTodosLosCamposFaltantes() {
		assertThatThrownBy(() -> servicio.registrarAjuste(new AjusteForm(), 2L))
				.isInstanceOf(ValidacionException.class)
				.extracting("errores").asInstanceOf(InstanceOfAssertFactories.MAP)
				.containsKeys("productoId", "loteId", "cantidadContada", "motivo");
		verify(movimientoRepository, never()).saveAndFlush(any());
	}

	// ------------------------------------------------------------------ Apoyo

	private static AjusteForm ajuste(Long loteId, String sistema, String contada, String motivo) {
		AjusteForm form = new AjusteForm();
		form.setProductoId(1L);
		form.setLoteId(loteId);
		form.setCantidadSistema(sistema);
		form.setCantidadContada(contada);
		form.setMotivo(motivo);
		return form;
	}

	private Movimiento movimientoGuardado() {
		ArgumentCaptor<Movimiento> movimiento = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).saveAndFlush(movimiento.capture());
		return movimiento.getValue();
	}

	private Lote loteDeLeche(Long id, LocalDate vence, String cantidad) {
		Lote lote = InventarioServiceTest.lote(id, "L-" + id, vence, cantidad);
		lote.setProducto(leche);
		return lote;
	}

	private static EntradaForm entrada(Long productoId, String cantidad, LocalDate vence) {
		EntradaForm form = new EntradaForm();
		form.setProductoId(productoId);
		form.setCantidad(cantidad);
		form.setFechaVencimiento(vence);
		return form;
	}

	private static VentaForm venta(Long productoId, String cantidad) {
		VentaForm form = new VentaForm();
		form.setProductoId(productoId);
		form.setCantidad(cantidad);
		return form;
	}

	private static BajaForm baja(Long loteId, MotivoBaja motivo, String cantidad, String observacion) {
		BajaForm form = new BajaForm();
		form.setProductoId(1L);
		form.setLoteId(loteId);
		form.setMotivo(motivo);
		form.setCantidad(cantidad);
		form.setObservacion(observacion);
		return form;
	}

}

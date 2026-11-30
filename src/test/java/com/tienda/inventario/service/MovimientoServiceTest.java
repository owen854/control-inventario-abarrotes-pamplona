package com.tienda.inventario.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.dto.form.EntradaForm;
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

	private MovimientoService servicio;
	private Producto leche;

	@BeforeEach
	void crearServicio() {
		servicio = new MovimientoService(productoRepository, proveedorRepository, loteRepository,
				movimientoRepository, usuarioRepository, RELOJ);
		leche = new Producto();
		leche.setId(1L);
		leche.setNombre("Leche entera 1 L");
		leche.setUnidadMedida(UnidadMedida.UND);
		leche.setPerecedero(true);
		lenient().when(productoRepository.findById(1L)).thenReturn(Optional.of(leche));
		lenient().when(productoRepository.getReferenceById(1L)).thenReturn(leche);
	}

	@Test
	void validarEntrada_deProductoPerecedero_exigeFechaDeVencimiento() {
		Map<String, String> errores = servicio.validarEntrada(entrada(1L, "24", null));

		assertThat(errores).containsEntry("fechaVencimiento",
				"La fecha de vencimiento es obligatoria para productos perecederos.");
	}

	@Test
	void validarEntrada_deProductoNoPerecedero_permiteOmitirLaFecha() {
		leche.setPerecedero(false);

		assertThat(servicio.validarEntrada(entrada(1L, "50", null))).isEmpty();
	}

	@Test
	void validarEntrada_reportaTodosLosErroresALaVez() {
		Map<String, String> errores = servicio.validarEntrada(entrada(1L, "0", HOY.minusDays(1)));

		assertThat(errores)
				.containsEntry("cantidad", "Escribe una cantidad mayor que 0.")
				.containsEntry("fechaVencimiento", "La fecha de vencimiento no puede ser anterior a hoy.");
	}

	@Test
	void validarEntrada_conVencimientoHoy_esValida() {
		assertThat(servicio.validarEntrada(entrada(1L, "12", HOY))).isEmpty();
	}

	@Test
	void validarEntrada_deProductoInactivo_esRechazada() {
		leche.setActivo(false);

		assertThat(servicio.validarEntrada(entrada(1L, "12", HOY.plusDays(5))))
				.containsEntry("productoId", "Selecciona un producto.");
	}

	@Test
	void registrarEntrada_creaElLoteYSuMovimientoDeEntrada() {
		Usuario operador = new Usuario();
		operador.setId(7L);
		when(usuarioRepository.getReferenceById(7L)).thenReturn(operador);
		when(loteRepository.save(any(Lote.class))).thenAnswer(invocacion -> {
			Lote lote = invocacion.getArgument(0);
			lote.setId(40L);
			return lote;
		});
		EntradaForm form = entrada(1L, "22,5", HOY.plusDays(10));
		form.setCodigoLote("  ");
		form.setCostoUnitario("3.400");

		MovimientoService.EntradaRegistrada registrada = servicio.registrarEntrada(form, 7L);

		ArgumentCaptor<Lote> lote = ArgumentCaptor.forClass(Lote.class);
		verify(loteRepository).save(lote.capture());
		assertThat(lote.getValue().getCantidadInicial()).isEqualByComparingTo("22.5");
		assertThat(lote.getValue().getCodigoLote()).isNull();
		assertThat(lote.getValue().getCostoUnitario()).isEqualByComparingTo("3400");
		assertThat(lote.getValue().getFechaIngreso()).isEqualTo(Instant.now(RELOJ));

		ArgumentCaptor<Movimiento> movimiento = ArgumentCaptor.forClass(Movimiento.class);
		verify(movimientoRepository).save(movimiento.capture());
		assertThat(movimiento.getValue().getTipo()).isEqualTo(TipoMovimiento.ENTRADA);
		assertThat(movimiento.getValue().getCantidad()).isEqualByComparingTo("22.5");
		assertThat(movimiento.getValue().getUsuario()).isSameAs(operador);
		assertThat(movimiento.getValue().getReferencia()).isNotNull();

		assertThat(registrada.loteId()).isEqualTo(40L);
		assertThat(registrada.producto()).isEqualTo("Leche entera 1 L");
		assertThat(registrada.cantidad()).isEqualByComparingTo(new BigDecimal("22.5"));
	}

	@Test
	void registrarEntrada_conErrores_noGuardaNada() {
		assertThatThrownBy(() -> servicio.registrarEntrada(entrada(1L, "12", null), 7L))
				.isInstanceOf(ValidacionException.class)
				.extracting("errores").asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP)
				.containsKey("fechaVencimiento");
		verify(loteRepository, never()).save(any());
		verify(movimientoRepository, never()).save(any());
	}

	private static EntradaForm entrada(Long productoId, String cantidad, LocalDate vence) {
		EntradaForm form = new EntradaForm();
		form.setProductoId(productoId);
		form.setCantidad(cantidad);
		form.setFechaVencimiento(vence);
		return form;
	}

}

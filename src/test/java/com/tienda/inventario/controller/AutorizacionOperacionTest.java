package com.tienda.inventario.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.tienda.inventario.config.FormatoVista;
import com.tienda.inventario.config.SecurityConfig;
import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.dto.form.AjusteForm;
import com.tienda.inventario.dto.form.BajaForm;
import com.tienda.inventario.dto.vista.AlertaStockDto;
import com.tienda.inventario.dto.vista.AlertaVencimientoDto;
import com.tienda.inventario.dto.vista.AsignacionFefoDto;
import com.tienda.inventario.dto.vista.EstadoExistencia;
import com.tienda.inventario.dto.vista.ExistenciaProductoDto;
import com.tienda.inventario.dto.vista.LoteVistaDto;
import com.tienda.inventario.dto.vista.MovimientoVistaDto;
import com.tienda.inventario.dto.vista.OpcionProductoDto;
import com.tienda.inventario.dto.vista.PanelInicioDto;
import com.tienda.inventario.dto.vista.PlanSalidaDto;
import com.tienda.inventario.exception.NegocioException;
import com.tienda.inventario.model.Producto;
import com.tienda.inventario.model.Rol;
import com.tienda.inventario.model.TipoMovimiento;
import com.tienda.inventario.model.UnidadMedida;
import com.tienda.inventario.model.Usuario;
import com.tienda.inventario.security.UsuarioAutenticado;
import com.tienda.inventario.service.AgotamientoService;
import com.tienda.inventario.service.AlertaService;
import com.tienda.inventario.service.ConfiguracionService;
import com.tienda.inventario.service.MovimientoService;

/**
 * Ventas, bajas, alertas, historial, inicio y configuración: cada pantalla se muestra con datos para atrapar
 * errores de plantilla, y la configuración es solo del ADMIN.
 */
@WebMvcTest({ MovimientoController.class, AlertaController.class, ConfiguracionController.class, DashboardController.class })
@Import({ SecurityConfig.class, TiempoConfig.class, FormatoVista.class })
class AutorizacionOperacionTest {

	private static final LocalDate HOY = LocalDate.of(2026, 11, 9);

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private MovimientoService movimientoService;
	@MockitoBean
	private AlertaService alertaService;
	@MockitoBean
	private AgotamientoService agotamientoService;
	@MockitoBean
	private ConfiguracionService configuracionService;
	@MockitoBean
	private UserDetailsService userDetailsService;

	@BeforeEach
	void prepararDatos() {
		ExistenciaProductoDto leche = new ExistenciaProductoDto(1L, "7701", "Leche entera 1 L", "Lácteos", UnidadMedida.UND,
				new BigDecimal("12"), true, true, new BigDecimal("25"));
		PlanSalidaDto plan = new PlanSalidaDto(List.of(new AsignacionFefoDto(3L, "L-0311", HOY.plusDays(1), new BigDecimal("3"))),
				new BigDecimal("25"), BigDecimal.ZERO);
		when(movimientoService.prepararVenta(any(), any(), any()))
				.thenReturn(new MovimientoService.VistaVenta("", List.of(leche), null, null, null, null));
		when(movimientoService.prepararVenta(any(), any(Long.class), any()))
				.thenReturn(new MovimientoService.VistaVenta("", List.of(), leche, "3", plan, null));

		Producto producto = new Producto();
		producto.setId(1L);
		producto.setNombre("Leche entera 1 L");
		producto.setUnidadMedida(UnidadMedida.UND);
		MovimientoService.OpcionesBaja opcionesBaja = new MovimientoService.OpcionesBaja(List.of(producto),
				List.of(new LoteVistaDto(3L, "L-0311", HOY.minusDays(1), -1L, new BigDecimal("5"), LoteVistaDto.Estado.VENCIDO, false)),
				UnidadMedida.UND);
		BajaForm baja = new BajaForm();
		baja.setProductoId(1L);
		when(movimientoService.prepararBaja(any(), any())).thenReturn(new MovimientoService.VistaBaja(baja, opcionesBaja, true));
		when(movimientoService.opcionesBaja(any())).thenReturn(opcionesBaja);

		MovimientoVistaDto venta = new MovimientoVistaDto(9L, Instant.parse("2026-11-09T13:12:00Z"), TipoMovimiento.SALIDA_VENTA,
				1L, "Leche entera 1 L", UnidadMedida.UND, 3L, "L-0311", new BigDecimal("2"), "Ana Gómez", null);
		when(movimientoService.historial(any(), anyInt())).thenReturn(new PageImpl<>(List.of(venta)));

		MovimientoService.OpcionesAjuste opcionesAjuste = new MovimientoService.OpcionesAjuste(
				List.of(new OpcionProductoDto(1L, "Leche entera 1 L", "7701", UnidadMedida.UND, true, null)),
				List.of(new LoteVistaDto(3L, "L-0311", HOY.plusDays(4), 4L, new BigDecimal("12"), LoteVistaDto.Estado.PROXIMO, true),
						new LoteVistaDto(4L, "L-0290", HOY.plusDays(2), 2L, BigDecimal.ZERO, LoteVistaDto.Estado.PROXIMO, false)),
				UnidadMedida.UND);
		AjusteForm ajuste = new AjusteForm();
		ajuste.setProductoId(1L);
		ajuste.setLoteId(3L);
		ajuste.setMovimientoOrigenId(9L);
		when(movimientoService.prepararAjuste(any(), any(), any()))
				.thenReturn(new MovimientoService.VistaAjuste(ajuste, opcionesAjuste, venta));
		when(movimientoService.opcionesAjuste(any())).thenReturn(opcionesAjuste);
		when(movimientoService.opcionesHistorial()).thenReturn(new MovimientoService.OpcionesHistorial(List.of(producto),
				List.of(), List.of(TipoMovimiento.values())));

		AlertaStockDto pan = new AlertaStockDto(2L, "Pan tajado 500 g", true, UnidadMedida.UND, BigDecimal.ZERO,
				new BigDecimal("6"), EstadoExistencia.AGOTADO);
		AlertaVencimientoDto queso = new AlertaVencimientoDto(5L, 3L, "Queso campesino 500 g", UnidadMedida.UND, "L-1020",
				HOY.minusDays(1), BigDecimal.ONE, -1, LoteVistaDto.Estado.VENCIDO);
		when(alertaService.vistaAlertas(any(), any())).thenReturn(new AlertaService.VistaAlertas("vencimiento", "", null, 7,
				1, 1, List.of(pan), List.of(queso)));
		when(alertaService.panelInicio()).thenReturn(new PanelInicioDto(1, 0, 0, 1, 7, List.of(queso), List.of(venta)));
		when(alertaService.contarAlertas()).thenReturn(4L);

		when(configuracionService.diasAlertaVencimiento()).thenReturn(7);
		when(configuracionService.lotesProximosAVencer(7)).thenReturn(2L);
	}

	@ParameterizedTest
	@ValueSource(strings = { "/", "/movimientos", "/movimientos/venta", "/movimientos/venta?producto=1",
			"/movimientos/baja", "/alertas", "/alertas?tab=vencimiento&f=vencidos" })
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void operador_usaLasPantallasDeOperacion(String ruta) throws Exception {
		mockMvc.perform(get(ruta)).andExpect(status().isOk());
	}

	@Test
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void venta_muestraComoSeDescuentaPorFefo() throws Exception {
		mockMvc.perform(get("/movimientos/venta").param("producto", "1"))
				.andExpect(content().string(containsString("3. Así se descontará")))
				.andExpect(content().string(containsString("Sale primero")))
				.andExpect(content().string(containsString("Confirmar venta · 3 und")));
	}

	@Test
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void menu_muestraElContadorDeAlertasYOcultaConfiguracionAlOperador() throws Exception {
		mockMvc.perform(get("/alertas"))
				.andExpect(content().string(containsString("class=\"contador-alertas\"")))
				.andExpect(content().string(containsString("🗑️ Registrar baja")))
				.andExpect(content().string(not(containsString("/configuracion"))));
	}

	@Test
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void alertasDeStock_registranQueUnClientePidioUnProductoAgotado() throws Exception {
		AlertaStockDto pan = new AlertaStockDto(2L, "Pan tajado 500 g", true, UnidadMedida.UND, BigDecimal.ZERO,
				new BigDecimal("6"), EstadoExistencia.AGOTADO);
		when(alertaService.vistaAlertas(any(), any())).thenReturn(new AlertaService.VistaAlertas("stock", "agotados",
				"Agotados", 7, 1, 0, List.of(pan), List.of()));
		when(agotamientoService.solicitudesPorProducto()).thenReturn(Map.of(2L, 3));
		when(agotamientoService.registrarSolicitudNoAtendida(2L))
				.thenReturn(new AgotamientoService.SolicitudRegistrada("Pan tajado 500 g", 4));
		when(agotamientoService.registrarSolicitudNoAtendida(1L))
				.thenThrow(new NegocioException("Leche entera 1 L no está agotado: solo se registran solicitudes de productos sin existencia."));

		mockMvc.perform(get("/alertas").param("tab", "stock").param("f", "agotados"))
				.andExpect(content().string(containsString("🙋 3 sin atender")))
				.andExpect(content().string(containsString("🙋 Un cliente lo pidió")));
		mockMvc.perform(post("/alertas/solicitudes").with(csrf()).param("productoId", "2").param("f", "agotados"))
				.andExpect(redirectedUrl("/alertas?tab=stock&f=agotados"))
				.andExpect(flash().attribute("mensajeExito",
						"Solicitud no atendida registrada: Pan tajado 500 g (4 solicitudes en este agotamiento)."));
		mockMvc.perform(post("/alertas/solicitudes").with(csrf()).param("productoId", "1"))
				.andExpect(redirectedUrl("/alertas?tab=stock"))
				.andExpect(flash().attribute("mensajeError",
						"Leche entera 1 L no está agotado: solo se registran solicitudes de productos sin existencia."));
		mockMvc.perform(post("/alertas/solicitudes").param("productoId", "2")).andExpect(status().isForbidden());
	}

	@Test
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void ventaSinProducto_vuelveConElError() throws Exception {
		mockMvc.perform(post("/movimientos/venta").with(csrf()))
				.andExpect(redirectedUrl("/movimientos/venta"))
				.andExpect(flash().attributeExists("mensajeError"));
	}

	@Test
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void bajaIncompleta_muestraLosErroresDelPrototipo() throws Exception {
		mockMvc.perform(post("/movimientos/baja").with(csrf()).param("productoId", "1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Selecciona el lote.")))
				.andExpect(content().string(containsString("Elige el motivo de la baja.")));
	}

	@Test
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void operador_noRegistraAjustesNiVeElEnlaceParaCorregir() throws Exception {
		mockMvc.perform(get("/movimientos/ajustes")).andExpect(status().isForbidden());
		mockMvc.perform(post("/movimientos/ajustes").with(csrf()).param("productoId", "1")).andExpect(status().isForbidden());
		mockMvc.perform(get("/movimientos"))
				.andExpect(content().string(not(containsString("/movimientos/ajustes"))));
	}

	@Test
	@WithMockUser(username = "lperez", roles = "ADMIN")
	void administrador_corrigeUnMovimientoDesdeElHistorial() throws Exception {
		mockMvc.perform(get("/movimientos"))
				.andExpect(content().string(containsString("/movimientos/ajustes?movimiento=9")));
		mockMvc.perform(get("/movimientos/ajustes").param("movimiento", "9"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Corriges el movimiento")))
				.andExpect(content().string(containsString("en el sistema <span>12 und</span>")))
				.andExpect(content().string(containsString("Sin existencia")))
				.andExpect(content().string(containsString("⚖️</span>Ajustes de inventario")));
	}

	@Test
	@WithMockUser(username = "lperez", roles = "ADMIN")
	void ajusteIncompleto_muestraLosErrores() throws Exception {
		mockMvc.perform(post("/movimientos/ajustes").with(csrf()).param("productoId", "1").param("cantidadContada", "-2"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Selecciona el lote.")))
				.andExpect(content().string(containsString("Escribe un número mayor o igual a 0, con máximo 2 decimales.")))
				.andExpect(content().string(containsString("Escribe el motivo del ajuste.")));
		verify(movimientoService, never()).registrarAjuste(any(), any());
	}

	@Test
	void ajusteRegistrado_vuelveConElResumen() throws Exception {
		when(movimientoService.registrarAjuste(any(), any())).thenReturn(new MovimientoService.AjusteRegistrado(
				"Leche entera 1 L", UnidadMedida.UND, TipoMovimiento.AJUSTE_NEGATIVO, new BigDecimal("2"), 3L, "L-0311",
				new BigDecimal("10")));

		mockMvc.perform(post("/movimientos/ajustes").with(csrf()).with(user(administrador()))
						.param("productoId", "1").param("loteId", "3").param("cantidadSistema", "12")
						.param("cantidadContada", "10").param("motivo", "Conteo del sábado"))
				.andExpect(redirectedUrl("/movimientos/ajustes"))
				.andExpect(flash().attribute("ajusteRegistrado",
						"Ajuste registrado: −2 und en Leche entera 1 L (lote L-0311). El lote queda con 10 und."));
	}

	@Test
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void operador_noEntraALaConfiguracion() throws Exception {
		mockMvc.perform(get("/configuracion")).andExpect(status().isForbidden());
		mockMvc.perform(post("/configuracion").with(csrf()).param("diasAlertaVencimiento", "10"))
				.andExpect(status().isForbidden());
	}

	@Test
	@WithMockUser(username = "lperez", roles = "ADMIN")
	void administrador_guardaElUmbral() throws Exception {
		mockMvc.perform(get("/configuracion"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Con el valor actual")));
		mockMvc.perform(post("/configuracion").with(csrf()).param("diasAlertaVencimiento", "10"))
				.andExpect(redirectedUrl("/configuracion"))
				.andExpect(flash().attribute("mensajeExito", "Configuración guardada: alertas con 10 días de anticipación"));
		verify(configuracionService).guardarDiasAlertaVencimiento(10);
	}

	@Test
	@WithMockUser(username = "lperez", roles = "ADMIN")
	void administrador_umbralFueraDeRango_muestraElError() throws Exception {
		mockMvc.perform(post("/configuracion").with(csrf()).param("diasAlertaVencimiento", "0"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Escribe un número entero entre 1 y 60.")));
	}

	private static UsuarioAutenticado administrador() {
		Usuario usuario = new Usuario();
		usuario.setId(9L);
		usuario.setUsername("lperez");
		usuario.setNombreCompleto("Luis Pérez");
		usuario.setPasswordHash("x");
		usuario.setRol(Rol.ADMIN);
		usuario.setDebeCambiarClave(false);
		return new UsuarioAutenticado(usuario);
	}

}

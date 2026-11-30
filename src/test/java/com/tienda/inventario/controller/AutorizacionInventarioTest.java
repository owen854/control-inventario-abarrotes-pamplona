package com.tienda.inventario.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.tienda.inventario.config.FormatoVista;
import com.tienda.inventario.config.SecurityConfig;
import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.dto.vista.ExistenciaProductoDto;
import com.tienda.inventario.dto.vista.OpcionProductoDto;
import com.tienda.inventario.dto.vista.ProductoDetalleDto;
import com.tienda.inventario.model.UnidadMedida;
import com.tienda.inventario.service.InventarioService;
import com.tienda.inventario.service.MovimientoService;
import com.tienda.inventario.service.ProductoService;

/** Productos, existencias y entradas: consultar y registrar entradas es de ambos perfiles; el catálogo, del ADMIN. */
@WebMvcTest({ ProductoController.class, ExistenciaController.class, MovimientoController.class })
@Import({ SecurityConfig.class, TiempoConfig.class, FormatoVista.class })
class AutorizacionInventarioTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private ProductoService productoService;
	@MockitoBean
	private InventarioService inventarioService;
	@MockitoBean
	private MovimientoService movimientoService;
	@MockitoBean
	private UserDetailsService userDetailsService;

	@BeforeEach
	void prepararDatos() {
		Page<ExistenciaProductoDto> leche = new PageImpl<>(List.of(new ExistenciaProductoDto(1L, "7701",
				"Leche entera 1 L", "Lácteos", UnidadMedida.UND, new BigDecimal("12"), true, true, new BigDecimal("18"))));
		when(productoService.listar(any(), any(), anyBoolean(), anyInt())).thenReturn(leche);
		when(inventarioService.existencias(any(), any(), anyBoolean(), anyInt())).thenReturn(leche);
		when(movimientoService.opcionesEntrada()).thenReturn(new MovimientoService.OpcionesEntrada(
				List.of(new OpcionProductoDto(1L, "Leche entera 1 L", "7701", UnidadMedida.UND, true, null)), List.of()));
		when(productoService.detalle(1L)).thenReturn(new ProductoDetalleDto(1L, "7701", "Leche entera 1 L", "Lácteos",
				null, UnidadMedida.UND, new BigDecimal("12"), true, true, null, true, new BigDecimal("18"), List.of(), 0));
	}

	@ParameterizedTest
	@ValueSource(strings = { "/productos", "/productos/1", "/existencias", "/movimientos/entrada" })
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void operador_consultaYRegistraEntradas(String ruta) throws Exception {
		mockMvc.perform(get(ruta)).andExpect(status().isOk());
	}

	@Test
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void operador_envioDeEntradaIncompleta_muestraLosErrores() throws Exception {
		mockMvc.perform(post("/movimientos/entrada").with(csrf()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Selecciona un producto.")))
				.andExpect(content().string(containsString("Escribe una cantidad mayor que 0.")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "/productos/nuevo", "/productos/1/editar" })
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void operador_noAbreLosFormulariosDelCatalogo(String ruta) throws Exception {
		mockMvc.perform(get(ruta)).andExpect(status().isForbidden());
	}

	@ParameterizedTest
	@ValueSource(strings = { "/productos", "/productos/1", "/productos/1/activar", "/productos/1/desactivar" })
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void operador_noModificaElCatalogo(String ruta) throws Exception {
		mockMvc.perform(post(ruta).with(csrf())).andExpect(status().isForbidden());
	}

	@Test
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void operador_noVeLasAccionesDelCatalogo() throws Exception {
		mockMvc.perform(get("/productos"))
				.andExpect(content().string(containsString("Leche entera 1 L")))
				.andExpect(content().string(not(containsString("Nuevo producto"))))
				.andExpect(content().string(not(containsString("/productos/1/editar"))));
	}

	@Test
	@WithMockUser(username = "lperez", roles = "ADMIN")
	void administrador_veLasAccionesYAbreElFormulario() throws Exception {
		mockMvc.perform(get("/productos"))
				.andExpect(content().string(containsString("Nuevo producto")))
				.andExpect(content().string(containsString("/productos/1/editar")));
		mockMvc.perform(get("/productos/nuevo")).andExpect(status().isOk());
	}

	@Test
	void sinSesion_redirigeAlLogin() throws Exception {
		mockMvc.perform(get("/existencias")).andExpect(redirectedUrl("/login"));
	}

}

package com.tienda.inventario.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.tienda.inventario.config.FormatoVista;
import com.tienda.inventario.config.SecurityConfig;
import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.dto.vista.PanelInicioDto;
import com.tienda.inventario.service.AlertaService;

@WebMvcTest(DashboardController.class)
@Import({ SecurityConfig.class, FormatoVista.class, DashboardControllerTest.RelojFijo.class })
class DashboardControllerTest {

	@TestConfiguration
	static class RelojFijo {

		@Bean
		Clock relojFijo() {
			// Sábado 21/11/2026, 10:00 a. m. en Bogotá
			return Clock.fixed(Instant.parse("2026-11-21T15:00:00Z"), TiempoConfig.ZONA_COLOMBIA);
		}

	}

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private UserDetailsService userDetailsService;

	@MockitoBean
	private AlertaService alertaService;

	@BeforeEach
	void panelVacio() {
		when(alertaService.panelInicio()).thenReturn(new PanelInicioDto(0, 0, 0, 0, 7, List.of(), List.of()));
	}

	@Test
	void inicio_sinSesion_redirigeAlLogin() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login"));
	}

	@Test
	@WithMockUser(username = "admin-prueba", roles = "ADMIN")
	void inicio_conSesion_muestraElResumenDelDiaYElMenuDeAdministracion() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().isOk())
				.andExpect(view().name("dashboard/index"))
				.andExpect(content().string(containsString("Resumen del día · sábado 21/11/2026")))
				.andExpect(content().string(containsString("admin-prueba")))
				.andExpect(content().string(containsString("Administrador")))
				.andExpect(content().string(containsString(">Usuarios<")));
	}

	@Test
	@WithMockUser(username = "operador-prueba", roles = "OPERADOR")
	void inicio_comoOperador_noMuestraLaAdministracion() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Operador")))
				.andExpect(content().string(not(containsString(">Usuarios<"))))
				.andExpect(content().string(not(containsString(">Administración<"))));
	}

}

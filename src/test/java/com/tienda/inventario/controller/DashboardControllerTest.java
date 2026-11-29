package com.tienda.inventario.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.Clock;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import com.tienda.inventario.config.SecurityConfig;
import com.tienda.inventario.config.TiempoConfig;

@WebMvcTest(controllers = DashboardController.class, properties = {
		"ADMIN_USER_INICIAL=admin-prueba",
		"ADMIN_PASSWORD_INICIAL=clave-de-prueba"
})
@Import({ SecurityConfig.class, DashboardControllerTest.RelojFijo.class })
class DashboardControllerTest {

	@TestConfiguration
	static class RelojFijo {

		@Bean
		@Primary
		Clock relojFijo() {
			// 21/11/2026 10:00 a. m. en Bogotá
			return Clock.fixed(Instant.parse("2026-11-21T15:00:00Z"), TiempoConfig.ZONA_COLOMBIA);
		}

	}

	@Autowired
	private MockMvc mockMvc;

	@Test
	void inicio_sinSesion_redirigeAlLogin() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login"));
	}

	@Test
	@WithMockUser(username = "admin-prueba", roles = "ADMIN")
	void inicio_conSesion_muestraBienvenidaFechaDeHoyYRol() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().isOk())
				.andExpect(view().name("dashboard/index"))
				.andExpect(content().string(containsString("admin-prueba")))
				.andExpect(content().string(containsString("21/11/2026")))
				.andExpect(content().string(containsString("Administrador")));
	}

	@Test
	@WithMockUser(username = "operador-prueba", roles = "OPERADOR")
	void inicio_comoOperador_noMuestraOpcionesDeAdministrador() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Operador")))
				.andExpect(content().string(not(containsString(">Usuarios<"))));
	}

}

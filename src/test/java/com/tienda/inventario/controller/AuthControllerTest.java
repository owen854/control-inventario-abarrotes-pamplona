package com.tienda.inventario.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.logout;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import com.tienda.inventario.config.SecurityConfig;

@WebMvcTest(controllers = AuthController.class, properties = {
		"ADMIN_USER_INICIAL=admin-prueba",
		"ADMIN_PASSWORD_INICIAL=clave-de-prueba"
})
@Import(SecurityConfig.class)
class AuthControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void login_esPublicoYMuestraElFormulario() throws Exception {
		mockMvc.perform(get("/login"))
				.andExpect(status().isOk())
				.andExpect(view().name("auth/login"));
	}

	@Test
	void privacidad_esPublica() throws Exception {
		mockMvc.perform(get("/privacidad"))
				.andExpect(status().isOk())
				.andExpect(view().name("privacidad"));
	}

	@Test
	void ingresar_conCredencialesCorrectas_entraComoAdministradorYVaAlInicio() throws Exception {
		mockMvc.perform(formLogin().user("admin-prueba").password("clave-de-prueba"))
				.andExpect(authenticated().withUsername("admin-prueba").withRoles("ADMIN"))
				.andExpect(redirectedUrl("/"));
	}

	@Test
	void ingresar_conContrasenaIncorrecta_vuelveAlLoginConError() throws Exception {
		mockMvc.perform(formLogin().user("admin-prueba").password("otra-clave"))
				.andExpect(unauthenticated())
				.andExpect(redirectedUrl("/login?error"));
	}

	@Test
	@WithMockUser(username = "admin-prueba", roles = "ADMIN")
	void cerrarSesion_vuelveAlLoginConMensaje() throws Exception {
		mockMvc.perform(logout())
				.andExpect(unauthenticated())
				.andExpect(redirectedUrl("/login?salir"));
	}

}

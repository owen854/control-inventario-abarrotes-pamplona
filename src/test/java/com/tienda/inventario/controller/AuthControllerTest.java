package com.tienda.inventario.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.logout;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.tienda.inventario.config.SecurityConfig;
import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.service.UsuarioService;

@WebMvcTest(AuthController.class)
@Import({ SecurityConfig.class, TiempoConfig.class })
class AuthControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private UsuarioService usuarioService;

	@MockitoBean
	private UserDetailsService userDetailsService;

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
	void cambiarClave_sinSesion_redirigeAlLogin() throws Exception {
		mockMvc.perform(get("/cuenta/clave"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login"));
	}

	@Test
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void cambiarClave_conSesion_muestraElFormulario() throws Exception {
		mockMvc.perform(get("/cuenta/clave"))
				.andExpect(status().isOk())
				.andExpect(view().name("auth/cambiar-clave"));
	}

	@Test
	@WithMockUser(username = "admin-prueba", roles = "ADMIN")
	void cerrarSesion_vuelveAlLoginConMensaje() throws Exception {
		mockMvc.perform(logout())
				.andExpect(unauthenticated())
				.andExpect(redirectedUrl("/login?salir"));
	}

}

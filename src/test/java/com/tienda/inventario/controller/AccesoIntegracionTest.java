package com.tienda.inventario.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.tienda.inventario.PostgresDePruebaConfig;
import com.tienda.inventario.dto.form.UsuarioForm;
import com.tienda.inventario.model.Rol;
import com.tienda.inventario.model.Usuario;
import com.tienda.inventario.repository.UsuarioRepository;
import com.tienda.inventario.service.UsuarioService;

/** Inicio de sesión con usuarios guardados en PostgreSQL (RF-01 a RF-04). */
@SpringBootTest(properties = {
		"ADMIN_USER_INICIAL=admin-prueba",
		"ADMIN_PASSWORD_INICIAL=clave-de-prueba"
})
@AutoConfigureMockMvc
@Import(PostgresDePruebaConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class AccesoIntegracionTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioService usuarioService;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Test
	void administradorInicial_seCreaAlArrancarConClaveTemporal() {
		Usuario administrador = usuarioRepository.findByUsernameIgnoreCase("admin-prueba").orElseThrow();

		assertThat(administrador.getRol()).isEqualTo(Rol.ADMIN);
		assertThat(administrador.isDebeCambiarClave()).isTrue();
	}

	@Test
	void ingresar_conClaveTemporal_obligaACambiarlaAntesDeContinuar() throws Exception {
		crearUsuario("temporal1", Rol.OPERADOR, "clave-temporal-1", true);

		MockHttpSession sesion = (MockHttpSession) mockMvc
				.perform(formLogin().user("temporal1").password("clave-temporal-1"))
				.andExpect(authenticated())
				.andExpect(redirectedUrl("/cuenta/clave"))
				.andReturn().getRequest().getSession(false);

		mockMvc.perform(get("/").session(sesion))
				.andExpect(redirectedUrl("/cuenta/clave"));

		mockMvc.perform(post("/cuenta/clave").session(sesion).with(csrf())
						.param("actual", "clave-temporal-1")
						.param("nueva", "mi-clave-nueva")
						.param("confirmacion", "mi-clave-nueva"))
				.andExpect(redirectedUrl("/"));

		mockMvc.perform(get("/").session(sesion))
				.andExpect(status().isOk());
		assertThat(usuarioRepository.findByUsernameIgnoreCase("temporal1").orElseThrow().isDebeCambiarClave()).isFalse();
	}

	@Test
	void ingresar_conClaveDefinitiva_vaAlInicio() throws Exception {
		crearUsuario("operador1", Rol.OPERADOR, "clave-operador-1", false);

		mockMvc.perform(formLogin().user("OPERADOR1").password("clave-operador-1"))
				.andExpect(authenticated().withUsername("operador1").withRoles("OPERADOR"))
				.andExpect(redirectedUrl("/"));
	}

	@Test
	void ingresar_conUsuarioDesactivado_loAvisaSoloSiLaClaveEsCorrecta() throws Exception {
		Usuario usuario = crearUsuario("inactivo1", Rol.OPERADOR, "clave-inactivo-1", false);
		usuario.setActivo(false);
		usuarioRepository.save(usuario);

		mockMvc.perform(formLogin().user("inactivo1").password("clave-inactivo-1"))
				.andExpect(unauthenticated())
				.andExpect(redirectedUrl("/login?desactivado"));
		mockMvc.perform(formLogin().user("inactivo1").password("otra-clave"))
				.andExpect(unauthenticated())
				.andExpect(redirectedUrl("/login?error"));
	}

	@Test
	void administrador_creaUnaCategoriaYLaVeEnLaLista() throws Exception {
		crearUsuario("admin2", Rol.ADMIN, "clave-admin-2", false);
		MockHttpSession sesion = (MockHttpSession) mockMvc
				.perform(formLogin().user("admin2").password("clave-admin-2"))
				.andReturn().getRequest().getSession(false);

		mockMvc.perform(post("/categorias").session(sesion).with(csrf()).param("nombre", "Granos"))
				.andExpect(redirectedUrl("/categorias"));
		mockMvc.perform(post("/categorias").session(sesion).with(csrf()).param("nombre", "granos"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Ya existe una categoría con ese nombre.")));

		mockMvc.perform(get("/categorias").session(sesion))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Granos")));
	}

	private Usuario crearUsuario(String username, Rol rol, String clave, boolean temporal) {
		UsuarioForm form = new UsuarioForm();
		form.setNombreCompleto("Usuario " + username);
		form.setUsername(username);
		form.setRol(rol);
		form.setClaveTemporal(clave);
		Usuario usuario = usuarioService.crear(form);
		if (!temporal) {
			usuario.setDebeCambiarClave(false);
			usuario = usuarioRepository.save(usuario);
		}
		return usuario;
	}

}

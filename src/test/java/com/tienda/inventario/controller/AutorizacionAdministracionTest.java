package com.tienda.inventario.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.tienda.inventario.config.SecurityConfig;
import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.service.CategoriaService;
import com.tienda.inventario.service.ProveedorService;
import com.tienda.inventario.service.UsuarioService;

/** Las pantallas de administración son solo para el perfil ADMIN (RF-02, prototipo «Administración»). */
@WebMvcTest({ UsuarioController.class, CategoriaController.class, ProveedorController.class })
@Import({ SecurityConfig.class, TiempoConfig.class })
class AutorizacionAdministracionTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private UsuarioService usuarioService;

	@MockitoBean
	private CategoriaService categoriaService;

	@MockitoBean
	private ProveedorService proveedorService;

	@MockitoBean
	private UserDetailsService userDetailsService;

	@ParameterizedTest
	@ValueSource(strings = { "/usuarios", "/usuarios/nuevo", "/categorias", "/categorias/nueva", "/proveedores", "/proveedores/nuevo" })
	@WithMockUser(username = "lperez", roles = "ADMIN")
	void administrador_entraALasPantallasDeAdministracion(String ruta) throws Exception {
		mockMvc.perform(get(ruta)).andExpect(status().isOk());
	}

	@ParameterizedTest
	@ValueSource(strings = { "/usuarios", "/usuarios/nuevo", "/categorias", "/categorias/nueva", "/proveedores", "/proveedores/nuevo" })
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void operador_noEntraALasPantallasDeAdministracion(String ruta) throws Exception {
		mockMvc.perform(get(ruta)).andExpect(status().isForbidden());
	}

	@ParameterizedTest
	@ValueSource(strings = { "/usuarios", "/usuarios/1/desactivar", "/usuarios/1/restablecer-clave", "/categorias",
			"/categorias/1/desactivar", "/proveedores", "/proveedores/1/desactivar" })
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void operador_noPuedeModificarLaAdministracion(String ruta) throws Exception {
		mockMvc.perform(post(ruta).with(csrf())).andExpect(status().isForbidden());
	}

	@ParameterizedTest
	@ValueSource(strings = { "/usuarios", "/categorias", "/proveedores" })
	void sinSesion_redirigeAlLogin(String ruta) throws Exception {
		mockMvc.perform(get(ruta)).andExpect(redirectedUrl("/login"));
	}

}

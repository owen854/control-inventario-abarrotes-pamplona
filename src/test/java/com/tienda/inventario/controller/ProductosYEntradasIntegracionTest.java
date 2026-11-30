package com.tienda.inventario.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.tienda.inventario.PostgresDePruebaConfig;
import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.dto.form.UsuarioForm;
import com.tienda.inventario.model.Rol;
import com.tienda.inventario.model.Usuario;
import com.tienda.inventario.repository.UsuarioRepository;
import com.tienda.inventario.service.UsuarioService;

/** Productos, entradas y existencias de punta a punta sobre PostgreSQL con sus disparadores (RF-08 a RF-16). */
@SpringBootTest(properties = {
		"ADMIN_USER_INICIAL=admin-prueba",
		"ADMIN_PASSWORD_INICIAL=clave-de-prueba"
})
@AutoConfigureMockMvc
@Import(PostgresDePruebaConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class ProductosYEntradasIntegracionTest {

	private static final LocalDate HOY = LocalDate.now(TiempoConfig.ZONA_COLOMBIA);

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private UsuarioService usuarioService;
	@Autowired
	private UsuarioRepository usuarioRepository;
	@Autowired
	private JdbcTemplate jdbc;

	private MockHttpSession administrador;
	private MockHttpSession operador;
	private String sufijo;

	@BeforeEach
	void iniciarSesiones() throws Exception {
		sufijo = UUID.randomUUID().toString().substring(0, 6);
		administrador = sesion("adm-" + sufijo, Rol.ADMIN);
		operador = sesion("ope-" + sufijo, Rol.OPERADOR);
	}

	@Test
	void entradas_creanLotesYElDetalleLosMuestraEnOrdenFefo() throws Exception {
		long producto = crearProducto("P1-" + sufijo, "Leche entera " + sufijo, true);

		registrarEntrada(producto, "24", HOY.plusDays(10), "A-" + sufijo)
				.andExpect(redirectedUrl("/movimientos/entrada"));
		registrarEntrada(producto, "5", HOY.plusDays(3), "B-" + sufijo)
				.andExpect(redirectedUrl("/movimientos/entrada"));

		String detalle = mockMvc.perform(get("/productos/{id}", producto).session(operador))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("29 und")))
				.andExpect(content().string(containsString("Sale primero (FEFO)")))
				.andExpect(content().string(containsString("⚠️ Vence en 3 días")))
				.andReturn().getResponse().getContentAsString();
		assertThat(detalle.indexOf("B-" + sufijo)).isLessThan(detalle.indexOf("A-" + sufijo));

		mockMvc.perform(get("/existencias").param("q", "P1-" + sufijo).session(operador))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("29 und")))
				.andExpect(content().string(containsString("✅ Normal")));
	}

	@Test
	void entrada_dePerecederoSinFecha_seRechazaConElMensajeDelPrototipo() throws Exception {
		long producto = crearProducto("P2-" + sufijo, "Yogur " + sufijo, true);

		registrarEntrada(producto, "12", null, null)
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("La fecha de vencimiento es obligatoria para productos perecederos.")));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM lote WHERE producto_id = ?", Integer.class, producto)).isZero();
	}

	@Test
	void existencia_noCuentaLotesVencidosPorFechaAunqueSigan() throws Exception {
		long producto = crearProducto("P3-" + sufijo, "Queso " + sufijo, true);
		registrarEntrada(producto, "4", HOY.plusDays(20), null);
		long vencido = jdbc.queryForObject("INSERT INTO lote (producto_id, fecha_vencimiento, cantidad_inicial) "
				+ "VALUES (?, ?, 6) RETURNING id", Long.class, producto, HOY.minusDays(1));
		jdbc.update("INSERT INTO movimiento (lote_id, tipo, cantidad, referencia, usuario_id) VALUES (?, 'ENTRADA', 6, ?, ?)",
				vencido, UUID.randomUUID(), usuarioRepository.findByUsernameIgnoreCase("ope-" + sufijo).orElseThrow().getId());

		mockMvc.perform(get("/existencias").param("q", "P3-" + sufijo).session(operador))
				.andExpect(content().string(containsString("4 und")))
				.andExpect(content().string(not(containsString("10 und"))));
		mockMvc.perform(get("/productos/{id}", producto).session(operador))
				.andExpect(content().string(containsString("⛔ Vencido")));
	}

	@Test
	void productos_seFiltranYElOperadorNoVeLosInactivos() throws Exception {
		long producto = crearProducto("P4-" + sufijo, "Panela " + sufijo, false);
		long categoria = jdbc.queryForObject("SELECT categoria_id FROM producto WHERE id = ?", Long.class, producto);

		mockMvc.perform(get("/productos").param("q", "panela " + sufijo).param("categoria", String.valueOf(categoria)).session(operador))
				.andExpect(content().string(containsString("Panela " + sufijo)))
				.andExpect(content().string(containsString("⛔ Agotado")));

		mockMvc.perform(post("/productos/{id}/desactivar", producto).session(administrador).with(csrf()))
				.andExpect(redirectedUrl("/productos"));

		mockMvc.perform(get("/productos").param("q", "P4-" + sufijo).session(operador))
				.andExpect(content().string(containsString("No hay productos que coincidan")));
		mockMvc.perform(get("/productos").param("q", "P4-" + sufijo).session(administrador))
				.andExpect(content().string(containsString("Inactivo")));
	}

	@Test
	void producto_conCodigoRepetido_muestraElError() throws Exception {
		crearProducto("P5-" + sufijo, "Arroz " + sufijo, false);
		long categoria = crearCategoria();

		mockMvc.perform(post("/productos").session(administrador).with(csrf())
						.param("codigo", "P5-" + sufijo).param("nombre", "Otro").param("categoriaId", String.valueOf(categoria))
						.param("unidadMedida", "KG").param("stockMinimo", "1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Ya existe un producto con ese código.")));
	}

	private long crearProducto(String codigo, String nombre, boolean perecedero) throws Exception {
		long categoria = crearCategoria();
		mockMvc.perform(post("/productos").session(administrador).with(csrf())
						.param("codigo", codigo).param("nombre", nombre).param("categoriaId", String.valueOf(categoria))
						.param("unidadMedida", "UND").param("stockMinimo", "3").param("precioVenta", "4.500")
						.param("perecedero", String.valueOf(perecedero)))
				.andExpect(redirectedUrl("/productos"));
		return jdbc.queryForObject("SELECT id FROM producto WHERE codigo = ?", Long.class, codigo);
	}

	private long crearCategoria() throws Exception {
		String nombre = "Cat-" + UUID.randomUUID().toString().substring(0, 8);
		mockMvc.perform(post("/categorias").session(administrador).with(csrf()).param("nombre", nombre));
		return jdbc.queryForObject("SELECT id FROM categoria WHERE nombre = ?", Long.class, nombre);
	}

	private org.springframework.test.web.servlet.ResultActions registrarEntrada(long producto, String cantidad,
			LocalDate vence, String codigoLote) throws Exception {
		var peticion = post("/movimientos/entrada").session(operador).with(csrf())
				.param("productoId", String.valueOf(producto)).param("cantidad", cantidad);
		if (vence != null) {
			peticion.param("fechaVencimiento", vence.toString());
		}
		if (codigoLote != null) {
			peticion.param("codigoLote", codigoLote);
		}
		return mockMvc.perform(peticion);
	}

	private MockHttpSession sesion(String username, Rol rol) throws Exception {
		UsuarioForm form = new UsuarioForm();
		form.setNombreCompleto("Usuario " + username);
		form.setUsername(username);
		form.setRol(rol);
		form.setClaveTemporal("clave-" + username);
		Usuario usuario = usuarioService.crear(form);
		usuario.setDebeCambiarClave(false);
		usuarioRepository.save(usuario);
		return (MockHttpSession) mockMvc.perform(formLogin().user(username).password("clave-" + username))
				.andReturn().getRequest().getSession(false);
	}

}

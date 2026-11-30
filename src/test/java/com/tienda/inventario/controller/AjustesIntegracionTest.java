package com.tienda.inventario.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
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
import com.tienda.inventario.dto.form.AjusteForm;
import com.tienda.inventario.dto.form.CategoriaForm;
import com.tienda.inventario.dto.form.EntradaForm;
import com.tienda.inventario.dto.form.ProductoForm;
import com.tienda.inventario.dto.form.UsuarioForm;
import com.tienda.inventario.exception.NegocioException;
import com.tienda.inventario.model.Rol;
import com.tienda.inventario.model.Usuario;
import com.tienda.inventario.repository.UsuarioRepository;
import com.tienda.inventario.service.CategoriaService;
import com.tienda.inventario.service.MovimientoService;
import com.tienda.inventario.service.ProductoService;
import com.tienda.inventario.service.UsuarioService;

/** Ajustes de inventario por conteo físico (RF-18) sobre PostgreSQL con sus disparadores. */
@SpringBootTest(properties = {
		"ADMIN_USER_INICIAL=admin-prueba",
		"ADMIN_PASSWORD_INICIAL=clave-de-prueba"
})
@AutoConfigureMockMvc
@Import(PostgresDePruebaConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class AjustesIntegracionTest {

	private static final LocalDate HOY = LocalDate.now(TiempoConfig.ZONA_COLOMBIA);

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private UsuarioService usuarioService;
	@Autowired
	private UsuarioRepository usuarioRepository;
	@Autowired
	private CategoriaService categoriaService;
	@Autowired
	private ProductoService productoService;
	@Autowired
	private MovimientoService movimientoService;
	@Autowired
	private JdbcTemplate jdbc;

	private MockHttpSession administrador;
	private MockHttpSession operador;
	private Long operadorId;
	private String sufijo;
	private Long categoriaId;

	@BeforeEach
	void prepararDatos() throws Exception {
		sufijo = UUID.randomUUID().toString().substring(0, 6);
		administrador = sesion("adm-" + sufijo, Rol.ADMIN);
		operador = sesion("ope-" + sufijo, Rol.OPERADOR);
		operadorId = usuarioRepository.findByUsernameIgnoreCase("ope-" + sufijo).orElseThrow().getId();
		CategoriaForm categoria = new CategoriaForm();
		categoria.setNombre("Cat-" + sufijo);
		categoriaId = categoriaService.crear(categoria).getId();
	}

	@Test
	void conteoConMenosUnidades_registraUnAjusteNegativoConSuMotivo() throws Exception {
		long producto = producto("J1");
		long lote = entrada(producto, "12", "A-" + sufijo);

		mockMvc.perform(ajuste(producto, lote, "12", "9,5", "Conteo del sábado"))
				.andExpect(redirectedUrl("/movimientos/ajustes"))
				.andExpect(flash().attribute("ajusteRegistrado",
						"Ajuste registrado: −2,5 und en Producto J1-" + sufijo + " (lote A-" + sufijo + "). El lote queda con 9,5 und."));

		assertThat(lote(lote)).isEqualTo("9.50 VIGENTE");
		assertThat(jdbc.queryForObject("SELECT tipo || ' ' || cantidad || ' ' || observacion FROM movimiento "
				+ "WHERE lote_id = ? AND tipo LIKE 'AJUSTE%'", String.class, lote)).isEqualTo("AJUSTE_NEGATIVO 2.50 Conteo del sábado");
		mockMvc.perform(get("/movimientos").session(administrador).param("producto", String.valueOf(producto)))
				.andExpect(content().string(containsString("Conteo del sábado")));
	}

	@Test
	void ventaRegistradaDeMas_seCorrigeConUnAjustePositivoQueLaReferencia() throws Exception {
		long producto = producto("J2");
		long lote = entrada(producto, "3", "B-" + sufijo);
		mockMvc.perform(post("/movimientos/venta").session(operador).with(csrf())
				.param("productoId", String.valueOf(producto)).param("cantidad", "3"));
		long venta = jdbc.queryForObject("SELECT id FROM movimiento WHERE lote_id = ? AND tipo = 'SALIDA_VENTA'", Long.class, lote);
		assertThat(lote(lote)).isEqualTo("0.00 AGOTADO");

		mockMvc.perform(get("/movimientos/ajustes").session(administrador).param("movimiento", String.valueOf(venta)))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Corriges el movimiento")))
				.andExpect(content().string(containsString("Sin existencia")));

		mockMvc.perform(ajuste(producto, lote, "0", "1", "La venta era de 2").param("movimientoOrigenId", String.valueOf(venta)))
				.andExpect(redirectedUrl("/movimientos/ajustes"));

		assertThat(lote(lote)).isEqualTo("1.00 VIGENTE");
		assertThat(jdbc.queryForObject("SELECT movimiento_origen_id FROM movimiento WHERE lote_id = ? AND tipo = 'AJUSTE_POSITIVO'",
				Long.class, lote)).isEqualTo(venta);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM evento_agotamiento WHERE producto_id = ? AND fin IS NULL",
				Integer.class, producto)).isZero();
	}

	@Test
	void conteoDesactualizado_noRegistraNadaYMuestraLaExistenciaNueva() throws Exception {
		long producto = producto("J3");
		long lote = entrada(producto, "8", "C-" + sufijo);

		mockMvc.perform(ajuste(producto, lote, "10", "7", "Conteo"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("La existencia del lote cambió mientras contabas: ahora tiene 8 und.")));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM movimiento WHERE lote_id = ? AND tipo LIKE 'AJUSTE%'",
				Integer.class, lote)).isZero();
	}

	@Test
	void soloElAdministradorRegistraAjustes_enLaPantallaYEnLaBase() throws Exception {
		long producto = producto("J4");
		long lote = entrada(producto, "5", "D-" + sufijo);

		mockMvc.perform(get("/movimientos/ajustes").session(operador)).andExpect(status().isForbidden());

		AjusteForm form = new AjusteForm();
		form.setProductoId(producto);
		form.setLoteId(lote);
		form.setCantidadSistema("5");
		form.setCantidadContada("4");
		form.setMotivo("Conteo");
		assertThatThrownBy(() -> movimientoService.registrarAjuste(form, operadorId))
				.isInstanceOf(NegocioException.class)
				.hasMessage("Solo el administrador registra ajustes de inventario.");
		assertThat(lote(lote)).isEqualTo("5.00 VIGENTE");
	}

	// ------------------------------------------------------------------ Apoyo

	private long producto(String codigo) {
		ProductoForm form = new ProductoForm();
		form.setCodigo(codigo + "-" + sufijo);
		form.setNombre("Producto " + codigo + "-" + sufijo);
		form.setCategoriaId(categoriaId);
		form.setStockMinimo("1");
		form.setPerecedero(true);
		return productoService.crear(form).getId();
	}

	private long entrada(long producto, String cantidad, String codigoLote) {
		EntradaForm form = new EntradaForm();
		form.setProductoId(producto);
		form.setCantidad(cantidad);
		form.setFechaVencimiento(HOY.plusDays(30));
		form.setCodigoLote(codigoLote);
		return movimientoService.registrarEntrada(form, operadorId).loteId();
	}

	private String lote(long id) {
		return jdbc.queryForObject("SELECT cantidad_actual || ' ' || estado FROM lote WHERE id = ?", String.class, id);
	}

	private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder ajuste(long producto, long lote,
			String sistema, String contada, String motivo) {
		return post("/movimientos/ajustes").session(administrador).with(csrf())
				.param("productoId", String.valueOf(producto)).param("loteId", String.valueOf(lote))
				.param("cantidadSistema", sistema).param("cantidadContada", contada).param("motivo", motivo);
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

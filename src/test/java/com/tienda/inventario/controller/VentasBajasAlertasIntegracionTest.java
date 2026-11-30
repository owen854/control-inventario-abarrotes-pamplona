package com.tienda.inventario.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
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
import com.tienda.inventario.dto.form.CategoriaForm;
import com.tienda.inventario.dto.form.EntradaForm;
import com.tienda.inventario.dto.form.ProductoForm;
import com.tienda.inventario.dto.form.UsuarioForm;
import com.tienda.inventario.model.Rol;
import com.tienda.inventario.model.TipoMovimiento;
import com.tienda.inventario.model.Usuario;
import com.tienda.inventario.repository.UsuarioRepository;
import com.tienda.inventario.service.CategoriaService;
import com.tienda.inventario.service.ConfiguracionService;
import com.tienda.inventario.service.LoteService;
import com.tienda.inventario.service.MovimientoService;
import com.tienda.inventario.service.ProductoService;
import com.tienda.inventario.service.UsuarioService;

/** Ventas FEFO, bajas, alertas, tarea diaria e historial sobre PostgreSQL con sus disparadores (Sprint 3). */
@SpringBootTest(properties = {
		"ADMIN_USER_INICIAL=admin-prueba",
		"ADMIN_PASSWORD_INICIAL=clave-de-prueba"
})
@AutoConfigureMockMvc
@Import(PostgresDePruebaConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class VentasBajasAlertasIntegracionTest {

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
	private LoteService loteService;
	@Autowired
	private ConfiguracionService configuracionService;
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
	void venta_descuentaPorFefoEntreVariosLotesHastaAgotarElProducto() throws Exception {
		long producto = producto("V1", "3");
		entrada(producto, "5", HOY.plusDays(1), "A-" + sufijo);
		entrada(producto, "8", HOY.plusDays(6), "B-" + sufijo);
		entrada(producto, "5", HOY.plusDays(20), "C-" + sufijo);

		mockMvc.perform(post("/movimientos/venta").session(operador).with(csrf())
						.param("productoId", String.valueOf(producto)).param("cantidad", "7"))
				.andExpect(redirectedUrl("/movimientos/venta"))
				.andExpect(flash().attribute("ventaRegistrada", containsString("A-" + sufijo + ": 5 und · B-" + sufijo + ": 2 und")));

		assertThat(cantidad("A-" + sufijo)).isEqualTo("0.00 AGOTADO");
		assertThat(cantidad("B-" + sufijo)).isEqualTo("6.00 VIGENTE");
		assertThat(cantidad("C-" + sufijo)).isEqualTo("5.00 VIGENTE");
		assertThat(jdbc.queryForObject("""
				SELECT count(DISTINCT m.referencia) || '/' || count(*) FROM movimiento m JOIN lote l ON l.id = m.lote_id
				WHERE l.producto_id = ? AND m.tipo = 'SALIDA_VENTA'""", String.class, producto)).isEqualTo("1/2");

		mockMvc.perform(get("/movimientos/venta").session(operador)
						.param("producto", String.valueOf(producto)).param("cantidad", "100"))
				.andExpect(content().string(containsString("Solo hay 11 und disponibles.")));

		mockMvc.perform(post("/movimientos/venta").session(operador).with(csrf())
						.param("productoId", String.valueOf(producto)).param("cantidad", "11"))
				.andExpect(flash().attribute("ventaRegistrada", containsString("El producto quedó agotado.")));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM evento_agotamiento WHERE producto_id = ? AND fin IS NULL",
				Integer.class, producto)).isEqualTo(1);
	}

	@Test
	void venta_noUsaLotesVencidosAunqueLaTareaDiariaNoHayaCorrido() throws Exception {
		long producto = producto("V2", "1");
		loteVencido(producto, "4", "X-" + sufijo);
		entrada(producto, "3", HOY.plusDays(10), "Y-" + sufijo);

		mockMvc.perform(get("/movimientos/venta").session(operador)
						.param("producto", String.valueOf(producto)).param("cantidad", "5"))
				.andExpect(content().string(containsString("Solo hay 3 und disponibles.")));
	}

	@Test
	void baja_deLoteVencido_soloPorVencimientoYLoDejaDadoDeBaja() throws Exception {
		long producto = producto("B1", "1");
		long lote = loteVencido(producto, "4", "V-" + sufijo);

		mockMvc.perform(get("/movimientos/baja").session(operador).param("lote", String.valueOf(lote)))
				.andExpect(content().string(containsString("Formulario prellenado desde una alerta de lote vencido")));

		mockMvc.perform(baja(producto, lote, "DANO", "4"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Un lote vencido solo puede darse de baja por vencimiento.")));

		mockMvc.perform(baja(producto, lote, "VENCIMIENTO", "4"))
				.andExpect(redirectedUrl("/movimientos/baja"))
				.andExpect(flash().attribute("bajaRegistrada", containsString("Baja registrada: 4 und")));
		assertThat(cantidad("V-" + sufijo)).isEqualTo("0.00 DADO_DE_BAJA");
	}

	@Test
	void alertasDeVencimiento_respetanElUmbralConfigurado() throws Exception {
		long producto = producto("A1", "1");
		entrada(producto, "2", HOY.plusDays(7), "U7-" + sufijo);
		entrada(producto, "2", HOY.plusDays(9), "U9-" + sufijo);
		try {
			mockMvc.perform(get("/alertas").param("tab", "vencimiento").session(operador))
					.andExpect(content().string(containsString("U7-" + sufijo)))
					.andExpect(content().string(not(containsString("U9-" + sufijo))));

			mockMvc.perform(post("/configuracion").session(administrador).with(csrf()).param("diasAlertaVencimiento", "10"))
					.andExpect(redirectedUrl("/configuracion"));

			mockMvc.perform(get("/alertas").param("tab", "vencimiento").session(operador))
					.andExpect(content().string(containsString("U9-" + sufijo)))
					.andExpect(content().string(containsString("umbral: 10 días")));
		} finally {
			configuracionService.guardarDiasAlertaVencimiento(7);
		}
	}

	@Test
	void alertasDeStock_yPanelDeInicio_muestranElProductoBajoMinimo() throws Exception {
		long producto = producto("S1", "12");
		entrada(producto, "5", HOY.plusDays(30), null);
		String nombre = "Producto S1-" + sufijo;

		mockMvc.perform(get("/alertas").session(operador))
				.andExpect(content().string(containsString(nombre)))
				.andExpect(content().string(containsString("⚠️ Bajo mínimo")))
				.andExpect(content().string(containsString("class=\"contador-alertas\"")));
		mockMvc.perform(get("/").session(operador))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Últimos movimientos")))
				.andExpect(content().string(containsString(nombre)));
	}

	@Test
	void tareaDiaria_marcaComoVencidosLosLotesConFechaPasada() {
		long producto = producto("T1", "1");
		loteVencido(producto, "2", "T-" + sufijo);

		assertThat(loteService.marcarVencidos(HOY)).isGreaterThanOrEqualTo(1);
		assertThat(cantidad("T-" + sufijo)).isEqualTo("2.00 VENCIDO");
	}

	@Test
	void historial_filtraPorProductoYTipo() throws Exception {
		long producto = producto("H1", "1");
		entrada(producto, "6", HOY.plusDays(15), null);
		mockMvc.perform(post("/movimientos/venta").session(operador).with(csrf())
				.param("productoId", String.valueOf(producto)).param("cantidad", "2"));

		var ventas = movimientoService.historial(new MovimientoService.FiltroMovimientos(HOY, HOY, producto,
				TipoMovimiento.SALIDA_VENTA, null), 0);
		var todos = movimientoService.historial(new MovimientoService.FiltroMovimientos(null, null, producto, null, operadorId), 0);

		assertThat(ventas.getTotalElements()).isEqualTo(1);
		assertThat(todos.getTotalElements()).isEqualTo(2);
		mockMvc.perform(get("/movimientos").session(operador).param("producto", String.valueOf(producto)).param("tipo", "SALIDA_VENTA"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("1 movimientos · página 1 de 1")));
	}

	// ------------------------------------------------------------------ Apoyo

	private long producto(String codigo, String stockMinimo) {
		ProductoForm form = new ProductoForm();
		form.setCodigo(codigo + "-" + sufijo);
		form.setNombre("Producto " + codigo + "-" + sufijo);
		form.setCategoriaId(categoriaId);
		form.setStockMinimo(stockMinimo);
		form.setPerecedero(true);
		return productoService.crear(form).getId();
	}

	private void entrada(long producto, String cantidad, LocalDate vence, String codigoLote) {
		EntradaForm form = new EntradaForm();
		form.setProductoId(producto);
		form.setCantidad(cantidad);
		form.setFechaVencimiento(vence);
		form.setCodigoLote(codigoLote);
		movimientoService.registrarEntrada(form, operadorId);
	}

	/** Lote con fecha ya pasada y estado VIGENTE: como si la tarea diaria aún no hubiera corrido. */
	private long loteVencido(long producto, String cantidad, String codigo) {
		long lote = jdbc.queryForObject("INSERT INTO lote (producto_id, codigo_lote, fecha_vencimiento, cantidad_inicial) "
				+ "VALUES (?, ?, ?, ?::numeric) RETURNING id", Long.class, producto, codigo, HOY.minusDays(1), cantidad);
		jdbc.update("INSERT INTO movimiento (lote_id, tipo, cantidad, referencia, usuario_id) VALUES (?, 'ENTRADA', ?::numeric, ?, ?)",
				lote, cantidad, UUID.randomUUID(), operadorId);
		return lote;
	}

	private String cantidad(String codigoLote) {
		return jdbc.queryForObject("SELECT cantidad_actual || ' ' || estado FROM lote WHERE codigo_lote = ?", String.class,
				codigoLote);
	}

	private org.springframework.test.web.servlet.RequestBuilder baja(long producto, long lote, String motivo, String cantidad) {
		return post("/movimientos/baja").session(operador).with(csrf())
				.param("productoId", String.valueOf(producto)).param("loteId", String.valueOf(lote))
				.param("motivo", motivo).param("cantidad", cantidad);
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

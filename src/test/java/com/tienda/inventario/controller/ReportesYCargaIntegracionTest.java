package com.tienda.inventario.controller;

import static java.time.temporal.TemporalAdjusters.previousOrSame;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.tienda.inventario.PostgresDePruebaConfig;
import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.dto.form.CategoriaForm;
import com.tienda.inventario.dto.form.EntradaForm;
import com.tienda.inventario.dto.form.MotivoBaja;
import com.tienda.inventario.dto.form.ProductoForm;
import com.tienda.inventario.dto.form.UsuarioForm;
import com.tienda.inventario.dto.vista.ExistenciaValorizadaDto;
import com.tienda.inventario.dto.vista.IndicadorSemanaDto;
import com.tienda.inventario.model.Rol;
import com.tienda.inventario.model.Usuario;
import com.tienda.inventario.repository.UsuarioRepository;
import com.tienda.inventario.service.CategoriaService;
import com.tienda.inventario.service.MovimientoService;
import com.tienda.inventario.service.ProductoService;
import com.tienda.inventario.service.ReporteService;
import com.tienda.inventario.service.UsuarioService;

/** Reportes, exportación CSV y carga inicial sobre PostgreSQL con sus disparadores (Sprint 4). */
@SpringBootTest(properties = {
		"ADMIN_USER_INICIAL=admin-prueba",
		"ADMIN_PASSWORD_INICIAL=clave-de-prueba"
})
@AutoConfigureMockMvc
@Import(PostgresDePruebaConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class ReportesYCargaIntegracionTest {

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
	private ReporteService reporteService;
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
	void existencias_valorizaLosLotesVendiblesConSuCosto() throws Exception {
		long producto = producto("E1", false);
		entrada(producto, "10", HOY.plusDays(30), "E1A-" + sufijo, "3.400");
		entrada(producto, "5", HOY.plusDays(40), "E1B-" + sufijo, null);
		loteVencido(producto, "4", "E1V-" + sufijo, 1000);

		List<ExistenciaValorizadaDto> filas = reporteService.existencias(categoriaId).filas();

		assertThat(filas).singleElement().satisfies(fila -> {
			assertThat(fila.existencia()).isEqualByComparingTo("15");
			assertThat(fila.valor()).isEqualByComparingTo("34000");
		});
		mockMvc.perform(get("/reportes/existencias").session(operador).param("categoria", String.valueOf(categoriaId)))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Producto E1-" + sufijo)))
				.andExpect(content().string(containsString("$ 34.000")));
		String csv = mockMvc.perform(get("/reportes/existencias/csv").session(operador)
						.param("categoria", String.valueOf(categoriaId)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		assertThat(csv).contains("\"Producto E1-" + sufijo + "\";\"Cat-" + sufijo + "\";\"15\";\"und\";\"1\";\"34000\";\"Normal\"");
	}

	@Test
	void proximosAVencer_incluyeLosVencidosYRespetaElRango() throws Exception {
		long producto = producto("R1", true);
		entrada(producto, "2", HOY.plusDays(10), "R10-" + sufijo, null);
		entrada(producto, "2", HOY.plusDays(20), "R20-" + sufijo, null);
		loteVencido(producto, "1", "RV-" + sufijo, null);

		mockMvc.perform(get("/reportes/proximos-a-vencer").session(operador).param("dias", "15"))
				.andExpect(content().string(containsString("R10-" + sufijo)))
				.andExpect(content().string(containsString("RV-" + sufijo)))
				.andExpect(content().string(not(containsString("R20-" + sufijo))));
		mockMvc.perform(get("/reportes/proximos-a-vencer").session(operador).param("dias", "30"))
				.andExpect(content().string(containsString("R20-" + sufijo)));
	}

	@Test
	void bajasEIndicadores_reflejanLasBajasPorVencimientoYLosAgotamientosConSolicitudesNoAtendidas() throws Exception {
		IndicadorSemanaDto antes = semanaActual();
		long altaRotacion = producto("I1", true);
		entrada(altaRotacion, "3", HOY.plusDays(10), null, null);
		mockMvc.perform(post("/movimientos/venta").session(operador).with(csrf())
						.param("productoId", String.valueOf(altaRotacion)).param("cantidad", "3"))
				.andExpect(redirectedUrl("/movimientos/venta"));
		// Un agotamiento sin solicitudes no atendidas no cuenta para AG (instrumento, Tabla 7.1).
		assertThat(semanaActual().ag()).isEqualTo(antes.ag());
		solicitudNoAtendida(altaRotacion)
				.andExpect(flash().attribute("mensajeExito",
						"Solicitud no atendida registrada: Producto I1-" + sufijo + " (1 solicitud en este agotamiento)."));
		solicitudNoAtendida(altaRotacion)
				.andExpect(flash().attribute("mensajeExito",
						"Solicitud no atendida registrada: Producto I1-" + sufijo + " (2 solicitudes en este agotamiento)."));
		mockMvc.perform(get("/alertas").session(operador))
				.andExpect(content().string(containsString("🙋 2 sin atender")))
				.andExpect(content().string(containsString("Un cliente lo pidió")));
		long perecedero = producto("I2", false);
		long lote = loteVencido(perecedero, "4", "IV-" + sufijo, 1500);
		mockMvc.perform(post("/movimientos/baja").session(operador).with(csrf())
						.param("productoId", String.valueOf(perecedero)).param("loteId", String.valueOf(lote))
						.param("motivo", "VENCIMIENTO").param("cantidad", "4"))
				.andExpect(redirectedUrl("/movimientos/baja"));

		IndicadorSemanaDto despues = semanaActual();

		assertThat(despues.ag()).isEqualTo(antes.ag() + 1);
		assertThat(despues.unidadesVencidas().subtract(antes.unidadesVencidas())).isEqualByComparingTo("4");
		assertThat(despues.unidadesDisponibles().subtract(antes.unidadesDisponibles())).isEqualByComparingTo("7");
		assertThat(reporteService.bajas(HOY, HOY, MotivoBaja.VENCIMIENTO).bajas())
				.anySatisfy(baja -> {
					assertThat(baja.codigoLote()).isEqualTo("IV-" + sufijo);
					assertThat(baja.valor()).isEqualByComparingTo("6000");
				});
		mockMvc.perform(get("/reportes/bajas").session(administrador).param("motivo", "VENCIMIENTO"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Producto I2-" + sufijo)));
		mockMvc.perform(get("/reportes/indicadores/csv").session(administrador))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("PV (%)")));
		mockMvc.perform(get("/reportes/indicadores").session(administrador))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Periodo completo")));
		mockMvc.perform(get("/reportes/indicadores").session(operador)).andExpect(status().isForbidden());
	}

	@Test
	void solicitudNoAtendida_abreElAgotamientoDeUnProductoSinLotesYRechazaLosQueTienenExistencia() throws Exception {
		long sinLotes = producto("S0", true);
		solicitudNoAtendida(sinLotes)
				.andExpect(flash().attribute("mensajeExito",
						"Solicitud no atendida registrada: Producto S0-" + sufijo + " (1 solicitud en este agotamiento)."));
		assertThat(jdbc.queryForObject("SELECT solicitudes_no_atendidas FROM evento_agotamiento WHERE producto_id = ? "
				+ "AND fin IS NULL", Integer.class, sinLotes)).isEqualTo(1);
		// La primera entrada cierra ese agotamiento como cualquier otro (RF-28).
		entrada(sinLotes, "4", HOY.plusDays(10), null, null);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM evento_agotamiento WHERE producto_id = ? AND fin IS NULL",
				Integer.class, sinLotes)).isZero();

		long conExistencia = producto("S1", true);
		entrada(conExistencia, "2", HOY.plusDays(10), null, null);

		solicitudNoAtendida(conExistencia)
				.andExpect(flash().attribute("mensajeError", "Producto S1-" + sufijo
						+ " no está agotado: solo se registran solicitudes de productos sin existencia."));
		mockMvc.perform(post("/alertas/solicitudes").session(operador).with(csrf()).param("productoId", "999999")
						.param("f", "agotados"))
				.andExpect(redirectedUrl("/alertas?tab=stock&f=agotados"))
				.andExpect(flash().attribute("mensajeError", "El producto no existe."));
	}

	@Test
	void indicadores_noCuentanComoVendiblesLosLotesQueYaEstabanVencidosAlIniciar() {
		LocalDate lunes = HOY.with(previousOrSame(DayOfWeek.MONDAY));
		IndicadorSemanaDto antes = semanaActual();
		long producto = producto("V1", false);
		loteRecibidoAntesDeLaSemana(producto, "5", lunes.minusDays(1), lunes);
		loteRecibidoAntesDeLaSemana(producto, "8", lunes.plusDays(30), lunes);

		IndicadorSemanaDto despues = semanaActual();

		// El lote que venció el domingo no estaba disponible para la venta el lunes: solo cuentan las 8 unidades.
		assertThat(despues.vendibleInicial().subtract(antes.vendibleInicial())).isEqualByComparingTo("8");
		assertThat(despues.entradas().subtract(antes.entradas())).isEqualByComparingTo("0");
	}

	@Test
	void cargaInicial_registraLasFilasValidasComoLotesConSuEntrada() throws Exception {
		producto("C1", false);
		producto("C2", false);
		jdbc.update("UPDATE producto SET perecedero = false WHERE codigo = ?", "C2-" + sufijo);
		String archivo = "codigo;cantidad;fecha_vencimiento;lote;costo\n"
				+ "C1-" + sufijo + ";6;" + HOY.plusDays(20) + ";CI-" + sufijo + ";2.500\n"
				+ "C2-" + sufijo + ";3,5;;;\n"
				+ "NOEXISTE-" + sufijo + ";1;;;\n";

		mockMvc.perform(multipart("/carga-inicial").file(new MockMultipartFile("archivo", "carga.csv", "text/csv",
						archivo.getBytes(StandardCharsets.UTF_8))).session(administrador).with(csrf()))
				.andExpect(redirectedUrl("/carga-inicial"));
		mockMvc.perform(get("/carga-inicial").session(administrador))
				.andExpect(content().string(containsString("✅ 2 válidas")))
				.andExpect(content().string(containsString("⛔ 1 con error")));
		mockMvc.perform(post("/carga-inicial/confirmar").session(administrador).with(csrf()))
				.andExpect(flash().attribute("mensajeExito", "Carga confirmada: 2 filas válidas registradas como entradas."));

		assertThat(jdbc.queryForObject("SELECT cantidad_actual || ' ' || costo_unitario || ' ' || estado FROM lote WHERE codigo_lote = ?",
				String.class, "CI-" + sufijo)).isEqualTo("6.00 2500 VIGENTE");
		assertThat(jdbc.queryForObject("""
				SELECT sum(l.cantidad_actual) FROM lote l JOIN producto p ON p.id = l.producto_id WHERE p.codigo = ?""",
				BigDecimal.class, "C2-" + sufijo)).isEqualByComparingTo("3.5");
		assertThat(jdbc.queryForObject("""
				SELECT count(*) FROM movimiento m JOIN lote l ON l.id = m.lote_id JOIN producto p ON p.id = l.producto_id
				WHERE p.codigo IN (?, ?) AND m.tipo = 'ENTRADA' AND m.observacion LIKE 'Carga inicial: fila % de carga.csv'""",
				Integer.class, "C1-" + sufijo, "C2-" + sufijo)).isEqualTo(2);
	}

	// ------------------------------------------------------------------ Apoyo

	private IndicadorSemanaDto semanaActual() {
		List<IndicadorSemanaDto> semanas = reporteService.indicadores(HOY, HOY, null, null).semanas();
		return semanas.get(semanas.size() - 1);
	}

	private ResultActions solicitudNoAtendida(long producto) throws Exception {
		return mockMvc.perform(post("/alertas/solicitudes").session(operador).with(csrf())
						.param("productoId", String.valueOf(producto)))
				.andExpect(redirectedUrl("/alertas?tab=stock"));
	}

	/** Lote con su entrada dos días antes del lunes de la semana. */
	private void loteRecibidoAntesDeLaSemana(long producto, String cantidad, LocalDate vence, LocalDate lunes) {
		long lote = jdbc.queryForObject("INSERT INTO lote (producto_id, fecha_vencimiento, cantidad_inicial) "
				+ "VALUES (?, ?, ?::numeric) RETURNING id", Long.class, producto, vence, cantidad);
		jdbc.update("INSERT INTO movimiento (lote_id, tipo, cantidad, referencia, usuario_id, fecha_hora) "
				+ "VALUES (?, 'ENTRADA', ?::numeric, ?, ?, ?)", lote, cantidad, UUID.randomUUID(), operadorId,
				Timestamp.from(lunes.minusDays(2).atStartOfDay(TiempoConfig.ZONA_COLOMBIA).toInstant()));
	}

	private long producto(String codigo, boolean altaRotacion) {
		ProductoForm form = new ProductoForm();
		form.setCodigo(codigo + "-" + sufijo);
		form.setNombre("Producto " + codigo + "-" + sufijo);
		form.setCategoriaId(categoriaId);
		form.setStockMinimo("1");
		form.setPerecedero(true);
		form.setAltaRotacion(altaRotacion);
		return productoService.crear(form).getId();
	}

	private void entrada(long producto, String cantidad, LocalDate vence, String codigoLote, String costo) {
		EntradaForm form = new EntradaForm();
		form.setProductoId(producto);
		form.setCantidad(cantidad);
		form.setFechaVencimiento(vence);
		form.setCodigoLote(codigoLote);
		form.setCostoUnitario(costo);
		movimientoService.registrarEntrada(form, operadorId);
	}

	/** Lote con fecha ya pasada y estado VIGENTE: como si la tarea diaria aún no hubiera corrido. */
	private long loteVencido(long producto, String cantidad, String codigo, Integer costo) {
		long lote = jdbc.queryForObject("INSERT INTO lote (producto_id, codigo_lote, fecha_vencimiento, cantidad_inicial, "
				+ "costo_unitario) VALUES (?, ?, ?, ?::numeric, ?) RETURNING id", Long.class, producto, codigo,
				HOY.minusDays(1), cantidad, costo);
		jdbc.update("INSERT INTO movimiento (lote_id, tipo, cantidad, referencia, usuario_id) VALUES (?, 'ENTRADA', ?::numeric, ?, ?)",
				lote, cantidad, UUID.randomUUID(), operadorId);
		return lote;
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

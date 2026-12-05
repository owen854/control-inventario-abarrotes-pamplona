package com.tienda.inventario;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.tienda.inventario.dto.vista.PanelInicioDto;
import com.tienda.inventario.service.AlertaService;

/** Los datos de demostración del perfil dev (db/demo) cargan completos, coherentes y una sola vez. */
@SpringBootTest(properties = "spring.flyway.locations=classpath:db/migration,classpath:db/demo")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class DatosDemostracionTest {

	/** La misma que documenta el encabezado de R__datos_de_demostracion.sql. */
	private static final String CLAVE_DEMO = "Tienda2026";

	@Container
	@ServiceConnection
	static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private JdbcTemplate jdbc;
	@Autowired
	private AlertaService alertaService;

	@Test
	void cargaUsuariosCatalogoYMovimientosQueCuadranConLosLotes() {
		assertThat(jdbc.queryForList("SELECT username || ':' || rol || ':' || activo FROM usuario ORDER BY username",
				String.class))
				.containsExactly("cruiz:OPERADOR:true", "dmorales:OPERADOR:true", "lperez:ADMIN:true", "mtorres:OPERADOR:false");
		assertThat(contar("SELECT count(*) FROM categoria")).isEqualTo(7);
		assertThat(contar("SELECT count(*) FROM proveedor")).isEqualTo(5);
		assertThat(contar("SELECT count(*) FROM producto")).isEqualTo(20);
		assertThat(contar("""
				SELECT count(*) FROM lote l WHERE l.cantidad_actual <> coalesce((SELECT sum(CASE WHEN m.tipo IN
					('ENTRADA', 'AJUSTE_POSITIVO') THEN m.cantidad ELSE -m.cantidad END) FROM movimiento m
					WHERE m.lote_id = l.id), 0)""")).isZero();
		assertThat(jdbc.queryForList("""
				SELECT p.nombre || '=' || coalesce(sum(l.cantidad_actual) FILTER (WHERE l.estado = 'VIGENTE'), 0)
				FROM producto p LEFT JOIN lote l ON l.producto_id = p.id
				WHERE p.codigo IN ('7709990000011', '7709990000042', '7709990000073', '7709990000103', '7709990000110')
				GROUP BY p.nombre ORDER BY p.nombre""", String.class))
				.containsExactly("Aceite de girasol 1 L=4.00", "Arroz blanco=18.00", "Huevos AA x 30=0",
						"Leche entera 1 L=10.00", "Panela 500 g=10.00");
		assertThat(jdbc.queryForList("SELECT tipo || '=' || sum(cantidad) FROM movimiento WHERE tipo NOT IN "
				+ "('ENTRADA', 'SALIDA_VENTA') GROUP BY tipo ORDER BY tipo", String.class))
				.containsExactly("AJUSTE_NEGATIVO=1.00", "AJUSTE_POSITIVO=1.00", "BAJA_DANO=1.00", "BAJA_OTRO=1.00",
						"BAJA_VENCIMIENTO=11.00");
		assertThat(contar("SELECT count(*) FROM movimiento WHERE movimiento_origen_id IS NOT NULL")).isEqualTo(1);
		assertThat(jdbc.queryForList("""
				SELECT p.nombre || (CASE WHEN e.fin IS NULL THEN ' abierto' ELSE ' cerrado' END) || ' ' || e.solicitudes_no_atendidas
				FROM evento_agotamiento e JOIN producto p ON p.id = e.producto_id ORDER BY e.inicio""", String.class))
				.containsExactly("Leche entera 1 L cerrado 4", "Pan tajado 500 g cerrado 6", "Gaseosa cola 1,5 L cerrado 0",
						"Papel higiénico x 4 abierto 1", "Huevos AA x 30 abierto 3");
	}

	@Test
	void elPanelDeInicioTieneAlertasDeCadaTipo() {
		PanelInicioDto panel = alertaService.panelInicio();

		assertThat(panel.agotados()).isEqualTo(2);
		assertThat(panel.bajoMinimo()).isEqualTo(6);
		assertThat(panel.proximos()).isEqualTo(6);
		assertThat(panel.vencidos()).isEqualTo(2);
	}

	@Test
	void losUsuariosActivosIngresanConLaClaveDeDemostracion() throws Exception {
		mockMvc.perform(formLogin().user("lperez").password(CLAVE_DEMO)).andExpect(authenticated().withUsername("lperez"));
		mockMvc.perform(formLogin().user("dmorales").password(CLAVE_DEMO)).andExpect(authenticated());
		mockMvc.perform(formLogin().user("mtorres").password(CLAVE_DEMO)).andExpect(unauthenticated());
	}

	@Test
	void volverACorrerElScriptNoDuplicaNada() throws IOException {
		long movimientos = contar("SELECT count(*) FROM movimiento");
		String script = new ClassPathResource("db/demo/R__datos_de_demostracion.sql").getContentAsString(UTF_8);

		jdbc.execute(script);

		assertThat(contar("SELECT count(*) FROM movimiento")).isEqualTo(movimientos);
		assertThat(contar("SELECT count(*) FROM usuario")).isEqualTo(4);
	}

	private long contar(String sql) {
		return jdbc.queryForObject(sql, Long.class);
	}

}

package com.tienda.inventario.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.tienda.inventario.PostgresDePruebaConfig;

/**
 * Reglas de V2__disparadores.sql probadas directamente con SQL sobre PostgreSQL.
 * Cada prueba se revierte al terminar.
 */
@SpringBootTest(properties = {
		"ADMIN_USER_INICIAL=admin-prueba",
		"ADMIN_PASSWORD_INICIAL=clave-de-prueba"
})
@Import(PostgresDePruebaConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@Transactional
class DisparadoresInventarioTest {

	private static final LocalDate HOY = LocalDate.of(2026, 11, 9);

	@Autowired
	private JdbcTemplate jdbc;

	private long producto;
	private long operador;
	private long administrador;

	@BeforeEach
	void crearDatosBase() {
		long categoria = id("INSERT INTO categoria (nombre) VALUES ('Lácteos') RETURNING id");
		producto = id("INSERT INTO producto (codigo, nombre, categoria_id, unidad_medida, stock_minimo, alta_rotacion) "
				+ "VALUES ('7701', 'Leche entera 1 L', ?, 'UND', 12, true) RETURNING id", categoria);
		operador = id("INSERT INTO usuario (nombre_completo, username, password_hash, rol) "
				+ "VALUES ('Ana Gómez', 'agomez', 'x', 'OPERADOR') RETURNING id");
		administrador = id("INSERT INTO usuario (nombre_completo, username, password_hash, rol) "
				+ "VALUES ('Luis Pérez', 'lperez', 'x', 'ADMIN') RETURNING id");
	}

	// ----------------------------------------------------------------- Entradas y ventas

	@Test
	void entrada_sumaLaCantidadAlLoteYLoDejaVigente() {
		long lote = loteConEntrada("24", HOY.plusDays(10));

		assertThat(cantidad(lote)).isEqualByComparingTo("24");
		assertThat(estado(lote)).isEqualTo("VIGENTE");
	}

	@Test
	void entrada_conCantidadDistintaALaInicial_esRechazada() {
		long lote = loteSinEntrada("10", HOY.plusDays(10));

		esperarError("IN005", () -> movimiento(lote, "ENTRADA", "8", operador, null));
		assertThat(cantidad(lote)).isEqualByComparingTo("0");
	}

	@Test
	void venta_descuentaDelLoteYLoMarcaAgotadoAlLlegarACero() {
		long lote = loteConEntrada("5", HOY.plusDays(10));

		movimiento(lote, "SALIDA_VENTA", "2", operador, null);
		assertThat(cantidad(lote)).isEqualByComparingTo("3");
		assertThat(estado(lote)).isEqualTo("VIGENTE");

		movimiento(lote, "SALIDA_VENTA", "3", operador, null);
		assertThat(cantidad(lote)).isEqualByComparingTo("0");
		assertThat(estado(lote)).isEqualTo("AGOTADO");
	}

	@Test
	void venta_aGranelConDecimales_seDescuentaExacta() {
		long lote = loteConEntrada("50", null);

		movimiento(lote, "SALIDA_VENTA", "2.5", operador, null);

		assertThat(cantidad(lote)).isEqualByComparingTo("47.5");
	}

	@Test
	void venta_mayorQueLaExistencia_esRechazadaSinCambiarElLote() {
		long lote = loteConEntrada("5", HOY.plusDays(10));

		esperarError("IN001", () -> movimiento(lote, "SALIDA_VENTA", "6", operador, null));
		assertThat(cantidad(lote)).isEqualByComparingTo("5");
	}

	// ----------------------------------------------------------------- Vencimientos y bajas

	@Test
	void marcarLotesVencidos_soloMarcaLosVigentesConFechaPasada() {
		long vencido = loteConEntrada("5", HOY.minusDays(1));
		long venceHoy = loteConEntrada("5", HOY);
		long sinFecha = loteConEntrada("5", null);

		Integer marcados = jdbc.queryForObject("SELECT marcar_lotes_vencidos(?)", Integer.class, HOY);

		assertThat(marcados).isEqualTo(1);
		assertThat(estado(vencido)).isEqualTo("VENCIDO");
		assertThat(estado(venceHoy)).isEqualTo("VIGENTE");
		assertThat(estado(sinFecha)).isEqualTo("VIGENTE");
	}

	@Test
	void venta_deLoteVencido_esRechazada() {
		long lote = loteConEntrada("5", HOY.minusDays(1));
		marcarVencidos();

		esperarError("IN002", () -> movimiento(lote, "SALIDA_VENTA", "1", operador, null));
	}

	@Test
	void loteVencido_soloSalePorBajaPorVencimientoYQuedaDadoDeBaja() {
		long lote = loteConEntrada("5", HOY.minusDays(1));
		marcarVencidos();

		esperarError("IN002", () -> movimiento(lote, "BAJA_DANO", "5", operador, null));

		movimiento(lote, "BAJA_VENCIMIENTO", "5", operador, null);
		assertThat(cantidad(lote)).isEqualByComparingTo("0");
		assertThat(estado(lote)).isEqualTo("DADO_DE_BAJA");
	}

	@Test
	void bajaPorDano_queDejaElLoteEnCero_loMarcaDadoDeBaja() {
		long lote = loteConEntrada("2", HOY.plusDays(10));

		movimiento(lote, "BAJA_DANO", "2", operador, null);

		assertThat(estado(lote)).isEqualTo("DADO_DE_BAJA");
	}

	@Test
	void bajaOtro_sinObservacion_esRechazada() {
		long lote = loteConEntrada("5", HOY.plusDays(10));

		esperarError("23514", () -> movimiento(lote, "BAJA_OTRO", "1", operador, "  "));
	}

	// ----------------------------------------------------------------- Ajustes

	@Test
	void ajuste_registradoPorUnOperador_esRechazado() {
		long lote = loteConEntrada("5", HOY.plusDays(10));

		esperarError("IN006", () -> movimiento(lote, "AJUSTE_NEGATIVO", "1", operador, "Conteo físico"));
	}

	@Test
	void ajustePositivo_delAdministrador_devuelveExistenciaAUnLoteAgotado() {
		long lote = loteConEntrada("3", HOY.plusDays(10));
		movimiento(lote, "SALIDA_VENTA", "3", operador, null);

		movimiento(lote, "AJUSTE_POSITIVO", "2", administrador, "Conteo físico: había 2 unidades");

		assertThat(cantidad(lote)).isEqualByComparingTo("2");
		assertThat(estado(lote)).isEqualTo("VIGENTE");
	}

	// ----------------------------------------------------------------- Integridad

	@Test
	void movimiento_noSePuedeModificarNiEliminar() {
		long lote = loteConEntrada("5", HOY.plusDays(10));
		long movimiento = id("SELECT id FROM movimiento WHERE lote_id = ?", lote);

		esperarError("IN003", () -> jdbc.update("UPDATE movimiento SET cantidad = 1 WHERE id = ?", movimiento));
		esperarError("IN003", () -> jdbc.update("DELETE FROM movimiento WHERE id = ?", movimiento));
	}

	@Test
	void existenciaDelLote_noSeCambiaPorFueraDeUnMovimiento() {
		long lote = loteConEntrada("5", HOY.plusDays(10));

		esperarError("IN004", () -> jdbc.update("UPDATE lote SET cantidad_actual = 99 WHERE id = ?", lote));
		esperarError("IN004", () -> jdbc.update("INSERT INTO lote (producto_id, cantidad_inicial, cantidad_actual) "
				+ "VALUES (?, 5, 5)", producto));
	}

	@Test
	void cantidadDelLote_esIgualALaSumaDeSusMovimientos() {
		long lote = loteConEntrada("20", HOY.plusDays(10));
		movimiento(lote, "SALIDA_VENTA", "7", operador, null);
		movimiento(lote, "BAJA_DANO", "1.5", operador, null);
		movimiento(lote, "AJUSTE_POSITIVO", "2", administrador, "Conteo físico");
		movimiento(lote, "AJUSTE_NEGATIVO", "0.5", administrador, "Conteo físico");

		BigDecimal suma = jdbc.queryForObject(
				"SELECT sum(CASE WHEN tipo IN ('ENTRADA', 'AJUSTE_POSITIVO') THEN cantidad ELSE -cantidad END) "
						+ "FROM movimiento WHERE lote_id = ?",
				BigDecimal.class, lote);

		assertThat(cantidad(lote)).isEqualByComparingTo(suma).isEqualByComparingTo("13");
	}

	// ----------------------------------------------------------------- Agotamientos (RF-28)

	@Test
	void agotamiento_seAbreAlLlegarACeroYSeCierraConLaSiguienteEntrada() {
		long lote = loteConEntrada("3", HOY.plusDays(10));

		movimiento(lote, "SALIDA_VENTA", "3", operador, null);
		assertThat(eventosAbiertos()).isEqualTo(1);

		loteConEntrada("12", HOY.plusDays(20));
		assertThat(eventosAbiertos()).isZero();
		assertThat(eventosCerrados()).isEqualTo(1);
	}

	@Test
	void agotamiento_noSeAbreMientrasOtroLoteVigenteTengaExistencia() {
		long primero = loteConEntrada("2", HOY.plusDays(5));
		loteConEntrada("5", HOY.plusDays(15));

		movimiento(primero, "SALIDA_VENTA", "2", operador, null);

		assertThat(eventosAbiertos()).isZero();
	}

	@Test
	void agotamiento_seAbreCuandoSeVenceElUltimoLoteVigente() {
		loteConEntrada("4", HOY.minusDays(1));

		marcarVencidos();

		assertThat(eventosAbiertos()).isEqualTo(1);
	}

	@Test
	void agotamiento_noDuplicaElEventoAbierto() {
		long primero = loteConEntrada("1", HOY.plusDays(5));
		long segundo = loteConEntrada("1", HOY.plusDays(6));

		movimiento(primero, "SALIDA_VENTA", "1", operador, null);
		movimiento(segundo, "SALIDA_VENTA", "1", operador, null);
		marcarVencidos();

		assertThat(eventosAbiertos()).isEqualTo(1);
	}

	// ----------------------------------------------------------------- Utilidades

	private long loteSinEntrada(String cantidad, LocalDate vence) {
		return id("INSERT INTO lote (producto_id, fecha_vencimiento, cantidad_inicial) VALUES (?, ?, ?) RETURNING id",
				producto, vence, new BigDecimal(cantidad));
	}

	private long loteConEntrada(String cantidad, LocalDate vence) {
		long lote = loteSinEntrada(cantidad, vence);
		movimiento(lote, "ENTRADA", cantidad, operador, null);
		return lote;
	}

	private void movimiento(long lote, String tipo, String cantidad, long usuario, String observacion) {
		jdbc.update("INSERT INTO movimiento (lote_id, tipo, cantidad, referencia, usuario_id, observacion) "
				+ "VALUES (?, ?, ?, ?, ?, ?)", lote, tipo, new BigDecimal(cantidad), UUID.randomUUID(), usuario, observacion);
	}

	private void marcarVencidos() {
		jdbc.queryForObject("SELECT marcar_lotes_vencidos(?)", Integer.class, HOY);
	}

	private BigDecimal cantidad(long lote) {
		return jdbc.queryForObject("SELECT cantidad_actual FROM lote WHERE id = ?", BigDecimal.class, lote);
	}

	private String estado(long lote) {
		return jdbc.queryForObject("SELECT estado FROM lote WHERE id = ?", String.class, lote);
	}

	private int eventosAbiertos() {
		return jdbc.queryForObject("SELECT count(*) FROM evento_agotamiento WHERE producto_id = ? AND fin IS NULL",
				Integer.class, producto);
	}

	private int eventosCerrados() {
		return jdbc.queryForObject("SELECT count(*) FROM evento_agotamiento WHERE producto_id = ? AND fin IS NOT NULL",
				Integer.class, producto);
	}

	private long id(String sql, Object... argumentos) {
		return jdbc.queryForObject(sql, Long.class, argumentos);
	}

	/** Ejecuta la acción dentro de un punto de guardado para que el error no anule la transacción de la prueba. */
	private void esperarError(String sqlState, Runnable accion) {
		jdbc.execute("SAVEPOINT antes_del_error");
		DataAccessException error = assertThrows(DataAccessException.class, accion::run);
		jdbc.execute("ROLLBACK TO SAVEPOINT antes_del_error");
		assertThat(sqlState(error)).isEqualTo(sqlState);
	}

	private static String sqlState(Throwable error) {
		for (Throwable causa = error; causa != null; causa = causa.getCause()) {
			if (causa instanceof SQLException sql) {
				return sql.getSQLState();
			}
		}
		return null;
	}

}

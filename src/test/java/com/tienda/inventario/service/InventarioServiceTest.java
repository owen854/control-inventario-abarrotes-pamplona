package com.tienda.inventario.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Las pruebas de existencias contra PostgreSQL están en ProductosYEntradasIntegracionTest; FEFO de ventas llega en el Sprint 3. */
class InventarioServiceTest {

	@Test
	void patronDeBusqueda_vaEnMinusculasYEscapaLosComodines() {
		assertThat(InventarioService.patronDeBusqueda("  Leche ")).isEqualTo("%leche%");
		assertThat(InventarioService.patronDeBusqueda("50%_off!")).isEqualTo("%50!%!_off!!%");
		assertThat(InventarioService.patronDeBusqueda(null)).isEqualTo("%%");
	}

}

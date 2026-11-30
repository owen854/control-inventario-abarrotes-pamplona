package com.tienda.inventario.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.tienda.inventario.dto.vista.AsignacionFefoDto;
import com.tienda.inventario.dto.vista.PlanSalidaDto;
import com.tienda.inventario.model.Lote;

/** Plan FEFO de las ventas (RN-01). El orden de los lotes lo da la consulta; aquí se prueba el reparto. */
class InventarioServiceTest {

	private static final LocalDate HOY = LocalDate.of(2026, 11, 9);

	@Test
	void planificar_consumePrimeroElLoteQueVenceAntes() {
		PlanSalidaDto plan = InventarioService.planificar(List.of(
				lote(1L, "L-0311", HOY.plusDays(1), "5"),
				lote(2L, "L-0318", HOY.plusDays(6), "8")), new BigDecimal("3"));

		assertThat(plan.asignaciones()).extracting(AsignacionFefoDto::codigoLote).containsExactly("L-0311");
		assertThat(plan.asignaciones().get(0).cantidad()).isEqualByComparingTo("3");
		assertThat(plan.isSuficiente()).isTrue();
	}

	@Test
	void planificar_unaVentaQueAbarcaVariosLotes_reparteEnOrdenFefo() {
		PlanSalidaDto plan = InventarioService.planificar(List.of(
				lote(1L, "L-0311", HOY.plusDays(1), "5"),
				lote(2L, "L-0318", HOY.plusDays(6), "8"),
				lote(3L, "L-0325", HOY.plusDays(13), "5")), new BigDecimal("10"));

		assertThat(plan.asignaciones()).extracting(AsignacionFefoDto::codigoLote).containsExactly("L-0311", "L-0318");
		assertThat(plan.asignaciones()).extracting(AsignacionFefoDto::cantidad)
				.usingElementComparator(BigDecimal::compareTo)
				.containsExactly(new BigDecimal("5"), new BigDecimal("5"));
		assertThat(plan.existencia()).isEqualByComparingTo("18");
	}

	@Test
	void planificar_losLotesSinFechaSalenDespuesSegunElOrdenRecibido() {
		PlanSalidaDto plan = InventarioService.planificar(List.of(
				lote(1L, "L-0701", null, "2.5"),
				lote(2L, "L-0702", null, "20")), new BigDecimal("4"));

		assertThat(plan.asignaciones()).extracting(AsignacionFefoDto::cantidad)
				.usingElementComparator(BigDecimal::compareTo)
				.containsExactly(new BigDecimal("2.5"), new BigDecimal("1.5"));
	}

	@Test
	void planificar_conExistenciaInsuficiente_informaLoQueFalta() {
		PlanSalidaDto plan = InventarioService.planificar(List.of(lote(1L, "L-0311", HOY, "5")), new BigDecimal("7"));

		assertThat(plan.isSuficiente()).isFalse();
		assertThat(plan.faltante()).isEqualByComparingTo("2");
		assertThat(plan.existencia()).isEqualByComparingTo("5");
	}

	@Test
	void planificar_sinLotes_noHayExistencia() {
		PlanSalidaDto plan = InventarioService.planificar(List.of(), new BigDecimal("1"));

		assertThat(plan.asignaciones()).isEmpty();
		assertThat(plan.existencia()).isEqualByComparingTo("0");
		assertThat(plan.isSuficiente()).isFalse();
	}

	@Test
	void patronDeBusqueda_vaEnMinusculasYEscapaLosComodines() {
		assertThat(InventarioService.patronDeBusqueda("  Leche ")).isEqualTo("%leche%");
		assertThat(InventarioService.patronDeBusqueda("50%_off!")).isEqualTo("%50!%!_off!!%");
		assertThat(InventarioService.patronDeBusqueda(null)).isEqualTo("%%");
	}

	static Lote lote(Long id, String codigo, LocalDate vence, String cantidad) {
		Lote lote = new Lote();
		lote.setId(id);
		lote.setCodigoLote(codigo);
		lote.setFechaVencimiento(vence);
		lote.setCantidadInicial(new BigDecimal(cantidad));
		ReflectionTestUtils.setField(lote, "cantidadActual", new BigDecimal(cantidad));
		return lote;
	}

}

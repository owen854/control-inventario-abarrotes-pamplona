package com.tienda.inventario.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tienda.inventario.dto.vista.BajaReporteDto;
import com.tienda.inventario.dto.vista.MovimientoVistaDto;
import com.tienda.inventario.dto.vista.TotalPorTipoDto;
import com.tienda.inventario.model.Movimiento;
import com.tienda.inventario.model.TipoMovimiento;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

	/**
	 * Historial de movimientos (RF-17), del más reciente al más antiguo. Producto y usuario en 0 significan
	 * "todos"; las fechas son el inicio y el fin (exclusivo) del rango en hora de Colombia.
	 */
	@Query(value = """
			select new com.tienda.inventario.dto.vista.MovimientoVistaDto(m.id, m.fechaHora, m.tipo, p.id, p.nombre,
				p.unidadMedida, l.id, l.codigoLote, m.cantidad, u.nombreCompleto, m.observacion)
			from Movimiento m join m.lote l join l.producto p join m.usuario u
			where m.fechaHora >= :desde and m.fechaHora < :hasta
				and (:productoId = 0 or p.id = :productoId)
				and (:usuarioId = 0 or u.id = :usuarioId)
				and m.tipo in :tipos
			order by m.fechaHora desc, m.id desc""",
			countQuery = """
			select count(m) from Movimiento m join m.lote l join l.producto p join m.usuario u
			where m.fechaHora >= :desde and m.fechaHora < :hasta
				and (:productoId = 0 or p.id = :productoId)
				and (:usuarioId = 0 or u.id = :usuarioId)
				and m.tipo in :tipos""")
	Page<MovimientoVistaDto> historial(@Param("desde") Instant desde, @Param("hasta") Instant hasta,
			@Param("productoId") long productoId, @Param("usuarioId") long usuarioId,
			@Param("tipos") Collection<TipoMovimiento> tipos, Pageable pagina);

	@Query("select m from Movimiento m join fetch m.lote l join fetch l.producto where m.id = :id")
	Optional<Movimiento> buscarConLote(@Param("id") Long id);

	/** Reporte de bajas (RF-26) en el rango [desde, hasta), del más reciente al más antiguo. */
	@Query("""
			select new com.tienda.inventario.dto.vista.BajaReporteDto(m.id, m.fechaHora, m.tipo, p.id, p.nombre,
				p.unidadMedida, l.id, l.codigoLote, m.cantidad, m.cantidad * l.costoUnitario, u.nombreCompleto)
			from Movimiento m join m.lote l join l.producto p join m.usuario u
			where m.fechaHora >= :desde and m.fechaHora < :hasta and m.tipo in :tipos
			order by m.fechaHora desc, m.id desc""")
	List<BajaReporteDto> bajas(@Param("desde") Instant desde, @Param("hasta") Instant hasta,
			@Param("tipos") Collection<TipoMovimiento> tipos);

	/** Cantidad movida por tipo en el rango [desde, hasta), para los indicadores del piloto (RF-29). */
	@Query("""
			select new com.tienda.inventario.dto.vista.TotalPorTipoDto(m.tipo, sum(m.cantidad))
			from Movimiento m
			where m.fechaHora >= :desde and m.fechaHora < :hasta
			group by m.tipo""")
	List<TotalPorTipoDto> totalesPorTipo(@Param("desde") Instant desde, @Param("hasta") Instant hasta);

	/** Unidades en la tienda en un instante: entradas y ajustes positivos menos todo lo demás. Null si no hay movimientos. */
	@Query("""
			select sum(case when m.tipo in (com.tienda.inventario.model.TipoMovimiento.ENTRADA,
					com.tienda.inventario.model.TipoMovimiento.AJUSTE_POSITIVO)
				then m.cantidad else 0 - m.cantidad end)
			from Movimiento m
			where m.fechaHora < :instante""")
	BigDecimal existenciaAl(@Param("instante") Instant instante);

}

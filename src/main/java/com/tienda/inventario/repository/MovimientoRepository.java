package com.tienda.inventario.repository;

import java.time.Instant;
import java.util.Collection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tienda.inventario.dto.vista.MovimientoVistaDto;
import com.tienda.inventario.model.Movimiento;
import com.tienda.inventario.model.TipoMovimiento;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

	/**
	 * Historial de movimientos (RF-17), del más reciente al más antiguo. Producto y usuario en 0 significan
	 * "todos"; las fechas son el inicio y el fin (exclusivo) del rango en hora de Colombia.
	 */
	@Query(value = """
			select new com.tienda.inventario.dto.vista.MovimientoVistaDto(m.id, m.fechaHora, m.tipo, p.id, p.nombre,
				p.unidadMedida, l.id, l.codigoLote, m.cantidad, u.nombreCompleto)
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

}

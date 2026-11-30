package com.tienda.inventario.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tienda.inventario.model.Lote;

import jakarta.persistence.LockModeType;

public interface LoteRepository extends JpaRepository<Lote, Long> {

	/** Orden FEFO (RN-01): primero el que vence antes; los lotes sin fecha, al final por fecha de ingreso. */
	@Query("""
			select l from Lote l
			where l.producto.id = :productoId and l.cantidadActual > 0
			order by l.fechaVencimiento asc nulls last, l.fechaIngreso asc, l.id asc""")
	List<Lote> lotesConExistenciaEnOrdenFefo(@Param("productoId") Long productoId);

	@Query("select count(l) from Lote l where l.producto.id = :productoId and l.cantidadActual = 0")
	long contarLotesSinExistencia(@Param("productoId") Long productoId);

	/** Lotes ya en cero, del ingreso más reciente al más antiguo: un conteo físico puede encontrar unidades (RF-18). */
	@Query("""
			select l from Lote l
			where l.producto.id = :productoId and l.cantidadActual = 0
			order by l.fechaIngreso desc, l.id desc""")
	List<Lote> lotesSinExistenciaRecientes(@Param("productoId") Long productoId, Pageable pagina);

	/** Lotes que se pueden vender hoy (RN-01, RN-03), en orden FEFO. Para la vista previa de la venta. */
	@Query("""
			select l from Lote l
			where l.producto.id = :productoId and l.cantidadActual > 0
				and l.estado = com.tienda.inventario.model.EstadoLote.VIGENTE
				and (l.fechaVencimiento is null or l.fechaVencimiento >= :hoy)
			order by l.fechaVencimiento asc nulls last, l.fechaIngreso asc, l.id asc""")
	List<Lote> lotesVendiblesEnOrdenFefo(@Param("productoId") Long productoId, @Param("hoy") LocalDate hoy);

	/** Igual que {@link #lotesVendiblesEnOrdenFefo}, pero bloquea los lotes hasta terminar la venta. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select l from Lote l
			where l.producto.id = :productoId and l.cantidadActual > 0
				and l.estado = com.tienda.inventario.model.EstadoLote.VIGENTE
				and (l.fechaVencimiento is null or l.fechaVencimiento >= :hoy)
			order by l.fechaVencimiento asc nulls last, l.fechaIngreso asc, l.id asc""")
	List<Lote> bloquearLotesVendiblesEnOrdenFefo(@Param("productoId") Long productoId, @Param("hoy") LocalDate hoy);

	/** Lotes con existencia de productos activos que vencen hasta la fecha límite o ya vencieron (RF-20). */
	@Query("""
			select l from Lote l join fetch l.producto p
			where l.cantidadActual > 0 and p.activo = true and l.fechaVencimiento is not null
				and (l.estado = com.tienda.inventario.model.EstadoLote.VENCIDO or l.fechaVencimiento <= :limite)
			order by l.fechaVencimiento asc, l.id asc""")
	List<Lote> lotesParaAlertaDeVencimiento(@Param("limite") LocalDate limite);

	@Query("select l from Lote l join fetch l.producto where l.id = :id")
	Optional<Lote> buscarConProducto(@Param("id") Long id);

	/** Igual que {@link #buscarConProducto}, pero bloquea el lote hasta terminar el ajuste. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select l from Lote l join fetch l.producto where l.id = :id")
	Optional<Lote> bloquearConProducto(@Param("id") Long id);

	/** Tarea diaria (RF-22): función de V2__disparadores.sql. Devuelve cuántos lotes marcó como vencidos. */
	@Query(value = "select marcar_lotes_vencidos(:hoy)", nativeQuery = true)
	int marcarVencidos(@Param("hoy") LocalDate hoy);

	/** Existencia vendible del producto (RF-15): lotes VIGENTE que no han vencido a la fecha de hoy. */
	@Query("""
			select sum(l.cantidadActual) from Lote l
			where l.producto.id = :productoId
				and l.estado = com.tienda.inventario.model.EstadoLote.VIGENTE
				and (l.fechaVencimiento is null or l.fechaVencimiento >= :hoy)""")
	BigDecimal sumarExistenciaVendible(@Param("productoId") Long productoId, @Param("hoy") LocalDate hoy);

}

package com.tienda.inventario.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tienda.inventario.model.Lote;

public interface LoteRepository extends JpaRepository<Lote, Long> {

	/** Orden FEFO (RN-01): primero el que vence antes; los lotes sin fecha, al final por fecha de ingreso. */
	@Query("""
			select l from Lote l
			where l.producto.id = :productoId and l.cantidadActual > 0
			order by l.fechaVencimiento asc nulls last, l.fechaIngreso asc, l.id asc""")
	List<Lote> lotesConExistenciaEnOrdenFefo(@Param("productoId") Long productoId);

	@Query("select count(l) from Lote l where l.producto.id = :productoId and l.cantidadActual = 0")
	long contarLotesSinExistencia(@Param("productoId") Long productoId);

	/** Existencia vendible del producto (RF-15): lotes VIGENTE que no han vencido a la fecha de hoy. */
	@Query("""
			select sum(l.cantidadActual) from Lote l
			where l.producto.id = :productoId
				and l.estado = com.tienda.inventario.model.EstadoLote.VIGENTE
				and (l.fechaVencimiento is null or l.fechaVencimiento >= :hoy)""")
	BigDecimal sumarExistenciaVendible(@Param("productoId") Long productoId, @Param("hoy") LocalDate hoy);

}

package com.tienda.inventario.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tienda.inventario.dto.vista.ExistenciaProductoDto;
import com.tienda.inventario.dto.vista.ExistenciaValorizadaDto;
import com.tienda.inventario.dto.vista.OpcionProductoDto;
import com.tienda.inventario.model.Producto;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

	boolean existsByCodigo(String codigo);

	boolean existsByCodigoAndIdNot(String codigo, Long id);

	@Query("select p from Producto p join fetch p.categoria left join fetch p.proveedor where p.id = :id")
	Optional<Producto> buscarConCategoriaYProveedor(@Param("id") Long id);

	/**
	 * Productos con su existencia vendible: suma de lotes VIGENTE que no han vencido a la fecha de hoy.
	 * El patrón ya viene en minúsculas, con comodines y escapado con '!'.
	 */
	@Query(value = """
			select new com.tienda.inventario.dto.vista.ExistenciaProductoDto(p.id, p.codigo, p.nombre, c.nombre,
				p.unidadMedida, p.stockMinimo, p.altaRotacion, p.activo, sum(l.cantidadActual))
			from Producto p join p.categoria c
				left join Lote l on l.producto = p
					and l.estado = com.tienda.inventario.model.EstadoLote.VIGENTE
					and (l.fechaVencimiento is null or l.fechaVencimiento >= :hoy)
			where (lower(p.nombre) like :patron escape '!' or lower(p.codigo) like :patron escape '!')
				and (:categoriaId is null or c.id = :categoriaId)
				and (p.activo = true or :incluirInactivos = true)
			group by p.id, p.codigo, p.nombre, c.nombre, p.unidadMedida, p.stockMinimo, p.altaRotacion, p.activo
			order by lower(p.nombre), p.id""",
			countQuery = """
			select count(p) from Producto p join p.categoria c
			where (lower(p.nombre) like :patron escape '!' or lower(p.codigo) like :patron escape '!')
				and (:categoriaId is null or c.id = :categoriaId)
				and (p.activo = true or :incluirInactivos = true)""")
	Page<ExistenciaProductoDto> buscarExistencias(@Param("patron") String patron, @Param("categoriaId") Long categoriaId,
			@Param("incluirInactivos") boolean incluirInactivos, @Param("hoy") LocalDate hoy, Pageable pagina);

	/** Existencia vendible de todos los productos activos, para las alertas de stock (RF-19). */
	@Query("""
			select new com.tienda.inventario.dto.vista.ExistenciaProductoDto(p.id, p.codigo, p.nombre, c.nombre,
				p.unidadMedida, p.stockMinimo, p.altaRotacion, p.activo, sum(l.cantidadActual))
			from Producto p join p.categoria c
				left join Lote l on l.producto = p
					and l.estado = com.tienda.inventario.model.EstadoLote.VIGENTE
					and (l.fechaVencimiento is null or l.fechaVencimiento >= :hoy)
			where p.activo = true
			group by p.id, p.codigo, p.nombre, c.nombre, p.unidadMedida, p.stockMinimo, p.altaRotacion, p.activo""")
	List<ExistenciaProductoDto> existenciasDeActivos(@Param("hoy") LocalDate hoy);

	/** Productos activos con al menos un lote con existencia: los que se pueden dar de baja (RF-14). */
	@Query("""
			select p from Producto p
			where p.activo = true
				and exists (select 1 from Lote l where l.producto = p and l.cantidadActual > 0)
			order by p.nombre""")
	List<Producto> productosConExistencia();

	List<Producto> findAllByOrderByNombreAsc();

	Optional<Producto> findByCodigo(String codigo);

	/**
	 * Reporte de existencias (RF-24): productos activos por categoría con su existencia vendible y su valor
	 * según el costo de cada lote. Categoría en 0 significa "todas".
	 */
	@Query("""
			select new com.tienda.inventario.dto.vista.ExistenciaValorizadaDto(p.id, p.codigo, p.nombre, c.nombre,
				p.unidadMedida, p.stockMinimo, sum(l.cantidadActual), sum(l.cantidadActual * l.costoUnitario))
			from Producto p join p.categoria c
				left join Lote l on l.producto = p
					and l.estado = com.tienda.inventario.model.EstadoLote.VIGENTE
					and (l.fechaVencimiento is null or l.fechaVencimiento >= :hoy)
			where p.activo = true and (:categoriaId = 0 or c.id = :categoriaId)
			group by p.id, p.codigo, p.nombre, c.nombre, p.unidadMedida, p.stockMinimo
			order by lower(c.nombre), lower(p.nombre), p.id""")
	List<ExistenciaValorizadaDto> existenciasValorizadas(@Param("hoy") LocalDate hoy,
			@Param("categoriaId") long categoriaId);

	@Query("""
			select new com.tienda.inventario.dto.vista.OpcionProductoDto(p.id, p.nombre, p.codigo, p.unidadMedida,
				p.perecedero, pr.id)
			from Producto p left join p.proveedor pr
			where p.activo = true
			order by lower(p.nombre)""")
	List<OpcionProductoDto> listarOpcionesActivas();

}

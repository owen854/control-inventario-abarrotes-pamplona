package com.tienda.inventario.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.tienda.inventario.dto.vista.CategoriaResumenDto;
import com.tienda.inventario.model.Categoria;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

	boolean existsByNombreIgnoreCase(String nombre);

	boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

	List<Categoria> findAllByOrderByNombreAsc();

	@Query("""
			select new com.tienda.inventario.dto.vista.CategoriaResumenDto(c.id, c.nombre, c.activa, count(p.id))
			from Categoria c left join Producto p on p.categoria = c
			group by c.id, c.nombre, c.activa
			order by lower(c.nombre)""")
	List<CategoriaResumenDto> listarConCantidadDeProductos();

}

package com.tienda.inventario.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tienda.inventario.model.Proveedor;

public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

	List<Proveedor> findAllByOrderByNombreAsc();

	List<Proveedor> findByActivoTrueOrderByNombreAsc();

}

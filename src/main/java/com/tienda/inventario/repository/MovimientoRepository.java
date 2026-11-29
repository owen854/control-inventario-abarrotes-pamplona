package com.tienda.inventario.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tienda.inventario.model.Movimiento;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {
}

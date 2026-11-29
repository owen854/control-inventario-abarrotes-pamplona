package com.tienda.inventario.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tienda.inventario.model.EventoAgotamiento;

public interface EventoAgotamientoRepository extends JpaRepository<EventoAgotamiento, Long> {
}

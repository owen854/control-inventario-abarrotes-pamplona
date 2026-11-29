package com.tienda.inventario.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tienda.inventario.model.ParametroSistema;

public interface ParametroSistemaRepository extends JpaRepository<ParametroSistema, String> {
}

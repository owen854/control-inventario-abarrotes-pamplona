package com.tienda.inventario.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tienda.inventario.model.Categoria;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {
}

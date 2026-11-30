package com.tienda.inventario.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tienda.inventario.model.Rol;
import com.tienda.inventario.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

	Optional<Usuario> findByUsernameIgnoreCase(String username);

	boolean existsByUsernameIgnoreCase(String username);

	boolean existsByUsernameIgnoreCaseAndIdNot(String username, Long id);

	boolean existsByRol(Rol rol);

	long countByRolAndActivoTrue(Rol rol);

	List<Usuario> findAllByOrderByNombreCompletoAsc();

}

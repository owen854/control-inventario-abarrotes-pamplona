package com.tienda.inventario.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tienda.inventario.model.EventoAgotamiento;

public interface EventoAgotamientoRepository extends JpaRepository<EventoAgotamiento, Long> {

	/** Inicio de los agotamientos de productos de alta rotación en el rango [desde, hasta): base del indicador AG (RF-29). */
	@Query("""
			select e.inicio from EventoAgotamiento e join e.producto p
			where p.altaRotacion = true and e.inicio >= :desde and e.inicio < :hasta""")
	List<Instant> iniciosDeAltaRotacion(@Param("desde") Instant desde, @Param("hasta") Instant hasta);

}

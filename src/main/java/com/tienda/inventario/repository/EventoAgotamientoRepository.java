package com.tienda.inventario.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tienda.inventario.model.EventoAgotamiento;

public interface EventoAgotamientoRepository extends JpaRepository<EventoAgotamiento, Long> {

	/**
	 * Inicio de los agotamientos que cuentan para el indicador AG (Tabla 7.1 del anteproyecto): productos de alta
	 * rotación, con al menos una solicitud no atendida, que empezaron en el rango [desde, hasta).
	 */
	@Query("""
			select e.inicio from EventoAgotamiento e join e.producto p
			where p.altaRotacion = true and e.solicitudesNoAtendidas > 0
				and e.inicio >= :desde and e.inicio < :hasta""")
	List<Instant> iniciosQueCuentanParaAg(@Param("desde") Instant desde, @Param("hasta") Instant hasta);

	/**
	 * Suma una solicitud no atendida al agotamiento abierto del producto (RF-32). Devuelve 0 si el producto no tiene un
	 * agotamiento abierto. Es SQL nativo porque la entidad es de solo lectura para Hibernate.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(value = """
			UPDATE evento_agotamiento SET solicitudes_no_atendidas = solicitudes_no_atendidas + 1
			WHERE producto_id = :productoId AND fin IS NULL""", nativeQuery = true)
	int sumarSolicitudNoAtendida(@Param("productoId") Long productoId);

	/**
	 * Abre el agotamiento con su primera solicitud cuando el producto no tiene existencia vendible pero tampoco un
	 * agotamiento abierto: producto que nunca tuvo lotes o cuyos lotes vencieron y la tarea diaria aún no los marca.
	 * Si otro usuario lo abrió al mismo tiempo, suma la solicitud a ese.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(value = """
			INSERT INTO evento_agotamiento (producto_id, inicio, solicitudes_no_atendidas) VALUES (:productoId, now(), 1)
			ON CONFLICT (producto_id) WHERE fin IS NULL
			DO UPDATE SET solicitudes_no_atendidas = evento_agotamiento.solicitudes_no_atendidas + 1""", nativeQuery = true)
	int abrirConUnaSolicitud(@Param("productoId") Long productoId);

	@Query("select e.solicitudesNoAtendidas from EventoAgotamiento e where e.producto.id = :productoId and e.fin is null")
	Optional<Integer> solicitudesDelAgotamientoAbierto(@Param("productoId") Long productoId);

	/** Producto y solicitudes de cada agotamiento abierto con al menos una, para mostrarlas en Alertas. */
	@Query("select e.producto.id, e.solicitudesNoAtendidas from EventoAgotamiento e where e.fin is null and e.solicitudesNoAtendidas > 0")
	List<Object[]> solicitudesDeLosAgotamientosAbiertos();

}

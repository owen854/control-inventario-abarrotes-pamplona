package com.tienda.inventario.model;

import java.time.Instant;

import org.hibernate.annotations.Immutable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Solo lectura: los eventos los abren y cierran los disparadores (RF-28). Las solicitudes no atendidas (RF-32) se
// suman con una consulta de actualización en EventoAgotamientoRepository.
@Entity
@Immutable
@Table(name = "evento_agotamiento")
@Getter
@NoArgsConstructor
public class EventoAgotamiento {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "producto_id", nullable = false)
	private Producto producto;

	@Column(nullable = false)
	private Instant inicio;

	private Instant fin;

	/** Clientes que pidieron el producto durante el agotamiento y no se les pudo vender (RF-32). */
	@Column(name = "solicitudes_no_atendidas", nullable = false)
	private int solicitudesNoAtendidas;

}

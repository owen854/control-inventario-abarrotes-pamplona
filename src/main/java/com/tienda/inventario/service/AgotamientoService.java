package com.tienda.inventario.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.exception.NegocioException;
import com.tienda.inventario.exception.RecursoNoEncontradoException;
import com.tienda.inventario.model.Producto;
import com.tienda.inventario.repository.EventoAgotamientoRepository;
import com.tienda.inventario.repository.LoteRepository;
import com.tienda.inventario.repository.ProductoRepository;

import lombok.RequiredArgsConstructor;

/**
 * Solicitudes no atendidas durante un agotamiento (RF-32). Con ellas el indicador AG cuenta solo los agotamientos en
 * los que un cliente pidió el producto y no se le pudo vender, como el instrumento de medición.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AgotamientoService {

	private final EventoAgotamientoRepository eventoAgotamientoRepository;
	private final ProductoRepository productoRepository;
	private final LoteRepository loteRepository;
	private final Clock clock;

	public record SolicitudRegistrada(String producto, int solicitudes) {
	}

	@Transactional
	public SolicitudRegistrada registrarSolicitudNoAtendida(Long productoId) {
		Producto producto = productoRepository.findById(productoId)
				.orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe."));
		if (eventoAgotamientoRepository.sumarSolicitudNoAtendida(productoId) == 0) {
			BigDecimal existencia = loteRepository.sumarExistenciaVendible(productoId, LocalDate.now(clock));
			if (existencia != null && existencia.signum() > 0) {
				throw new NegocioException(producto.getNombre()
						+ " no está agotado: solo se registran solicitudes de productos sin existencia.");
			}
			eventoAgotamientoRepository.abrirConUnaSolicitud(productoId);
		}
		int solicitudes = eventoAgotamientoRepository.solicitudesDelAgotamientoAbierto(productoId).orElse(1);
		return new SolicitudRegistrada(producto.getNombre(), solicitudes);
	}

	/** Solicitudes no atendidas del agotamiento abierto de cada producto (solo los que tienen al menos una). */
	public Map<Long, Integer> solicitudesPorProducto() {
		return eventoAgotamientoRepository.solicitudesDeLosAgotamientosAbiertos().stream()
				.collect(Collectors.toMap(fila -> ((Number) fila[0]).longValue(), fila -> ((Number) fila[1]).intValue()));
	}

}

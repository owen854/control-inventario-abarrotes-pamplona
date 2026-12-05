package com.tienda.inventario.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.exception.NegocioException;
import com.tienda.inventario.exception.RecursoNoEncontradoException;
import com.tienda.inventario.model.Producto;
import com.tienda.inventario.repository.EventoAgotamientoRepository;
import com.tienda.inventario.repository.LoteRepository;
import com.tienda.inventario.repository.ProductoRepository;

@ExtendWith(MockitoExtension.class)
class AgotamientoServiceTest {

	private static final LocalDate HOY = LocalDate.of(2026, 12, 4);

	@Mock
	private EventoAgotamientoRepository eventoAgotamientoRepository;
	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private LoteRepository loteRepository;

	private AgotamientoService servicio;

	@BeforeEach
	void crearServicio() {
		Clock reloj = Clock.fixed(Instant.parse("2026-12-04T15:00:00Z"), TiempoConfig.ZONA_COLOMBIA);
		servicio = new AgotamientoService(eventoAgotamientoRepository, productoRepository, loteRepository, reloj);
	}

	@Test
	void registrarSolicitudNoAtendida_sumaUnaSolicitudAlAgotamientoAbierto() {
		when(productoRepository.findById(4L)).thenReturn(Optional.of(producto("Pan tajado")));
		when(eventoAgotamientoRepository.sumarSolicitudNoAtendida(4L)).thenReturn(1);
		when(eventoAgotamientoRepository.solicitudesDelAgotamientoAbierto(4L)).thenReturn(Optional.of(3));

		AgotamientoService.SolicitudRegistrada solicitud = servicio.registrarSolicitudNoAtendida(4L);

		assertThat(solicitud.producto()).isEqualTo("Pan tajado");
		assertThat(solicitud.solicitudes()).isEqualTo(3);
	}

	@Test
	void registrarSolicitudNoAtendida_sinAgotamientoAbiertoNiExistencia_abreElAgotamientoConLaSolicitud() {
		when(productoRepository.findById(4L)).thenReturn(Optional.of(producto("Pan tajado")));
		when(eventoAgotamientoRepository.sumarSolicitudNoAtendida(4L)).thenReturn(0);
		when(loteRepository.sumarExistenciaVendible(4L, HOY)).thenReturn(null);
		when(eventoAgotamientoRepository.solicitudesDelAgotamientoAbierto(4L)).thenReturn(Optional.of(1));

		AgotamientoService.SolicitudRegistrada solicitud = servicio.registrarSolicitudNoAtendida(4L);

		verify(eventoAgotamientoRepository).abrirConUnaSolicitud(4L);
		assertThat(solicitud.solicitudes()).isEqualTo(1);
	}

	@Test
	void registrarSolicitudNoAtendida_deProductoConExistencia_esRechazada() {
		when(productoRepository.findById(4L)).thenReturn(Optional.of(producto("Pan tajado")));
		when(eventoAgotamientoRepository.sumarSolicitudNoAtendida(4L)).thenReturn(0);
		when(loteRepository.sumarExistenciaVendible(4L, HOY)).thenReturn(new BigDecimal("3"));

		assertThatThrownBy(() -> servicio.registrarSolicitudNoAtendida(4L))
				.isInstanceOf(NegocioException.class)
				.hasMessage("Pan tajado no está agotado: solo se registran solicitudes de productos sin existencia.");
		verify(eventoAgotamientoRepository, never()).abrirConUnaSolicitud(4L);
	}

	@Test
	void registrarSolicitudNoAtendida_deProductoInexistente_esRechazada() {
		when(productoRepository.findById(9L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> servicio.registrarSolicitudNoAtendida(9L))
				.isInstanceOf(RecursoNoEncontradoException.class);
		verify(eventoAgotamientoRepository, never()).sumarSolicitudNoAtendida(9L);
	}

	@Test
	void solicitudesPorProducto_devuelveLasSolicitudesDeCadaAgotamientoAbierto() {
		when(eventoAgotamientoRepository.solicitudesDeLosAgotamientosAbiertos())
				.thenReturn(List.of(new Object[] { 4L, 2 }, new Object[] { 7L, 1 }));

		assertThat(servicio.solicitudesPorProducto()).containsEntry(4L, 2).containsEntry(7L, 1).hasSize(2);
	}

	private static Producto producto(String nombre) {
		Producto producto = new Producto();
		producto.setNombre(nombre);
		return producto;
	}

}

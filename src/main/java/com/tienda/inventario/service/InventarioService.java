package com.tienda.inventario.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.dto.vista.ExistenciaProductoDto;
import com.tienda.inventario.repository.LoteRepository;
import com.tienda.inventario.repository.ProductoRepository;

import lombok.RequiredArgsConstructor;

/**
 * Existencias (RF-15, RF-16). La existencia vendible de un producto es la suma de sus lotes VIGENTE que no han
 * vencido a la fecha de hoy. La cantidad de cada lote la mantienen los disparadores de la base de datos.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventarioService {

	public static final int TAMANO_PAGINA = 20;

	private final ProductoRepository productoRepository;
	private final LoteRepository loteRepository;
	private final Clock clock;

	public Page<ExistenciaProductoDto> existencias(String busqueda, Long categoriaId, boolean incluirInactivos,
			int pagina) {
		return productoRepository.buscarExistencias(patronDeBusqueda(busqueda), categoriaId, incluirInactivos,
				LocalDate.now(clock), PageRequest.of(Math.max(pagina, 0), TAMANO_PAGINA));
	}

	public BigDecimal existenciaProducto(Long productoId) {
		BigDecimal existencia = loteRepository.sumarExistenciaVendible(productoId, LocalDate.now(clock));
		return existencia == null ? BigDecimal.ZERO : existencia;
	}

	/** Patrón LIKE en minúsculas con los comodines del usuario escapados con '!'. */
	static String patronDeBusqueda(String busqueda) {
		String texto = busqueda == null ? "" : busqueda.trim().toLowerCase(Locale.ROOT);
		String escapado = texto.replace("!", "!!").replace("%", "!%").replace("_", "!_");
		return "%" + escapado + "%";
	}

}

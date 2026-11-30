package com.tienda.inventario.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.dto.vista.AsignacionFefoDto;
import com.tienda.inventario.dto.vista.ExistenciaProductoDto;
import com.tienda.inventario.dto.vista.PlanSalidaDto;
import com.tienda.inventario.exception.RecursoNoEncontradoException;
import com.tienda.inventario.model.Lote;
import com.tienda.inventario.model.Producto;
import com.tienda.inventario.repository.LoteRepository;
import com.tienda.inventario.repository.ProductoRepository;

import lombok.RequiredArgsConstructor;

/**
 * Existencias (RF-15, RF-16) y plan FEFO de las ventas (RN-01). La existencia vendible de un producto es la suma
 * de sus lotes VIGENTE que no han vencido a la fecha de hoy. La cantidad de cada lote la mantienen los
 * disparadores de la base de datos.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventarioService {

	public static final int TAMANO_PAGINA = 20;
	static final int RESULTADOS_VENTA = 8;

	private final ProductoRepository productoRepository;
	private final LoteRepository loteRepository;
	private final Clock clock;

	public Page<ExistenciaProductoDto> existencias(String busqueda, Long categoriaId, boolean incluirInactivos,
			int pagina) {
		return productoRepository.buscarExistencias(patronDeBusqueda(busqueda), categoriaId, incluirInactivos,
				LocalDate.now(clock), PageRequest.of(Math.max(pagina, 0), TAMANO_PAGINA));
	}

	/** Paso 1 de la venta: hasta 8 productos activos que coinciden con el nombre o el código. */
	public List<ExistenciaProductoDto> buscarParaVenta(String busqueda) {
		return productoRepository.buscarExistencias(patronDeBusqueda(busqueda), null, false, LocalDate.now(clock),
				PageRequest.of(0, RESULTADOS_VENTA)).getContent();
	}

	public BigDecimal existenciaProducto(Long productoId) {
		BigDecimal existencia = loteRepository.sumarExistenciaVendible(productoId, LocalDate.now(clock));
		return existencia == null ? BigDecimal.ZERO : existencia;
	}

	/** Producto activo con su existencia vendible; para el paso 2 de la venta. */
	public ExistenciaProductoDto existenciaDeProductoActivo(Long productoId) {
		Producto producto = productoRepository.buscarConCategoriaYProveedor(productoId)
				.filter(Producto::isActivo)
				.orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe o está inactivo."));
		return new ExistenciaProductoDto(producto.getId(), producto.getCodigo(), producto.getNombre(),
				producto.getCategoria().getNombre(), producto.getUnidadMedida(), producto.getStockMinimo(),
				producto.isAltaRotacion(), producto.isActivo(), existenciaProducto(productoId));
	}

	/** Vista previa de la venta: qué sale de cada lote vendible, primero el que vence antes. */
	public PlanSalidaDto planificarSalidaFefo(Long productoId, BigDecimal cantidad) {
		return planificar(loteRepository.lotesVendiblesEnOrdenFefo(productoId, LocalDate.now(clock)), cantidad);
	}

	/** Reparte la cantidad entre los lotes en el orden recibido (ya viene en orden FEFO). */
	public static PlanSalidaDto planificar(List<Lote> lotesEnOrdenFefo, BigDecimal cantidad) {
		BigDecimal restante = cantidad;
		BigDecimal existencia = BigDecimal.ZERO;
		List<AsignacionFefoDto> asignaciones = new ArrayList<>();
		for (Lote lote : lotesEnOrdenFefo) {
			existencia = existencia.add(lote.getCantidadActual());
			if (restante.signum() > 0) {
				BigDecimal sale = lote.getCantidadActual().min(restante);
				asignaciones.add(new AsignacionFefoDto(lote.getId(), lote.getCodigoLote(), lote.getFechaVencimiento(), sale));
				restante = restante.subtract(sale);
			}
		}
		return new PlanSalidaDto(asignaciones, existencia, restante.max(BigDecimal.ZERO));
	}

	/** Patrón LIKE en minúsculas con los comodines del usuario escapados con '!'. */
	static String patronDeBusqueda(String busqueda) {
		String texto = busqueda == null ? "" : busqueda.trim().toLowerCase(Locale.ROOT);
		String escapado = texto.replace("!", "!!").replace("%", "!%").replace("_", "!_");
		return "%" + escapado + "%";
	}

}

package com.tienda.inventario.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.dto.form.EntradaForm;
import com.tienda.inventario.dto.vista.OpcionProductoDto;
import com.tienda.inventario.exception.ValidacionException;
import com.tienda.inventario.model.Lote;
import com.tienda.inventario.model.Movimiento;
import com.tienda.inventario.model.Producto;
import com.tienda.inventario.model.Proveedor;
import com.tienda.inventario.model.TipoMovimiento;
import com.tienda.inventario.model.UnidadMedida;
import com.tienda.inventario.repository.LoteRepository;
import com.tienda.inventario.repository.MovimientoRepository;
import com.tienda.inventario.repository.ProductoRepository;
import com.tienda.inventario.repository.ProveedorRepository;
import com.tienda.inventario.repository.UsuarioRepository;

import lombok.RequiredArgsConstructor;

/**
 * Casos de uso de movimientos. Cada uno es una transacción: aquí se crean el lote y el movimiento, y los
 * disparadores de V2__disparadores.sql aplican la cantidad al lote y cierran el evento de agotamiento.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class MovimientoService {

	private final ProductoRepository productoRepository;
	private final ProveedorRepository proveedorRepository;
	private final LoteRepository loteRepository;
	private final MovimientoRepository movimientoRepository;
	private final UsuarioRepository usuarioRepository;
	private final Clock clock;

	public record OpcionesEntrada(List<OpcionProductoDto> productos, List<Proveedor> proveedores) {
	}

	public record EntradaRegistrada(Long loteId, String codigoLote, BigDecimal cantidad, UnidadMedida unidad,
			String producto) {
	}

	@Transactional(readOnly = true)
	public OpcionesEntrada opcionesEntrada() {
		return new OpcionesEntrada(productoRepository.listarOpcionesActivas(),
				proveedorRepository.findByActivoTrueOrderByNombreAsc());
	}

	/**
	 * Reglas de la entrada que dependen del producto o de la fecha de hoy. Devuelve campo → mensaje y omite
	 * los campos cuyo formato ya es inválido.
	 */
	@Transactional(readOnly = true)
	public Map<String, String> validarEntrada(EntradaForm form) {
		Map<String, String> errores = new LinkedHashMap<>();
		Optional<Producto> producto = Optional.ofNullable(form.getProductoId())
				.flatMap(productoRepository::findById)
				.filter(Producto::isActivo);
		if (form.getProductoId() != null && producto.isEmpty()) {
			errores.put("productoId", "Selecciona un producto.");
		}
		BigDecimal cantidad = form.cantidadDecimal();
		if (cantidad != null && cantidad.signum() <= 0) {
			errores.put("cantidad", "Escribe una cantidad mayor que 0.");
		}
		LocalDate vence = form.getFechaVencimiento();
		if (vence == null && producto.map(Producto::isPerecedero).orElse(false)) {
			errores.put("fechaVencimiento", "La fecha de vencimiento es obligatoria para productos perecederos.");
		}
		if (vence != null && vence.isBefore(LocalDate.now(clock))) {
			errores.put("fechaVencimiento", "La fecha de vencimiento no puede ser anterior a hoy.");
		}
		if (form.getProveedorId() != null
				&& proveedorRepository.findById(form.getProveedorId()).filter(Proveedor::isActivo).isEmpty()) {
			errores.put("proveedorId", "Elige un proveedor activo.");
		}
		return errores;
	}

	/** Registra la compra (RF-12): crea el lote (RF-10) y su movimiento ENTRADA por la cantidad inicial. */
	public EntradaRegistrada registrarEntrada(EntradaForm form, Long usuarioId) {
		Map<String, String> errores = validarEntrada(form);
		if (form.getProductoId() == null) {
			errores.put("productoId", "Selecciona un producto.");
		}
		if (form.cantidadDecimal() == null) {
			errores.putIfAbsent("cantidad", "Escribe una cantidad mayor que 0.");
		}
		if (!errores.isEmpty()) {
			throw new ValidacionException(errores);
		}
		Producto producto = productoRepository.getReferenceById(form.getProductoId());
		Instant ahora = Instant.now(clock);

		Lote lote = new Lote();
		lote.setProducto(producto);
		lote.setProveedor(form.getProveedorId() != null ? proveedorRepository.getReferenceById(form.getProveedorId()) : null);
		lote.setCodigoLote(textoOpcional(form.getCodigoLote()));
		lote.setFechaVencimiento(form.getFechaVencimiento());
		lote.setFechaIngreso(ahora);
		lote.setCantidadInicial(form.cantidadDecimal());
		lote.setCostoUnitario(form.costoUnitarioEntero());
		loteRepository.save(lote);

		Movimiento entrada = new Movimiento();
		entrada.setLote(lote);
		entrada.setTipo(TipoMovimiento.ENTRADA);
		entrada.setCantidad(form.cantidadDecimal());
		entrada.setReferencia(UUID.randomUUID());
		entrada.setObservacion(textoOpcional(form.getObservacion()));
		entrada.setUsuario(usuarioRepository.getReferenceById(usuarioId));
		entrada.setFechaHora(ahora);
		movimientoRepository.save(entrada);

		return new EntradaRegistrada(lote.getId(), lote.getCodigoLote(), lote.getCantidadInicial(),
				producto.getUnidadMedida(), producto.getNombre());
	}

	private static String textoOpcional(String valor) {
		return valor == null || valor.isBlank() ? null : valor.trim();
	}

}

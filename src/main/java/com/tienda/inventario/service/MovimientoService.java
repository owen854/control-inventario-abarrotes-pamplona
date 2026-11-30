package com.tienda.inventario.service;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.config.FormatoVista;
import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.dto.form.AjusteForm;
import com.tienda.inventario.dto.form.BajaForm;
import com.tienda.inventario.dto.form.EntradaForm;
import com.tienda.inventario.dto.form.MotivoBaja;
import com.tienda.inventario.dto.form.VentaForm;
import com.tienda.inventario.dto.vista.AsignacionFefoDto;
import com.tienda.inventario.dto.vista.ExistenciaProductoDto;
import com.tienda.inventario.dto.vista.LoteVistaDto;
import com.tienda.inventario.dto.vista.MovimientoVistaDto;
import com.tienda.inventario.dto.vista.OpcionProductoDto;
import com.tienda.inventario.dto.vista.PlanSalidaDto;
import com.tienda.inventario.exception.CampoInvalidoException;
import com.tienda.inventario.exception.ExistenciaInsuficienteException;
import com.tienda.inventario.exception.NegocioException;
import com.tienda.inventario.exception.ValidacionException;
import com.tienda.inventario.model.Lote;
import com.tienda.inventario.model.Movimiento;
import com.tienda.inventario.model.Producto;
import com.tienda.inventario.model.Proveedor;
import com.tienda.inventario.model.TipoMovimiento;
import com.tienda.inventario.model.UnidadMedida;
import com.tienda.inventario.model.Usuario;
import com.tienda.inventario.repository.LoteRepository;
import com.tienda.inventario.repository.MovimientoRepository;
import com.tienda.inventario.repository.ProductoRepository;
import com.tienda.inventario.repository.ProveedorRepository;
import com.tienda.inventario.repository.UsuarioRepository;

import lombok.RequiredArgsConstructor;

/**
 * Casos de uso de movimientos. Cada uno es una transacción: aquí se crean los movimientos y los disparadores de
 * V2__disparadores.sql los aplican a los lotes, cambian sus estados y abren o cierran los agotamientos.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class MovimientoService {

	private static final Instant FIN_DE_LOS_TIEMPOS = Instant.parse("9999-12-31T00:00:00Z");

	private final ProductoRepository productoRepository;
	private final ProveedorRepository proveedorRepository;
	private final LoteRepository loteRepository;
	private final MovimientoRepository movimientoRepository;
	private final UsuarioRepository usuarioRepository;
	private final InventarioService inventarioService;
	private final LoteService loteService;
	private final Clock clock;

	public record OpcionesEntrada(List<OpcionProductoDto> productos, List<Proveedor> proveedores) {
	}

	public record EntradaRegistrada(Long loteId, String codigoLote, BigDecimal cantidad, UnidadMedida unidad,
			String producto) {
	}

	/** Lo que muestra la pantalla de venta en cada paso. Sin aviso, la venta se puede confirmar. */
	public record VistaVenta(String busqueda, List<ExistenciaProductoDto> resultados, ExistenciaProductoDto producto,
			String cantidad, PlanSalidaDto plan, String aviso) {

		public boolean isPuedeConfirmar() {
			return producto != null && aviso == null;
		}

	}

	public record VentaRegistrada(String producto, UnidadMedida unidad, BigDecimal cantidad,
			List<AsignacionFefoDto> asignaciones, boolean agotado) {
	}

	public record OpcionesBaja(List<Producto> productos, List<LoteVistaDto> lotes, UnidadMedida unidad) {
	}

	public record VistaBaja(BajaForm form, OpcionesBaja opciones, boolean prellenadoDesdeAlerta) {
	}

	public record BajaRegistrada(String producto, UnidadMedida unidad, BigDecimal cantidad, Long loteId,
			String codigoLote) {
	}

	public record OpcionesAjuste(List<OpcionProductoDto> productos, List<LoteVistaDto> lotes, UnidadMedida unidad) {
	}

	/** Formulario de ajuste; origen es el movimiento que se corrige, si se llegó desde el historial. */
	public record VistaAjuste(AjusteForm form, OpcionesAjuste opciones, MovimientoVistaDto origen) {
	}

	public record AjusteRegistrado(String producto, UnidadMedida unidad, TipoMovimiento tipo, BigDecimal cantidad,
			Long loteId, String codigoLote, BigDecimal existenciaLote) {
	}

	public record FiltroMovimientos(LocalDate desde, LocalDate hasta, Long productoId, TipoMovimiento tipo,
			Long usuarioId) {
	}

	public record OpcionesHistorial(List<Producto> productos, List<Usuario> usuarios, List<TipoMovimiento> tipos) {
	}

	// ------------------------------------------------------------------ Entradas (RF-10, RF-12)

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

		guardar(movimiento(lote, TipoMovimiento.ENTRADA, form.cantidadDecimal(), UUID.randomUUID(),
				textoOpcional(form.getObservacion()), usuarioId, ahora));

		return new EntradaRegistrada(lote.getId(), lote.getCodigoLote(), lote.getCantidadInicial(),
				producto.getUnidadMedida(), producto.getNombre());
	}

	// ------------------------------------------------------------------ Ventas (RF-13)

	@Transactional(readOnly = true)
	public VistaVenta prepararVenta(String busqueda, Long productoId, String cantidadTexto) {
		if (productoId == null) {
			return new VistaVenta(busqueda, inventarioService.buscarParaVenta(busqueda), null, null, null, null);
		}
		ExistenciaProductoDto producto = inventarioService.existenciaDeProductoActivo(productoId);
		String cantidad = cantidadTexto == null || cantidadTexto.isBlank() ? "1" : cantidadTexto.trim();
		BigDecimal pedida = cantidadDecimal(cantidad);
		String aviso = null;
		if (pedida == null || pedida.signum() <= 0) {
			aviso = "Escribe una cantidad mayor que 0.";
		} else if (producto.existencia().signum() <= 0) {
			aviso = "Producto agotado. No hay existencia disponible para vender.";
		} else if (pedida.compareTo(producto.existencia()) > 0) {
			aviso = "Solo hay " + FormatoVista.textoCantidad(producto.existencia(), producto.unidad()) + " disponibles.";
		}
		PlanSalidaDto plan = aviso == null ? inventarioService.planificarSalidaFefo(productoId, pedida) : null;
		return new VistaVenta(busqueda, List.of(), producto, cantidad, plan, aviso);
	}

	/**
	 * Venta por FEFO (RN-01): vuelve a planificar con los lotes bloqueados y crea un movimiento SALIDA_VENTA
	 * por cada lote afectado, todos con la misma referencia.
	 */
	public VentaRegistrada registrarVenta(VentaForm form, Long usuarioId) {
		Producto producto = productoActivo(form.getProductoId());
		BigDecimal cantidad = form.cantidadDecimal();
		if (cantidad == null || cantidad.signum() <= 0) {
			throw new CampoInvalidoException("cantidad", "Escribe una cantidad mayor que 0.");
		}
		List<Lote> lotes = loteRepository.bloquearLotesVendiblesEnOrdenFefo(producto.getId(), LocalDate.now(clock));
		PlanSalidaDto plan = InventarioService.planificar(lotes, cantidad);
		if (!plan.isSuficiente()) {
			throw new ExistenciaInsuficienteException(plan.existencia());
		}
		UUID referencia = UUID.randomUUID();
		Instant ahora = Instant.now(clock);
		for (AsignacionFefoDto asignacion : plan.asignaciones()) {
			guardar(movimiento(loteRepository.getReferenceById(asignacion.loteId()), TipoMovimiento.SALIDA_VENTA,
					asignacion.cantidad(), referencia, null, usuarioId, ahora));
		}
		return new VentaRegistrada(producto.getNombre(), producto.getUnidadMedida(), cantidad, plan.asignaciones(),
				plan.existencia().compareTo(cantidad) == 0);
	}

	// ------------------------------------------------------------------ Bajas (RF-14)

	@Transactional(readOnly = true)
	public OpcionesBaja opcionesBaja(Long productoId) {
		List<Producto> productos = productoRepository.productosConExistencia();
		UnidadMedida unidad = productos.stream()
				.filter(producto -> producto.getId().equals(productoId))
				.map(Producto::getUnidadMedida)
				.findFirst()
				.orElse(null);
		return new OpcionesBaja(productos, unidad == null ? List.of() : loteService.lotesConExistencia(productoId), unidad);
	}

	/** Formulario de baja; si viene desde una alerta de lote, lo deja prellenado. */
	@Transactional(readOnly = true)
	public VistaBaja prepararBaja(Long productoId, Long loteId) {
		BajaForm form = new BajaForm();
		form.setProductoId(productoId);
		boolean prellenado = false;
		Optional<Lote> lote = Optional.ofNullable(loteId)
				.flatMap(loteRepository::buscarConProducto)
				.filter(l -> l.getCantidadActual().signum() > 0);
		if (lote.isPresent()) {
			form.setProductoId(lote.get().getProducto().getId());
			form.setLoteId(lote.get().getId());
			form.setCantidad(lote.get().getCantidadActual().stripTrailingZeros().toPlainString().replace('.', ','));
			if (loteService.estadoHoy(lote.get()) == LoteVistaDto.Estado.VENCIDO) {
				form.setMotivo(MotivoBaja.VENCIMIENTO);
				prellenado = true;
			}
		}
		return new VistaBaja(form, opcionesBaja(form.getProductoId()), prellenado);
	}

	/** Reglas de la baja que dependen del lote. Devuelve campo → mensaje. */
	@Transactional(readOnly = true)
	public Map<String, String> validarBaja(BajaForm form) {
		Map<String, String> errores = new LinkedHashMap<>();
		if (form.getProductoId() != null
				&& productoRepository.findById(form.getProductoId()).filter(Producto::isActivo).isEmpty()) {
			errores.put("productoId", "Selecciona un producto.");
		}
		Optional<Lote> lote = Optional.ofNullable(form.getLoteId())
				.flatMap(loteRepository::buscarConProducto)
				.filter(l -> l.getProducto().getId().equals(form.getProductoId()));
		if (form.getLoteId() != null && lote.isEmpty()) {
			errores.put("loteId", "Selecciona el lote.");
		}
		BigDecimal cantidad = form.cantidadDecimal();
		if (cantidad != null && cantidad.signum() <= 0) {
			errores.put("cantidad", "Escribe una cantidad mayor que 0.");
		}
		if (lote.isPresent()) {
			Lote elegido = lote.get();
			if (cantidad != null && cantidad.compareTo(elegido.getCantidadActual()) > 0) {
				errores.put("cantidad", "El lote solo tiene "
						+ FormatoVista.textoCantidad(elegido.getCantidadActual(), elegido.getProducto().getUnidadMedida()) + ".");
			}
			if (form.getMotivo() != null && form.getMotivo() != MotivoBaja.VENCIMIENTO
					&& loteService.estadoHoy(elegido) == LoteVistaDto.Estado.VENCIDO) {
				errores.put("motivo", "Un lote vencido solo puede darse de baja por vencimiento.");
			}
			if (form.getMotivo() == MotivoBaja.VENCIMIENTO && elegido.getFechaVencimiento() == null) {
				errores.put("motivo", "Este lote no tiene fecha de vencimiento: elige otro motivo.");
			}
		}
		if (form.getMotivo() == MotivoBaja.OTRO && (form.getObservacion() == null || form.getObservacion().isBlank())) {
			errores.put("observacion", "Describe el motivo de la baja.");
		}
		return errores;
	}

	public BajaRegistrada registrarBaja(BajaForm form, Long usuarioId) {
		Map<String, String> errores = validarBaja(form);
		if (form.getProductoId() == null) {
			errores.put("productoId", "Selecciona un producto.");
		}
		if (form.getLoteId() == null) {
			errores.putIfAbsent("loteId", "Selecciona el lote.");
		}
		if (form.getMotivo() == null) {
			errores.putIfAbsent("motivo", "Elige el motivo de la baja.");
		}
		if (form.cantidadDecimal() == null) {
			errores.putIfAbsent("cantidad", "Escribe una cantidad mayor que 0.");
		}
		if (!errores.isEmpty()) {
			throw new ValidacionException(errores);
		}
		Lote lote = loteRepository.buscarConProducto(form.getLoteId()).orElseThrow();
		guardar(movimiento(lote, form.getMotivo().getTipo(), form.cantidadDecimal(), UUID.randomUUID(),
				textoOpcional(form.getObservacion()), usuarioId, Instant.now(clock)));
		return new BajaRegistrada(lote.getProducto().getNombre(), lote.getProducto().getUnidadMedida(),
				form.cantidadDecimal(), lote.getId(), lote.getCodigoLote());
	}

	// ------------------------------------------------------------------ Ajustes por conteo físico (RF-18)

	@Transactional(readOnly = true)
	public OpcionesAjuste opcionesAjuste(Long productoId) {
		List<OpcionProductoDto> productos = productoRepository.listarOpcionesActivas();
		UnidadMedida unidad = productos.stream()
				.filter(producto -> producto.id().equals(productoId))
				.map(OpcionProductoDto::unidad)
				.findFirst()
				.orElse(null);
		return new OpcionesAjuste(productos, unidad == null ? List.of() : loteService.lotesParaAjuste(productoId), unidad);
	}

	/** Formulario de ajuste: desde el historial llega con el movimiento a corregir (RN-06) y su lote elegidos. */
	@Transactional(readOnly = true)
	public VistaAjuste prepararAjuste(Long productoId, Long loteId, Long movimientoId) {
		AjusteForm form = new AjusteForm();
		form.setProductoId(productoId);
		MovimientoVistaDto origen = origenAjuste(movimientoId);
		Long loteElegido = loteId;
		if (origen != null) {
			form.setProductoId(origen.productoId());
			form.setMovimientoOrigenId(origen.id());
			loteElegido = origen.loteId();
		}
		Optional.ofNullable(loteElegido)
				.flatMap(loteRepository::buscarConProducto)
				.filter(lote -> lote.getProducto().getId().equals(form.getProductoId()))
				.ifPresent(lote -> {
					form.setLoteId(lote.getId());
					form.setCantidadSistema(lote.getCantidadActual().toPlainString());
				});
		return new VistaAjuste(form, opcionesAjuste(form.getProductoId()), origen);
	}

	@Transactional(readOnly = true)
	public MovimientoVistaDto origenAjuste(Long movimientoId) {
		return Optional.ofNullable(movimientoId)
				.flatMap(movimientoRepository::buscarConLote)
				.map(movimiento -> {
					Lote lote = movimiento.getLote();
					Producto producto = lote.getProducto();
					return new MovimientoVistaDto(movimiento.getId(), movimiento.getFechaHora(), movimiento.getTipo(),
							producto.getId(), producto.getNombre(), producto.getUnidadMedida(), lote.getId(),
							lote.getCodigoLote(), movimiento.getCantidad(), null, movimiento.getObservacion());
				})
				.orElse(null);
	}

	/** Reglas del ajuste que dependen del lote. Devuelve campo → mensaje. */
	@Transactional(readOnly = true)
	public Map<String, String> validarAjuste(AjusteForm form) {
		Map<String, String> errores = new LinkedHashMap<>();
		if (form.getProductoId() != null
				&& productoRepository.findById(form.getProductoId()).filter(Producto::isActivo).isEmpty()) {
			errores.put("productoId", "Selecciona un producto.");
		}
		Optional<Lote> lote = Optional.ofNullable(form.getLoteId())
				.flatMap(loteRepository::buscarConProducto)
				.filter(l -> l.getProducto().getId().equals(form.getProductoId()));
		if (form.getLoteId() != null && lote.isEmpty()) {
			errores.put("loteId", "Selecciona el lote.");
		}
		if (lote.isEmpty()) {
			return errores;
		}
		Lote elegido = lote.get();
		if (form.getMovimientoOrigenId() != null && movimientoRepository.buscarConLote(form.getMovimientoOrigenId())
				.filter(origen -> origen.getLote().getId().equals(elegido.getId())).isEmpty()) {
			errores.put("loteId", "Elige el lote del movimiento que corriges.");
		}
		BigDecimal contada = form.cantidadContadaDecimal();
		if (contada == null) {
			return errores;
		}
		BigDecimal actual = elegido.getCantidadActual();
		BigDecimal vista = form.cantidadSistemaDecimal();
		BigDecimal diferencia = contada.subtract(actual);
		if (vista == null || vista.compareTo(actual) != 0) {
			errores.put("cantidadContada", "La existencia del lote cambió mientras contabas: ahora tiene "
					+ FormatoVista.textoCantidad(actual, elegido.getProducto().getUnidadMedida()) + ". Revisa el conteo.");
		} else if (diferencia.signum() == 0) {
			errores.put("cantidadContada", "La cantidad contada es igual a la del sistema: no hay nada que ajustar.");
		} else if (diferencia.signum() < 0 && loteService.estadoHoy(elegido) == LoteVistaDto.Estado.VENCIDO) {
			errores.put("cantidadContada",
					"El lote está vencido: las unidades que faltan se registran como baja por vencimiento.");
		}
		return errores;
	}

	/**
	 * Registra la diferencia entre lo contado y el sistema como AJUSTE_POSITIVO o AJUSTE_NEGATIVO, con el lote
	 * bloqueado para que una venta simultánea no cambie la existencia a mitad del ajuste.
	 */
	public AjusteRegistrado registrarAjuste(AjusteForm form, Long usuarioId) {
		Optional.ofNullable(form.getLoteId()).ifPresent(loteRepository::bloquearConProducto);
		Map<String, String> errores = validarAjuste(form);
		if (form.getProductoId() == null) {
			errores.put("productoId", "Selecciona un producto.");
		}
		if (form.getLoteId() == null) {
			errores.putIfAbsent("loteId", "Selecciona el lote.");
		}
		if (form.cantidadContadaDecimal() == null) {
			errores.putIfAbsent("cantidadContada", "Escribe la cantidad que contaste.");
		}
		if (form.getMotivo() == null || form.getMotivo().isBlank()) {
			errores.putIfAbsent("motivo", "Escribe el motivo del ajuste.");
		}
		if (!errores.isEmpty()) {
			throw new ValidacionException(errores);
		}
		Lote lote = loteRepository.buscarConProducto(form.getLoteId()).orElseThrow();
		BigDecimal diferencia = form.cantidadContadaDecimal().subtract(lote.getCantidadActual());
		TipoMovimiento tipo = diferencia.signum() > 0 ? TipoMovimiento.AJUSTE_POSITIVO : TipoMovimiento.AJUSTE_NEGATIVO;
		Movimiento ajuste = movimiento(lote, tipo, diferencia.abs(), UUID.randomUUID(), form.getMotivo().trim(), usuarioId,
				Instant.now(clock));
		if (form.getMovimientoOrigenId() != null) {
			ajuste.setMovimientoOrigen(movimientoRepository.getReferenceById(form.getMovimientoOrigenId()));
		}
		guardar(ajuste);
		Producto producto = lote.getProducto();
		return new AjusteRegistrado(producto.getNombre(), producto.getUnidadMedida(), tipo, diferencia.abs(), lote.getId(),
				lote.getCodigoLote(), form.cantidadContadaDecimal());
	}

	// ------------------------------------------------------------------ Historial (RF-17)

	@Transactional(readOnly = true)
	public Page<MovimientoVistaDto> historial(FiltroMovimientos filtro, int pagina) {
		Instant desde = filtro.desde() == null ? Instant.EPOCH
				: filtro.desde().atStartOfDay(TiempoConfig.ZONA_COLOMBIA).toInstant();
		Instant hasta = filtro.hasta() == null ? FIN_DE_LOS_TIEMPOS
				: filtro.hasta().plusDays(1).atStartOfDay(TiempoConfig.ZONA_COLOMBIA).toInstant();
		return movimientoRepository.historial(desde, hasta, cero(filtro.productoId()), cero(filtro.usuarioId()),
				filtro.tipo() == null ? EnumSet.allOf(TipoMovimiento.class) : EnumSet.of(filtro.tipo()),
				PageRequest.of(Math.max(pagina, 0), InventarioService.TAMANO_PAGINA));
	}

	@Transactional(readOnly = true)
	public OpcionesHistorial opcionesHistorial() {
		return new OpcionesHistorial(productoRepository.findAllByOrderByNombreAsc(),
				usuarioRepository.findAllByOrderByNombreCompletoAsc(), List.of(TipoMovimiento.values()));
	}

	// ------------------------------------------------------------------ Apoyo

	private Producto productoActivo(Long productoId) {
		return Optional.ofNullable(productoId)
				.flatMap(productoRepository::findById)
				.filter(Producto::isActivo)
				.orElseThrow(() -> new CampoInvalidoException("productoId", "Selecciona un producto."));
	}

	private Movimiento movimiento(Lote lote, TipoMovimiento tipo, BigDecimal cantidad, UUID referencia,
			String observacion, Long usuarioId, Instant fechaHora) {
		Movimiento movimiento = new Movimiento();
		movimiento.setLote(lote);
		movimiento.setTipo(tipo);
		movimiento.setCantidad(cantidad);
		movimiento.setReferencia(referencia);
		movimiento.setObservacion(observacion);
		movimiento.setUsuario(usuarioRepository.getReferenceById(usuarioId));
		movimiento.setFechaHora(fechaHora);
		return movimiento;
	}

	/** Guarda el movimiento y traduce los rechazos de los disparadores (V2__disparadores.sql) a mensajes claros. */
	private void guardar(Movimiento movimiento) {
		try {
			movimientoRepository.saveAndFlush(movimiento);
		} catch (DataAccessException error) {
			String estado = sqlState(error);
			if ("IN001".equals(estado)) {
				throw new NegocioException("La existencia cambió mientras registrabas la operación. Revisa e intenta de nuevo.");
			}
			if ("IN002".equals(estado)) {
				throw new NegocioException("El lote ya no está disponible para esta operación.");
			}
			if ("IN006".equals(estado)) {
				throw new NegocioException("Solo el administrador registra ajustes de inventario.");
			}
			throw error;
		}
	}

	private static String sqlState(Throwable error) {
		for (Throwable causa = error; causa != null; causa = causa.getCause()) {
			if (causa instanceof SQLException sql) {
				return sql.getSQLState();
			}
		}
		return null;
	}

	private static BigDecimal cantidadDecimal(String texto) {
		VentaForm form = new VentaForm();
		form.setCantidad(texto);
		return form.cantidadDecimal();
	}

	private static long cero(Long id) {
		return id == null ? 0 : id;
	}

	private static String textoOpcional(String valor) {
		return valor == null || valor.isBlank() ? null : valor.trim();
	}

}

package com.tienda.inventario.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "lote")
@Getter
@Setter
@NoArgsConstructor
public class Lote {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "producto_id", nullable = false)
	private Producto producto;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "proveedor_id")
	private Proveedor proveedor;

	@Column(name = "codigo_lote", length = 40)
	private String codigoLote;

	@Column(name = "fecha_vencimiento")
	private LocalDate fechaVencimiento;

	@Column(name = "fecha_ingreso", nullable = false)
	private Instant fechaIngreso;

	@Column(name = "cantidad_inicial", nullable = false, precision = 12, scale = 2)
	private BigDecimal cantidadInicial;

	// Solo la cambian los disparadores al registrar un movimiento (V2__disparadores.sql).
	@Setter(AccessLevel.NONE)
	@Column(name = "cantidad_actual", nullable = false, precision = 12, scale = 2, insertable = false, updatable = false)
	private BigDecimal cantidadActual = BigDecimal.ZERO;

	@Column(name = "costo_unitario", precision = 12, scale = 0)
	private BigDecimal costoUnitario;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 15)
	private EstadoLote estado = EstadoLote.VIGENTE;

	@Version
	@Column(nullable = false)
	private Long version;

}

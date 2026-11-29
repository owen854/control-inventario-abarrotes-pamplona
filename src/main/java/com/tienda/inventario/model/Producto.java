package com.tienda.inventario.model;

import java.math.BigDecimal;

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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "producto")
@Getter
@Setter
@NoArgsConstructor
public class Producto {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 40)
	private String codigo;

	@Column(nullable = false, length = 120)
	private String nombre;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "categoria_id", nullable = false)
	private Categoria categoria;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "proveedor_id")
	private Proveedor proveedor;

	@Enumerated(EnumType.STRING)
	@Column(name = "unidad_medida", nullable = false, length = 5)
	private UnidadMedida unidadMedida;

	@Column(name = "stock_minimo", nullable = false, precision = 12, scale = 2)
	private BigDecimal stockMinimo = BigDecimal.ZERO;

	@Column(nullable = false)
	private boolean perecedero = true;

	@Column(name = "alta_rotacion", nullable = false)
	private boolean altaRotacion;

	@Column(name = "precio_venta", precision = 12, scale = 0)
	private BigDecimal precioVenta;

	@Column(nullable = false)
	private boolean activo = true;

}

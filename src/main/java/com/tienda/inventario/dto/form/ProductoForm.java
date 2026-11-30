package com.tienda.inventario.dto.form;

import java.math.BigDecimal;

import com.tienda.inventario.model.Producto;
import com.tienda.inventario.model.UnidadMedida;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ProductoForm {

	/** Número con hasta 2 decimales; acepta coma o punto decimal (2,5 o 2.5). */
	static final String PATRON_CANTIDAD = "^\\d{1,10}([.,]\\d{1,2})?$";
	/** Pesos sin decimales; acepta puntos de miles (4.500). */
	static final String PATRON_PESOS = "^$|^\\d{1,12}$|^\\d{1,3}(\\.\\d{3}){1,3}$";

	@NotBlank(message = "El código es obligatorio.")
	@Size(max = 40, message = "Máximo 40 caracteres.")
	private String codigo;

	@NotBlank(message = "El nombre es obligatorio.")
	@Size(max = 120, message = "Máximo 120 caracteres.")
	private String nombre;

	@NotNull(message = "Elige una categoría.")
	private Long categoriaId;

	private Long proveedorId;

	@NotNull(message = "Elige la unidad de medida.")
	private UnidadMedida unidadMedida = UnidadMedida.UND;

	@NotBlank(message = "Escribe un número mayor o igual a 0.")
	@Pattern(regexp = PATRON_CANTIDAD, message = "Escribe un número mayor o igual a 0.")
	private String stockMinimo;

	@Pattern(regexp = PATRON_PESOS, message = "Escribe solo números, sin decimales.")
	private String precioVenta;

	private boolean perecedero = true;

	private boolean altaRotacion;

	public BigDecimal stockMinimoDecimal() {
		return decimal(stockMinimo);
	}

	public BigDecimal precioVentaEntero() {
		return pesos(precioVenta);
	}

	public static ProductoForm desde(Producto producto) {
		ProductoForm form = new ProductoForm();
		form.setCodigo(producto.getCodigo());
		form.setNombre(producto.getNombre());
		form.setCategoriaId(producto.getCategoria().getId());
		form.setProveedorId(producto.getProveedor() != null ? producto.getProveedor().getId() : null);
		form.setUnidadMedida(producto.getUnidadMedida());
		form.setStockMinimo(texto(producto.getStockMinimo()));
		form.setPrecioVenta(producto.getPrecioVenta() != null ? producto.getPrecioVenta().toPlainString() : null);
		form.setPerecedero(producto.isPerecedero());
		form.setAltaRotacion(producto.isAltaRotacion());
		return form;
	}

	static BigDecimal decimal(String texto) {
		return new BigDecimal(texto.trim().replace(',', '.'));
	}

	static BigDecimal pesos(String texto) {
		return texto == null || texto.isBlank() ? null : new BigDecimal(texto.trim().replace(".", ""));
	}

	static String texto(BigDecimal valor) {
		return valor.stripTrailingZeros().toPlainString().replace('.', ',');
	}

}

package com.bakerstock.web;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public class VentaLineaForm {

	@NotNull(message = "{validacion.venta.producto.obligatorio}")
	private Long productoId;

	@NotNull(message = "{validacion.venta.cantidad.obligatoria}")
	@DecimalMin(value = "0", inclusive = false, message = "{validacion.venta.cantidad.positiva}")
	private BigDecimal cantidad;

	public Long getProductoId() {
		return productoId;
	}

	public void setProductoId(Long productoId) {
		this.productoId = productoId;
	}

	public BigDecimal getCantidad() {
		return cantidad;
	}

	public void setCantidad(BigDecimal cantidad) {
		this.cantidad = cantidad;
	}
}
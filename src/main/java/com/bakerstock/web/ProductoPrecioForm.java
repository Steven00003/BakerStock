package com.bakerstock.web;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

public class ProductoPrecioForm {

	@NotNull(message = "{validacion.precio.obligatorio}")
	@Digits(integer = 12, fraction = 0, message = "{validacion.precio.entero}")
	@DecimalMin(value = "0", inclusive = false, message = "{validacion.precio.positivo}")
	private BigDecimal precioVenta;

	public BigDecimal getPrecioVenta() {
		return precioVenta;
	}

	public void setPrecioVenta(BigDecimal precioVenta) {
		this.precioVenta = precioVenta;
	}
}
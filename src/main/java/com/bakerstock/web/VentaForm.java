package com.bakerstock.web;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class VentaForm {

	@NotNull
	@Size(min = 1, message = "{validacion.venta.lineas.obligatorias}")
	@Valid
	private List<VentaLineaForm> lineas = new ArrayList<>(List.of(new VentaLineaForm()));

	@NotNull(message = "{validacion.venta.descuento.obligatorio}")
	@DecimalMin(value = "0", inclusive = true, message = "{validacion.venta.descuento.rango}")
	@DecimalMax(value = "99.99", inclusive = true, message = "{validacion.venta.descuento.rango}")
	private BigDecimal descuentoPorcentaje = BigDecimal.ZERO;

	public List<VentaLineaForm> getLineas() {
		return lineas;
	}

	public void setLineas(List<VentaLineaForm> lineas) {
		this.lineas = lineas;
	}

	public BigDecimal getDescuentoPorcentaje() {
		return descuentoPorcentaje;
	}

	public void setDescuentoPorcentaje(BigDecimal descuentoPorcentaje) {
		this.descuentoPorcentaje = descuentoPorcentaje;
	}

	// Alias para formularios que usen el nombre "descuento".
	public BigDecimal getDescuento() {
		return descuentoPorcentaje;
	}

	public void setDescuento(BigDecimal descuento) {
		this.descuentoPorcentaje = descuento;
	}
}
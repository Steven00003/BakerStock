package com.bakerstock.web;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public class DetalleOrdenForm {

	@NotNull(message = "{validacion.orden.insumo.obligatorio}")
	private Long insumoId;

	@NotNull(message = "{validacion.orden.cantidad.obligatoria}")
	@DecimalMin(value = "0", inclusive = false, message = "{validacion.orden.cantidad.positiva}")
	private BigDecimal cantidad;

	@NotNull(message = "{validacion.orden.costo.obligatorio}")
	@DecimalMin(value = "0", inclusive = true, message = "{validacion.orden.costo.negativo}")
	private BigDecimal costoUnitario;

	public Long getInsumoId() {
		return insumoId;
	}

	public void setInsumoId(Long insumoId) {
		this.insumoId = insumoId;
	}

	public BigDecimal getCantidad() {
		return cantidad;
	}

	public void setCantidad(BigDecimal cantidad) {
		this.cantidad = cantidad;
	}

	public BigDecimal getCostoUnitario() {
		return costoUnitario;
	}

	public void setCostoUnitario(BigDecimal costoUnitario) {
		this.costoUnitario = costoUnitario;
	}
}